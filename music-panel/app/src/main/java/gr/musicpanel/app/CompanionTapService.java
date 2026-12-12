package gr.musicpanel.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Companion-panel watcher (3.8).
 *
 * Candidates are the dark, wide, filled buttons the chat shows after an answer. They come from two sources that are merged:
 *  - the accessibility tree (clickable nodes with a label), and
 *  - the screenshot (the original 3.0 pixel search for dark wide pills; the label is read from any text node under it).
 * A button is tapped only by AutoTapEngine: after a finished answer, when exactly ONE new matching button appeared.
 * It stops (instead of guessing) on ambiguity, on an unconfirmed tap, and at the tap cap. Labels such as Send/Delete/Pay are never tapped.
 * Scrolling follows the newest text: whenever the chat can move it scrolls (also while the chat is thinking), it stops at the end
 * and starts again as soon as the chat is no longer at the end (list scroll action, else jump arrow, else verified swipes).
 * The service also drags the split-screen divider to 30% panel / 70% chat when asked (requestLayout). No tap limit.
 * Screenshots need Android 11/API 30+. lastStatus is published for the main screen.
 */
public final class CompanionTapService extends AccessibilityService {
    public static final String PREFS = "companion_panel";
    public static final String KEY_ENABLED = "auto_tap_enabled";
    public static final String KEY_TARGET_PACKAGE = "target_package";
    public static final String KEY_CAP = "auto_tap_cap";
    public static final String KEY_SCROLL = "auto_scroll";
    public static final String KEY_RECOVERY = "auto_recover";
    public static final String KEY_CRASH_AT = "crash_at", KEY_CRASH_MSG = "crash_msg";
    private static final String KEY_RUN_STATE = "run_state", KEY_ALIVE_AT = "alive_at";
    private static final String KEY_PANEL_RELAUNCHES = "panel_relaunches", KEY_CHAT_LAUNCHES = "chat_launches";
    public static volatile String restartNote = "";
    public static volatile boolean connected;
    public static volatile String lastStatus = "";
    public static volatile String layoutStatus = "";
    public static volatile long layoutRequestedAt;

    /** Asks the running service to bring the split screen to 30% panel / 70% chat (it retries for 25 s). */
    public static void requestLayout() {
        layoutStatus = "Διάταξη: αναμονή για τα δύο παράθυρα…";
        layoutRequestedAt = SystemClock.elapsedRealtime();
    }
    private static final long SLOW_SCAN_MS = 1200L;
    private static final long FAST_SCAN_MS = 600L;
    private static final int MAX_NODES = 2500;
    private static final long START_FOLLOW_MS = 8000L;
    private static final long LAYOUT_WINDOW_MS = 25000L;
    private static final long LAYOUT_STEP_MS = 1800L;
    private static final String UNLABELED = "κουμπί χωρίς κείμενο";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AutoTapEngine engine = new AutoTapEngine();
    private boolean scanPending;
    private boolean tapDispatchPending;
    private boolean wasOn;
    private boolean startPending, startArmPending;
    private long startArmDeadline;
    private long lastHash;
    private long scanDelay = SLOW_SCAN_MS;
    private int scrolls;
    private boolean scrolledLast;
    private final SwipeFollow swipeFollow = new SwipeFollow();
    private final RecoveryFlow recovery = new RecoveryFlow();
    private final ArrayList<Long> recoveryTimes = new ArrayList<>();
    private String lastTapped = "";
    private long chatMissingSince, lastHeartbeatWrite;
    private long layoutSeenRequest, layoutLastActionAt;
    private int layoutAttempts;
    private AccessibilityNodeInfo bestScroll;
    private int bestScrollArea;
    private String shotInfo = "-";

    private final Runnable scanLoop = new Runnable() {
        @Override public void run() {
            scanPending = false;
            try {
                layoutTick();
                heartbeat();
                if (!isEnabledByPanel()) {
                    if (wasOn) { wasOn = false; resetState(); }
                    if (!lastStatus.startsWith("Σταμάτησε")) lastStatus = "Σε παύση — πάτα «Ενεργοποίηση» όταν διαλέξεις τη συνομιλία";
                    scanDelay = SLOW_SCAN_MS;
                } else {
                    if (!wasOn) { wasOn = true; resetState(); startPending = true; }
                    int capPref = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_CAP, 0);
                    engine.cap = capPref > 0 ? capPref : Integer.MAX_VALUE; // 0 / unset: no limit, runs until stopped
                    watchdogTick();
                    captureAndInspect();
                }
            } catch (RuntimeException e) {
                lastStatus = "Σφάλμα: " + e.getClass().getSimpleName();
            }
            scheduleNextScan();
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        connected = true;
        relaunchPanelAfterRestart();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            setServiceInfo(info);
        }
        scheduleNextScan();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Polling is deliberate: color changes may not produce accessibility events.
        scheduleNextScan();
    }

    @Override public void onInterrupt() { }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        connected = false;
        markCleanStop();
        handler.removeCallbacks(scanLoop);
        scanPending = false;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        connected = false;
        markCleanStop();
        handler.removeCallbacks(scanLoop);
        super.onDestroy();
    }

    private boolean isEnabledByPanel() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_ENABLED, false);
    }

    private String targetPackage() {
        return getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_TARGET_PACKAGE, "com.openai.chatgpt");
    }

    private void scheduleNextScan() {
        if (!scanPending) {
            scanPending = true;
            handler.postDelayed(scanLoop, scanDelay);
        }
    }

    private void resetState() {
        engine.reset();
        tapDispatchPending = false;
        lastHash = 0;
        scrolls = 0;
        scrolledLast = false;
        swipeFollow.reset();
        recovery.reset();
        startPending = false;
        startArmPending = false;
        startArmDeadline = 0;
    }

    private void stopAuto(String why) {
        CompanionTapConfig.setEnabled(this, false);
        wasOn = false;
        resetState();
        lastStatus = "Σταμάτησε: " + why + " — πάτα «Ενεργοποίηση» για να ξαναρχίσει";
        Toast.makeText(this, "MusicPanel: " + why, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- capture

    @android.annotation.TargetApi(Build.VERSION_CODES.R)     private void captureAndInspect() {
        final AccessibilityWindowInfo target = findTargetWindow();
        if (target == null) {
            lastStatus = "Ενεργό — περιμένει το ChatGPT στην οθόνη";
            return;
        }

        final Rect targetBounds = new Rect();
        target.getBoundsInScreen(targetBounds);
        if (targetBounds.isEmpty()) return;

        final TreeSnap tree = scanTree(target, targetBounds);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            shotInfo = "χωρίς screenshot (Android <11)";
            decide(tree, Status.UNKNOWN);
            return;
        }

        takeScreenshot(Display.DEFAULT_DISPLAY, command -> handler.post(command),
                new TakeScreenshotCallback() {
                    @android.annotation.TargetApi(Build.VERSION_CODES.R)                     @Override public void onSuccess(ScreenshotResult result) {
                        Bitmap bitmap = null;
                        HardwareBuffer buffer = result.getHardwareBuffer();
                        try {
                            Bitmap hardwareBitmap = Bitmap.wrapHardwareBuffer(
                                    buffer, result.getColorSpace());
                            if (hardwareBitmap != null) {
                                bitmap = hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false);
                                hardwareBitmap.recycle();
                            }
                        } catch (RuntimeException ignored) {
                            // A later scan can retry if the display cannot be captured.
                        } finally {
                            if (buffer != null) buffer.close();
                        }

                        if (bitmap == null) {
                            shotInfo = "κενό screenshot";
                            lastStatus = "Ενεργό — screenshot: " + shotInfo;
                            return;
                        }
                        shotInfo = "ok";
                        try {
                            inspectFrame(bitmap, targetBounds, tree);
                        } finally {
                            bitmap.recycle();
                        }
                    }

                    @Override public void onFailure(int errorCode) {
                        // Never decide or tap on a failed or stale capture; the next scan retries.
                        shotInfo = "σφάλμα " + errorCode;
                        lastStatus = "Ενεργό — screenshot: " + shotInfo;
                    }
                });
    }

    private AccessibilityWindowInfo findTargetWindow() {
        String wanted = targetPackage();
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null) return null;
        for (AccessibilityWindowInfo window : windows) {
            AccessibilityNodeInfo root = null;
            try {
                root = window.getRoot();
                if (root != null && wanted.equals(String.valueOf(root.getPackageName()))) {
                    return window;
                }
            } catch (RuntimeException ignored) {
                // Some windows temporarily have no accessible root.
            } finally {
                if (root != null) root.recycle();
            }
        }
        return null;
    }

    // ------------------------------------------------------- accessibility tree

    private static final class Spot {
        final String label, command; final float x, y; final int top; final Rect rect;
        Spot(String label, float x, float y, int top, Rect rect, String command) { this.label = label; this.x = x; this.y = y; this.top = top; this.rect = rect; this.command = command; }
    }

    private static final class Item {
        String label = "", hint = "", raw = ""; final Rect r = new Rect();
        boolean clickable, enabled, visible, editable;
        AccessibilityNodeInfo node; // kept only for the editable composer
    }

    private static final class TreeSnap {
        boolean generating, settling;
        int textNodes, treeCount, visualCount, limitBottom;
        Rect bounds;
        boolean hasArrow;
        float arrowX, arrowY;
        AccessibilityNodeInfo scrollNode;
        int[] sig;
        ChatError.Kind error = ChatError.Kind.NONE;
        Rect startNewChat, sidebarNewChat, send, menu, composer;
        AccessibilityNodeInfo composerNode;
        String composerRaw = "", composerHint = "";
        final ArrayList<String> labels = new ArrayList<>();
        final ArrayList<Spot> spots = new ArrayList<>();
        final ArrayList<Item> items = new ArrayList<>();
    }

    private TreeSnap scanTree(AccessibilityWindowInfo window, Rect bounds) {
        TreeSnap t = new TreeSnap();
        t.bounds = bounds;
        t.limitBottom = bounds.top + Math.round(bounds.height() * 0.86f);
        AccessibilityNodeInfo root;
        try { root = window.getRoot(); } catch (RuntimeException e) { return t; }
        if (root == null) return t;
        long[] hash = {7};
        bestScroll = null;
        bestScrollArea = 0;
        collect(root, 0, t.items, hash);
        // The chat list: the largest visible scrollable node (it only offers "scroll forward" while more content is below).
        if (bestScroll != null && bestScrollArea >= 0.35f * bounds.width() * bounds.height()) t.scrollNode = bestScroll;
        t.settling = hash[0] != lastHash;
        lastHash = hash[0];
        int composerTop = Integer.MAX_VALUE;
        for (Item it : t.items) {
            if (!it.label.isEmpty()) t.textNodes++;
            if (it.clickable && it.visible && AutoTapPolicy.stopLabel(it.label)) t.generating = true;
            if (it.visible && (it.editable || AutoTapPolicy.composerHint(it.hint) || AutoTapPolicy.composerHint(it.label))) {
                composerTop = Math.min(composerTop, it.r.top);
            }
        }
        if (composerTop != Integer.MAX_VALUE) t.limitBottom = composerTop;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int minH = (int) (24 * dm.density), maxH = (int) (120 * dm.density);
        for (Item it : t.items) {
            if (AutoTapPolicy.candidate(it.label, it.r.left, it.r.top, it.r.right, it.r.bottom,
                    it.clickable, it.enabled, it.visible, bounds.width(), minH, maxH, t.limitBottom)) {
                String label = it.label.trim();
                t.labels.add(label);
                t.spots.add(new Spot(label, it.r.centerX(), it.r.centerY(), it.r.top, new Rect(it.r), label));
            }
        }
        scanErrorInputs(t, bounds);
        return t;
    }

    private void collect(AccessibilityNodeInfo n, int depth, List<Item> out, long[] hash) {
        if (n == null || depth > 45 || out.size() >= MAX_NODES) return;
        Item it = new Item();
        CharSequence t = n.getText(), d = n.getContentDescription(), h = n.getHintText();
        String text = t == null ? "" : t.toString().trim();
        String desc = d == null ? "" : d.toString().trim();
        it.label = !text.isEmpty() ? text : desc;
        it.raw = text;
        it.hint = h == null ? "" : h.toString();
        hash[0] = hash[0] * 31 + text.hashCode();
        n.getBoundsInScreen(it.r);
        it.clickable = n.isClickable();
        it.enabled = n.isEnabled();
        it.visible = n.isVisibleToUser();
        it.editable = n.isEditable();
        if (it.editable) it.node = n;
        if (it.visible && n.isScrollable()) {
            int area = Math.max(0, it.r.width()) * Math.max(0, it.r.height());
            if (area > bestScrollArea) { bestScrollArea = area; bestScroll = n; }
        }
        if (it.clickable && it.label.isEmpty()) it.label = childText(n, 0);
        out.add(it);
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), depth + 1, out, hash);
    }

    private String childText(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 4) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            CharSequence t = c.getText();
            String s = t != null && t.length() > 0 ? t.toString().trim() : childText(c, depth + 1);
            if (!s.isEmpty()) { if (sb.length() > 0) sb.append(' '); sb.append(s); }
        }
        return sb.toString();
    }

    // --------------------------------------------------------------- decisions

    private void decide(TreeSnap tree, Status status) {
        if (tapDispatchPending) return; // a gesture is still running; decide on the next scan
        boolean generating = status == Status.BLUE || tree.generating;
        long now = SystemClock.elapsedRealtime();
        boolean scrollEnabled = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_SCROLL, true);

        String lowest = null, lowestCommand = "";
        int lowestTop = Integer.MIN_VALUE;
        for (Spot sp : tree.spots) if (sp.top > lowestTop) { lowestTop = sp.top; lowest = sp.label; lowestCommand = sp.command; }
        // A full or failed chat is handled before anything else: new conversation, same command.
        if (runRecovery(tree, generating, now, lowestCommand)) return;

        if (generating) {
            startPending = false;
            startArmPending = false;
        } else if (startPending) {
            // Just activated: go to the end of the chat first, then tap the button waiting there (once).
            startPending = false;
            if (scrollEnabled) {
                startArmPending = true;
                startArmDeadline = now + START_FOLLOW_MS;
            } else if (!tree.hasArrow) {
                engine.armResume();
            }
        }

        // While the chat is being scrolled the screen counts as changing, so the engine waits for the real end.
        boolean busy = tree.settling || scrolledLast;
        AutoTapEngine.Decision d = engine.step(generating, busy, tree.labels, now, lowest);
        scanDelay = (generating || busy) ? FAST_SCAN_MS : SLOW_SCAN_MS;

        // Follow the newest text: scroll whenever the chat can move (also while it is thinking), stop at the end,
        // start again as soon as it is no longer at the end. Never in the same scan as a tap.
        int moved = 0;
        if (d.kind == AutoTapEngine.Kind.NOTHING && scrollEnabled) {
            moved = follow(tree, now);
            if (moved == 1) scrolls++;
        }
        scrolledLast = moved == 1;
        if (startArmPending && (moved == -1 || now >= startArmDeadline)) {
            startArmPending = false;
            if (!generating) engine.armResume();
        }

        lastStatus = "Ενεργό — " + (generating ? "το ChatGPT γράφει" : tree.settling ? "η οθόνη αλλάζει" : "ηρεμία")
                + " • κουμπιά: " + tree.labels.size() + " (δέντρο " + tree.treeCount + ", οπτικά " + tree.visualCount + ")"
                + " • πατήματα: " + engine.clicks() + (engine.cap == Integer.MAX_VALUE ? "" : "/" + engine.cap)
                + " • κύλιση: " + scrolls + (moved == 1 ? " (κατεβαίνει)" : moved == -1 ? " (στο τέλος)" : "")
                + " [λίστα " + (tree.scrollNode != null ? "ναι" : "όχι") + ", βελάκι " + (tree.hasArrow ? "ναι" : "όχι") + "]"
                + " • screenshot: " + shotInfo;
        switch (d.kind) {
            case CLICK: {
                Spot best = null;
                for (Spot s : tree.spots) if (s.label.equals(d.label) && (best == null || s.top > best.top)) best = s;
                if (best == null || !tapAt(best.x, best.y)) stopAuto("δεν μπόρεσα να πατήσω το κουμπί");
                else { lastStatus = "Πάτησα: " + d.label; lastTapped = best.command == null ? "" : best.command; }
                break;
            }
            case STOP_AMBIGUOUS: stopAuto("εμφανίστηκαν πολλά νέα κουμπιά, δεν μάντεψα"); break;
            case STOP_UNCONFIRMED: stopAuto("δεν επιβεβαιώθηκε το πάτημα «" + d.label + "»"); break;
            case STOP_CAP: stopAuto("έφτασε το όριο πατημάτων"); break;
            default: break;
        }
    }

    /**
     * Scrolls towards the newest text. Returns 1 when it scrolled, -1 when the chat is at its end, 0 when unknown.
     * Order: the chat list's own scroll action (false at the end, so no overscroll is possible), the jump arrow, and
     * finally swipes that are verified by the screen really moving (after a swipe that moves nothing it waits 4 s and
     * only tries again when the content changed).
     */
    private int follow(TreeSnap tree, long now) {
        if (tree.scrollNode != null) return scrollForward(tree.scrollNode) ? 1 : -1;
        if (tree.hasArrow) return tapAt(tree.arrowX, tree.arrowY) ? 1 : 0;
        if (tree.sig == null || tree.bounds == null) return 0;
        int action = swipeFollow.decide(now, tree.sig);
        if (action != 1) return action;
        if (scrollSwipe(tree.bounds, tree.limitBottom)) {
            swipeFollow.swiped(now, tree.sig);
            return 1;
        }
        return 0;
    }

    private boolean scrollForward(AccessibilityNodeInfo node) {
        try {
            node.refresh();
            return node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Last resort when the app exposes no scrollable list: one swipe up in the text margin, above the composer. */
    private boolean scrollSwipe(Rect bounds, int composerTop) {
        if (bounds == null) return false;
        int x = bounds.left + Math.round(bounds.width() * 0.15f); // text margin, away from the centered jump arrow
        int yStart = Math.min(composerTop - Math.round(bounds.height() * 0.12f), bounds.bottom - 1);
        int yEnd = bounds.top + Math.round(bounds.height() * 0.25f);
        if (yStart - yEnd < 120) return false;
        Path swipe = new Path();
        swipe.moveTo(x, yStart);
        swipe.lineTo(x, yEnd);
        return dispatchPath(swipe, 220);
    }

    private boolean dispatchPath(Path path, long durationMs) {
        if (tapDispatchPending) return false;
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, durationMs))
                .build();
        tapDispatchPending = true;
        boolean dispatched = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gestureDescription) { tapDispatchPending = false; }
            @Override public void onCancelled(GestureDescription gestureDescription) { tapDispatchPending = false; }
        }, handler);
        if (!dispatched) tapDispatchPending = false;
        return dispatched;
    }

    // --------------------------------------------------------- error recovery

    private static boolean has(String n, String... words) {
        for (String w : words) if (n.equals(w)) return true;
        return false;
    }

    /** Collects what the recovery needs from the tree: error text, "Start new chat", the menu, sidebar entry, composer and send button. */
    private void scanErrorInputs(TreeSnap t, Rect bounds) {
        ArrayList<String> texts = new ArrayList<>();
        ArrayList<Integer> tops = new ArrayList<>();
        Item composer = null, menu = null;
        int menuDist = Integer.MAX_VALUE;
        for (Item it : t.items) {
            if (!it.visible) continue;
            if (!it.label.isEmpty()) { texts.add(it.label); tops.add(it.r.top); }
            String n = AutoTapPolicy.norm(it.label);
            if (it.editable && it.node != null && (composer == null || it.r.width() > composer.r.width())) composer = it;
            if (n.equals("start new chat") || (n.contains("start new chat") && n.length() <= 24)) {
                if (t.startNewChat == null || it.r.top > t.startNewChat.top) t.startNewChat = new Rect(it.r);
            }
            if (t.sidebarNewChat == null && has(n, "new chat", "νεα συνομιλια")) t.sidebarNewChat = new Rect(it.r);
            if (t.send == null && it.clickable && has(n, "send", "send message", "send prompt", "αποστολη")) t.send = new Rect(it.r);
            if (it.clickable && it.r.centerX() < bounds.left + 0.25f * bounds.width() && it.r.centerY() < bounds.top + 0.18f * bounds.height()
                    && it.r.width() <= 0.2f * bounds.width()) {
                int dist = (it.r.centerX() - bounds.left) + (it.r.centerY() - bounds.top);
                if (dist < menuDist) { menuDist = dist; menu = it; }
            }
        }
        t.error = ChatError.detect(texts, tops, t.limitBottom);
        if (menu != null) t.menu = new Rect(menu.r);
        if (composer != null) {
            t.composerNode = composer.node;
            t.composer = new Rect(composer.r);
            t.composerRaw = composer.raw;
            t.composerHint = composer.hint;
        }
    }

    private static boolean composerEmpty(TreeSnap t) {
        String r = t.composerRaw == null ? "" : t.composerRaw.trim();
        return r.isEmpty() || r.equals(t.composerHint) || AutoTapPolicy.composerHint(r) || AutoTapPolicy.norm(r).equals("follow up");
    }

    private RecoveryFlow.Obs buildObs(TreeSnap tree, boolean generating, String lowestCommand) {
        RecoveryFlow.Obs o = new RecoveryFlow.Obs();
        o.errorMax = tree.error == ChatError.Kind.MAX_LENGTH;
        o.errorStream = tree.error == ChatError.Kind.STREAM;
        o.generating = generating;
        o.lowestCommand = lowestCommand == null ? "" : lowestCommand;
        o.hasStartNewChat = tree.startNewChat != null;
        o.hasMenu = true; // the corner button is tapped by position when the tree does not name it
        o.hasSidebarNewChat = tree.sidebarNewChat != null;
        o.hasComposer = tree.composerNode != null;
        o.composerEmpty = composerEmpty(tree);
        String cmd = recovery.command();
        if (!cmd.isEmpty() && tree.composerRaw != null) {
            String want = AutoTapPolicy.norm(cmd);
            if (want.length() > 40) want = want.substring(0, 40);
            o.composerHasCommand = AutoTapPolicy.norm(tree.composerRaw).contains(want);
        }
        return o;
    }

    private boolean tooManyRecoveries(long now) {
        for (int i = recoveryTimes.size() - 1; i >= 0; i--) if (now - recoveryTimes.get(i) > 600000L) recoveryTimes.remove(i);
        return recoveryTimes.size() >= 3;
    }

    private void copyToClipboard(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && text != null && !text.isEmpty()) cm.setPrimaryClip(ClipData.newPlainText("MusicPanel", text));
        } catch (RuntimeException ignored) {
            // The command is also named in the status line.
        }
    }

    private boolean setComposerText(AccessibilityNodeInfo node, String text) {
        if (node == null) return false;
        try {
            node.refresh();
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void tapRect(Rect r) { if (r != null) tapAt(r.centerX(), r.centerY()); }

    /**
     * Full chat ("maximum length") or failed message stream: open a new conversation and send the command that could not run
     * (the button waiting at the end, or the last tapped one). Returns true while it owns the scan. On failure it stops, keeps
     * the command in the clipboard and says why; it never deletes anything.
     */
    private boolean runRecovery(TreeSnap tree, boolean generating, long now, String lowestCommand) {
        if (!getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_RECOVERY, true)) return false;
        boolean wasActive = recovery.active();
        RecoveryFlow.Act act = recovery.step(now, buildObs(tree, generating, lowestCommand), lastTapped);
        if (!wasActive && recovery.active()) { // it just started
            if (tooManyRecoveries(now)) {
                recovery.reset();
                stopAuto("πολλές διαδοχικές ανακάμψεις σε λίγη ώρα");
                return true;
            }
            recoveryTimes.add(now);
            engine.reset();
            scrolledLast = false;
        }
        int w = tree.bounds.width();
        switch (act) {
            case TAP_START_NEW_CHAT: tapRect(tree.startNewChat); break;
            case TAP_MENU:
                if (tree.menu != null) tapRect(tree.menu);
                else tapAt(tree.bounds.left + 0.0875f * w, tree.bounds.top + 0.192f * w);
                break;
            case TAP_SIDEBAR_NEW_CHAT: tapRect(tree.sidebarNewChat); break;
            case SET_TEXT: setComposerText(tree.composerNode, recovery.command()); break;
            case TAP_SEND:
                if (tree.send != null) tapRect(tree.send);
                else if (tree.composer != null) tapAt(tree.bounds.right - 0.1125f * w, tree.composer.centerY());
                break;
            case DONE:
                lastTapped = recovery.command();
                engine.reset();
                scrolledLast = false;
                lastStatus = "Ανάκαμψη: η εντολή στάλθηκε σε νέα συνομιλία";
                return true;
            case FAIL: {
                String command = recovery.command();
                String why = recovery.failReason();
                copyToClipboard(command);
                stopAuto("η ανάκαμψη απέτυχε: " + why + " — η εντολή αντιγράφηκε στο πρόχειρο");
                return true;
            }
            default: break;
        }
        if (recovery.active()) {
            String c = recovery.command();
            lastStatus = "Ανάκαμψη: " + recovery.describe() + " «" + (c.length() > 40 ? c.substring(0, 40) + "…" : c) + "»";
            return true;
        }
        return false;
    }

    // ------------------------------------------------- reopening after a close

    private static String clock(long wall) {
        return java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(wall));
    }

    private void markCleanStop() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_RUN_STATE, "clean").apply();
    }

    /** Written every few seconds while the service lives; a start that finds "running" and a fresh beat follows a crash or a kill. */
    private void heartbeat() {
        long now = System.currentTimeMillis();
        if (now - lastHeartbeatWrite < 4000) return;
        lastHeartbeatWrite = now;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_RUN_STATE, "running").putLong(KEY_ALIVE_AT, now).apply();
    }

    /** The helper was running unattended and the process died: bring the panel back (it reopens ChatGPT and the 70/30 split). */
    private void relaunchPanelAfterRestart() {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        long now = System.currentTimeMillis();
        boolean unexpected = RestartPolicy.unexpectedRestart(p.getString(KEY_RUN_STATE, "clean"), p.getLong(KEY_ALIVE_AT, 0), now);
        p.edit().putString(KEY_RUN_STATE, "running").putLong(KEY_ALIVE_AT, now).apply();
        lastHeartbeatWrite = now;
        if (!unexpected || !p.getBoolean(KEY_ENABLED, false)) return;
        long[] times = RestartPolicy.decode(p.getString(KEY_PANEL_RELAUNCHES, ""));
        if (!RestartPolicy.allowPanelRelaunch(times, now)) {
            CompanionTapConfig.setEnabled(this, false);
            restartNote = "Επανεκκίνηση: πολλά κλεισίματα σε λίγη ώρα, σταμάτησε";
            return;
        }
        long[] more = Arrays.copyOf(times, times.length + 1);
        more[times.length] = now;
        p.edit().putString(KEY_PANEL_RELAUNCHES, RestartPolicy.encode(more, now)).apply();
        try {
            startActivity(MainActivity.restartIntent(this));
            restartNote = "Επανεκκίνηση: το MusicPanel ξανάνοιξε μετά από κλείσιμο (" + clock(now) + ")";
        } catch (RuntimeException e) {
            restartNote = "Επανεκκίνηση: το Android δεν επέτρεψε το άνοιγμα από το παρασκήνιο";
        }
    }

    /** While running: closes the system "keeps stopping" dialog and reopens ChatGPT when it is gone but the panel is on screen. */
    private void watchdogTick() {
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null) return;
        long now = SystemClock.elapsedRealtime();
        String ownPackage = getPackageName(), chatPackage = targetPackage();
        boolean ownVisible = false, chatVisible = false;
        for (AccessibilityWindowInfo w : windows) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            String pkg = windowPackage(w);
            if (ownPackage.equals(pkg)) ownVisible = true; else if (chatPackage.equals(pkg)) chatVisible = true;
        }
        dismissCrashDialog(windows);
        if (chatVisible) { chatMissingSince = 0; return; }
        if (chatMissingSince == 0) chatMissingSince = now;
        if (!RestartPolicy.chatMissingTooLong(chatMissingSince, now, ownVisible)) return;
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        long wall = System.currentTimeMillis();
        long[] times = RestartPolicy.decode(p.getString(KEY_CHAT_LAUNCHES, ""));
        if (!RestartPolicy.allowChatLaunch(times, wall)) {
            if (RestartPolicy.countRecent(times, wall) >= RestartPolicy.MAX_CHAT_LAUNCHES) stopAuto("το ChatGPT κλείνει συνέχεια, δεν το ξανανοίγω άλλο");
            return;
        }
        android.content.Intent launch = getPackageManager().getLaunchIntentForPackage(chatPackage);
        if (launch == null) return;
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        long[] more = Arrays.copyOf(times, times.length + 1);
        more[times.length] = wall;
        p.edit().putString(KEY_CHAT_LAUNCHES, RestartPolicy.encode(more, wall)).apply();
        try {
            startActivity(launch);
        } catch (RuntimeException e) {
            restartNote = "Επανεκκίνηση: το Android δεν επέτρεψε το άνοιγμα του ChatGPT";
            return;
        }
        chatMissingSince = 0;
        resetState();
        startPending = true; // scroll to the end and tap the button waiting there once the chat is back
        requestLayout();
        restartNote = "Επανεκκίνηση: το ChatGPT ξανάνοιξε (" + clock(wall) + ")";
    }

    private void gatherDialog(AccessibilityNodeInfo n, int depth, List<AccessibilityNodeInfo> nodes, List<String> labels) {
        if (n == null || depth > 12 || nodes.size() >= 150) return;
        CharSequence t = n.getText(), d = n.getContentDescription();
        String label = t != null && t.length() > 0 ? t.toString() : d != null ? d.toString() : "";
        if (!label.trim().isEmpty()) { nodes.add(n); labels.add(label.trim()); }
        for (int i = 0; i < n.getChildCount(); i++) gatherDialog(n.getChild(i), depth + 1, nodes, labels);
    }

    /** Only dialogs drawn by the Android system itself ("android" package) and only the known crash wording are touched. */
    private void dismissCrashDialog(List<AccessibilityWindowInfo> windows) {
        for (AccessibilityWindowInfo w : windows) {
            AccessibilityNodeInfo root = null;
            try {
                root = w.getRoot();
                if (root == null || !"android".equals(String.valueOf(root.getPackageName()))) continue;
                ArrayList<AccessibilityNodeInfo> nodes = new ArrayList<>();
                ArrayList<String> labels = new ArrayList<>();
                gatherDialog(root, 0, nodes, labels);
                String pick = CrashDialog.pick(labels);
                if (pick == null) continue;
                for (int i = 0; i < labels.size(); i++) {
                    if (!labels.get(i).equals(pick)) continue;
                    AccessibilityNodeInfo target = nodes.get(i);
                    for (int up = 0; up < 4 && target != null; up++) {
                        if (target.isClickable() && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                            restartNote = "Έκλεισα το παράθυρο σφάλματος του συστήματος";
                            return;
                        }
                        target = target.getParent();
                    }
                }
            } catch (RuntimeException ignored) {
                // The dialog may vanish while it is being read.
            } finally {
                if (root != null) root.recycle();
            }
        }
    }

    // ------------------------------------------------------------ split layout

    /** Brings the split screen to 30% panel / 70% chat by dragging the system divider (works while paused too). */
    private void layoutTick() {
        long request = layoutRequestedAt;
        if (request == 0) return;
        long now = SystemClock.elapsedRealtime();
        if (request != layoutSeenRequest) {
            layoutSeenRequest = request;
            layoutAttempts = 0;
            layoutLastActionAt = 0;
        }
        if (now - request > LAYOUT_WINDOW_MS) {
            layoutRequestedAt = 0;
            if (!layoutStatus.startsWith("Διάταξη: ✓")) layoutStatus = "Διάταξη: δεν ολοκληρώθηκε — πάτα «Διάταξη 70/30»";
            return;
        }
        if (tapDispatchPending || now - layoutLastActionAt < LAYOUT_STEP_MS) return;
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null) return;
        int[] own = null, chat = null, divider = null;
        String ownPackage = getPackageName(), chatPackage = targetPackage();
        for (AccessibilityWindowInfo w : windows) {
            Rect r = new Rect();
            w.getBoundsInScreen(r);
            int[] box = {r.left, r.top, r.right, r.bottom};
            if (w.getType() == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER) { divider = box; continue; }
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            String pkg = windowPackage(w);
            if (ownPackage.equals(pkg)) own = box; else if (chatPackage.equals(pkg)) chat = box;
        }
        LayoutPlan plan = LayoutPlan.evaluate(own, chat, divider);
        switch (plan.kind) {
            case DONE:
                layoutStatus = "Διάταξη: ✓ Panel " + plan.percent + "% / ChatGPT " + (100 - plan.percent) + "%";
                layoutRequestedAt = 0;
                break;
            case DRAG:
                if (layoutAttempts >= 3) {
                    layoutStatus = "Διάταξη: Panel " + plan.percent + "% — σύρε τον διαχωριστή χειροκίνητα";
                    layoutRequestedAt = 0;
                    break;
                }
                Path drag = new Path();
                drag.moveTo(plan.fromX, plan.fromY);
                drag.lineTo(plan.fromX, plan.toY);
                if (dispatchPath(drag, 500)) {
                    layoutAttempts++;
                    layoutLastActionAt = now;
                    layoutStatus = "Διάταξη: σύρσιμο διαχωριστή (" + plan.percent + "% → " + LayoutPlan.TARGET + "%)";
                }
                break;
            default:
                layoutStatus = "Διάταξη: περιμένει MusicPanel και ChatGPT σε διαιρεμένη οθόνη (πάνω-κάτω)";
                break;
        }
    }

    private String windowPackage(AccessibilityWindowInfo w) {
        AccessibilityNodeInfo root = null;
        try {
            root = w.getRoot();
            return root == null ? "" : String.valueOf(root.getPackageName());
        } catch (RuntimeException e) {
            return "";
        } finally {
            if (root != null) root.recycle();
        }
    }

    private boolean tapAt(float x, float y) {
        if (tapDispatchPending) return true;
        Path tapPath = new Path();
        tapPath.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(tapPath, 0, 80))
                .build();
        tapDispatchPending = true;
        boolean dispatched = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gestureDescription) { tapDispatchPending = false; }
            @Override public void onCancelled(GestureDescription gestureDescription) { tapDispatchPending = false; }
        }, handler);
        if (!dispatched) tapDispatchPending = false;
        return dispatched;
    }

    // ------------------------------------------------------------------ pixels

    private void inspectFrame(Bitmap frame, Rect window, TreeSnap tree) {
        int left = clamp(window.left, 0, frame.getWidth() - 1);
        int right = clamp(window.right, left + 1, frame.getWidth());
        int top = clamp(window.top, 0, frame.getHeight() - 1);
        int bottom = clamp(window.bottom, top + 1, frame.getHeight());
        int width = right - left;
        int height = bottom - top;

        // The chat composer sits at the bottom of the target app window.
        int statusTop = top + Math.round(height * 0.78f);
        int statusBottom = top + Math.round(height * 0.95f);
        int statusLeft = left + Math.round(width * 0.78f);
        int statusRight = right - Math.round(width * 0.015f);
        Status status = inspectStatus(frame, statusLeft, statusTop, statusRight, statusBottom);

        // Only the primary (dark, filled) button is a target; outlined secondary buttons are ignored.
        keepDarkCandidates(frame, tree);
        tree.treeCount = tree.spots.size();
        mergeVisualButtons(tree, findDarkButtons(frame, left, right, top, bottom, tree.limitBottom));
        // The chat's own "jump to bottom" arrow exists only while the chat is not at its end; tapping it is the safe
        // way to follow the answer (a swipe at the end of the chat starts the app's pull-up "New chat" gesture).
        final Bitmap shot = frame;
        int[] arrow = JumpArrow.find((x, y) -> shot.getPixel(x, y), frame.getWidth(), frame.getHeight(),
                left, top, right, bottom, getResources().getDisplayMetrics().density);
        if (arrow != null) { tree.hasArrow = true; tree.arrowX = arrow[0]; tree.arrowY = arrow[1]; }
        tree.sig = ScreenSignature.of((x, y) -> shot.getPixel(x, y), frame.getWidth(), frame.getHeight(), left, top, right, bottom);
        decide(tree, status);
    }

    private void keepDarkCandidates(Bitmap frame, TreeSnap tree) {
        for (int i = tree.spots.size() - 1; i >= 0; i--) {
            if (!isDark(frame, tree.spots.get(i).rect)) {
                tree.spots.remove(i);
                tree.labels.remove(i);
            }
        }
    }

    /** Adds dark pills the accessibility tree did not expose as clickable labeled nodes. */
    private void mergeVisualButtons(TreeSnap tree, List<ButtonBounds> pills) {
        for (ButtonBounds p : pills) {
            boolean covered = false;
            for (Spot s : tree.spots) {
                if (s.rect.contains((int) p.centerX, (int) p.centerY) || p.rect.contains(s.rect.centerX(), s.rect.centerY())) {
                    covered = true;
                    break;
                }
            }
            if (covered) continue;
            StringBuilder sb = new StringBuilder();
            String longest = "";
            for (Item it : tree.items) {
                if (!it.label.isEmpty() && p.rect.contains(it.r.centerX(), it.r.centerY()) && sb.indexOf(it.label) < 0) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(it.label);
                    if (it.label.length() > longest.length()) longest = it.label;
                }
            }
            String label = sb.toString().trim();
            if (label.length() > 80) label = label.substring(0, 80);
            if (label.isEmpty()) label = UNLABELED;
            else if (AutoTapPolicy.denied(label)) continue;
            tree.labels.add(label);
            tree.spots.add(new Spot(label, p.centerX, p.centerY, p.rect.top, p.rect, label.equals(UNLABELED) ? "" : longest.length() > 80 ? longest.substring(0, 80) : longest));
            tree.visualCount++;
        }
    }

    private boolean isDark(Bitmap b, Rect r) {
        int l = clamp(r.left + r.width() / 10, 0, b.getWidth() - 1);
        int rt = clamp(r.right - r.width() / 10, l + 1, b.getWidth());
        int t = clamp(r.top + r.height() / 5, 0, b.getHeight() - 1);
        int bt = clamp(r.bottom - r.height() / 5, t + 1, b.getHeight());
        int sx = Math.max(1, (rt - l) / 24), sy = Math.max(1, (bt - t) / 6);
        int sampled = 0, dark = 0;
        for (int y = t; y < bt; y += sy) {
            for (int x = l; x < rt; x += sx) {
                int c = b.getPixel(x, y);
                sampled++;
                if (Color.red(c) < 70 && Color.green(c) < 70 && Color.blue(c) < 70) dark++;
            }
        }
        return sampled > 0 && dark >= sampled * 0.35;
    }

    private Status inspectStatus(Bitmap b, int x1, int y1, int x2, int y2) {
        x1 = clamp(x1, 0, b.getWidth() - 1);
        x2 = clamp(x2, x1 + 1, b.getWidth());
        y1 = clamp(y1, 0, b.getHeight() - 1);
        y2 = clamp(y2, y1 + 1, b.getHeight());
        long sampled = 0, white = 0, blue = 0;
        int step = Math.max(1, Math.min(x2 - x1, y2 - y1) / 40);
        for (int y = y1; y < y2; y += step) {
            for (int x = x1; x < x2; x += step) {
                int c = b.getPixel(x, y);
                int r = Color.red(c), g = Color.green(c), bl = Color.blue(c);
                sampled++;
                if (bl > 145 && bl > r * 1.25f && g > r * 1.12f) blue++;
                if (r > 224 && g > 224 && bl > 224) white++;
            }
        }
        if (sampled == 0) return Status.UNKNOWN;
        if ((double) blue / sampled > 0.025) return Status.BLUE;
        if ((double) white / sampled > 0.58) return Status.WHITE;
        return Status.UNKNOWN;
    }

    /**
     * All dark, wide, button-height bands between the top bar and the chat composer (3.3: the band is no longer
     * limited to 40-86% of the window, short chats keep their buttons near the top). One bulk read per row.
     */
    private List<ButtonBounds> findDarkButtons(Bitmap b, int left, int right, int top, int bottom, int limitBottom) {
        ArrayList<ButtonBounds> found = new ArrayList<>();
        int w = right - left, h = bottom - top;
        int yStart = top + Math.round(h * 0.06f);
        int yEnd = Math.min(Math.min(limitBottom, top + Math.round(h * 0.92f)), b.getHeight());
        int xStart = left + Math.round(w * 0.035f);
        int xEnd = right - Math.round(w * 0.035f);
        int minWidth = Math.round(w * 0.52f);
        int maxWidth = Math.round(w * 0.97f);
        int minHeight = Math.max(24, Math.round(h * 0.02f));
        int maxHeight = Math.max(minHeight + 1, Math.round(h * 0.105f));
        int rowW = xEnd - xStart;
        if (rowW <= 0 || yEnd <= yStart || xEnd > b.getWidth()) return found;

        int[] pixels = new int[rowW];
        ArrayList<Row> rows = new ArrayList<>();
        for (int y = yStart; y < yEnd; y++) {
            b.getPixels(pixels, 0, rowW, xStart, y, rowW, 1);
            int darkCount = 0, minX = xEnd, maxX = xStart;
            for (int i = 0; i < rowW; i++) {
                int c = pixels[i];
                if (Color.red(c) < 70 && Color.green(c) < 70 && Color.blue(c) < 70) {
                    darkCount++;
                    int x = xStart + i;
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                }
            }
            int span = maxX - minX + 1;
            if (darkCount >= minWidth * 0.46f && span >= minWidth && span <= maxWidth) {
                rows.add(new Row(y, minX, maxX, darkCount));
            }
        }

        int i = 0;
        while (i < rows.size()) {
            int j = i + 1;
            while (j < rows.size() && rows.get(j).y <= rows.get(j - 1).y + 2) j++;
            int yTop = rows.get(i).y, yBottom = rows.get(j - 1).y;
            int boxHeight = yBottom - yTop + 1;
            long darkSum = 0, spanSum = 0;
            for (int k = i; k < j; k++) { darkSum += rows.get(k).dark; spanSum += rows.get(k).right - rows.get(k).left + 1; }
            // A real button is a filled dark rectangle; a bold black text line is not (fill about 0.4 vs 0.9).
            boolean filled = spanSum > 0 && (double) darkSum / spanSum >= 0.70;
            if (filled && boxHeight >= minHeight && boxHeight <= maxHeight) {
                int bx1 = xEnd, bx2 = xStart;
                for (int k = i; k < j; k++) {
                    bx1 = Math.min(bx1, rows.get(k).left);
                    bx2 = Math.max(bx2, rows.get(k).right);
                }
                Rect rect = new Rect();
                rect.left = bx1; rect.right = bx2 + 1; rect.top = yTop; rect.bottom = yBottom + 1;
                found.add(new ButtonBounds((bx1 + bx2) / 2f, (yTop + yBottom) / 2f, rect));
            }
            i = j;
        }
        return found;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private enum Status { BLUE, WHITE, UNKNOWN }

    private static final class Row {
        final int y, left, right, dark;
        Row(int y, int left, int right, int dark) { this.y = y; this.left = left; this.right = right; this.dark = dark; }
    }

    private static final class ButtonBounds {
        final float centerX, centerY;
        final Rect rect;
        ButtonBounds(float centerX, float centerY, Rect rect) {
            this.centerX = centerX; this.centerY = centerY; this.rect = rect;
        }
    }
}
