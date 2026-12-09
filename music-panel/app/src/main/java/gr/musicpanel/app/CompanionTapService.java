package gr.musicpanel.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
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
import java.util.List;

/**
 * Companion-panel watcher (3.1).
 *
 * Two modes, chosen on every scan:
 *  A) LABELS: when the target app exposes its screen through accessibility, the buttons are read by label.
 *     A button is tapped only after a finished answer, when exactly ONE new button appeared (AutoTapEngine).
 *  B) VISUAL (the original 3.0 behaviour, kept): when the target app exposes almost nothing, detect a white
 *     (non-blue) chat control, locate the lowest dark, wide button above it and tap its center.
 * Both modes stop on doubt (cap, unconfirmed tap, ambiguity) instead of guessing, and publish lastStatus for the UI.
 * Screenshots need Android 11/API 30+; mode A also works without them.
 */
public final class CompanionTapService extends AccessibilityService {
    public static final String PREFS = "companion_panel";
    public static final String KEY_ENABLED = "auto_tap_enabled";
    public static final String KEY_TARGET_PACKAGE = "target_package";
    public static final String KEY_CAP = "auto_tap_cap";
    public static volatile boolean connected;
    public static volatile String lastStatus = "";
    private static final long SCAN_INTERVAL_MS = 1200L;
    private static final int RESET_AFTER_MISSES = 2;
    private static final long LEGACY_COOLDOWN_MS = 8000L;
    private static final int MIN_TEXT_NODES = 8;
    private static final int MAX_NODES = 2500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AutoTapEngine engine = new AutoTapEngine();
    private boolean scanPending;
    private boolean tapLatched;
    private boolean tapDispatchPending;
    private int missesAfterTap;
    private boolean wasOn;
    private long lastHash;
    private int legacyTaps;
    private long lastLegacyTapAt;
    private String shotInfo = "-";

    private final Runnable scanLoop = new Runnable() {
        @Override public void run() {
            scanPending = false;
            try {
                if (!isEnabledByPanel()) {
                    if (wasOn) { wasOn = false; resetState(); }
                    if (!lastStatus.startsWith("Σταμάτησε")) lastStatus = "Ανενεργό";
                } else {
                    if (!wasOn) { wasOn = true; resetState(); }
                    engine.cap = Math.max(1, getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_CAP, 30));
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
        handler.removeCallbacks(scanLoop);
        scanPending = false;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        connected = false;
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
            handler.postDelayed(scanLoop, SCAN_INTERVAL_MS);
        }
    }

    private void resetState() {
        engine.reset();
        tapLatched = false;
        tapDispatchPending = false;
        missesAfterTap = 0;
        legacyTaps = 0;
        lastLegacyTapAt = 0;
        lastHash = 0;
    }

    private void stopAuto(String why) {
        CompanionTapConfig.setEnabled(this, false);
        wasOn = false;
        resetState();
        lastStatus = "Σταμάτησε: " + why + " — πάτα εδώ για επανενεργοποίηση";
        Toast.makeText(this, "MusicPanel: " + why, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- capture

    @android.annotation.TargetApi(Build.VERSION_CODES.R)     private void captureAndInspect() {
        final AccessibilityWindowInfo target = findTargetWindow();
        if (target == null) {
            lastStatus = "Ενεργό — περιμένει το ChatGPT στην οθόνη";
            resetIfTargetAbsent();
            return;
        }

        final Rect targetBounds = new Rect();
        target.getBoundsInScreen(targetBounds);
        if (targetBounds.isEmpty()) return;

        final TreeSnap tree = scanTree(target, targetBounds);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            shotInfo = "χωρίς screenshot (Android <11)";
            decide(tree, Status.UNKNOWN, null);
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
                            resetIfTargetAbsent();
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

    // ------------------------------------------------------- label (tree) mode

    private static final class Spot {
        final String label; final float x, y; final int top; final Rect rect;
        Spot(String label, float x, float y, int top, Rect rect) { this.label = label; this.x = x; this.y = y; this.top = top; this.rect = rect; }
    }

    private static final class Item {
        String label = "", hint = ""; final Rect r = new Rect();
        boolean clickable, enabled, visible, editable;
    }

    private static final class TreeSnap {
        boolean generating, settling;
        int textNodes;
        final ArrayList<String> labels = new ArrayList<>();
        final ArrayList<Spot> spots = new ArrayList<>();
    }

    private TreeSnap scanTree(AccessibilityWindowInfo window, Rect bounds) {
        AccessibilityNodeInfo root;
        try { root = window.getRoot(); } catch (RuntimeException e) { return null; }
        if (root == null) return null;
        ArrayList<Item> items = new ArrayList<>();
        long[] hash = {7};
        collect(root, 0, items, hash);
        TreeSnap t = new TreeSnap();
        t.settling = hash[0] != lastHash;
        lastHash = hash[0];
        int composerTop = Integer.MAX_VALUE;
        for (Item it : items) {
            if (!it.label.isEmpty()) t.textNodes++;
            if (it.clickable && it.visible && AutoTapPolicy.stopLabel(it.label)) t.generating = true;
            if (it.visible && (it.editable || AutoTapPolicy.composerHint(it.hint) || AutoTapPolicy.composerHint(it.label))) {
                composerTop = Math.min(composerTop, it.r.top);
            }
        }
        int limitBottom = composerTop == Integer.MAX_VALUE
                ? bounds.top + Math.round(bounds.height() * 0.85f) : composerTop;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int minH = (int) (24 * dm.density), maxH = (int) (120 * dm.density);
        for (Item it : items) {
            if (AutoTapPolicy.candidate(it.label, it.r.left, it.r.top, it.r.right, it.r.bottom,
                    it.clickable, it.enabled, it.visible, bounds.width(), minH, maxH, limitBottom)) {
                String label = it.label.trim();
                t.labels.add(label);
                t.spots.add(new Spot(label, it.r.centerX(), it.r.centerY(), it.r.top, new Rect(it.r)));
            }
        }
        return t;
    }

    private void collect(AccessibilityNodeInfo n, int depth, List<Item> out, long[] hash) {
        if (n == null || depth > 45 || out.size() >= MAX_NODES) return;
        Item it = new Item();
        CharSequence t = n.getText(), d = n.getContentDescription(), h = n.getHintText();
        String text = t == null ? "" : t.toString().trim();
        String desc = d == null ? "" : d.toString().trim();
        it.label = !text.isEmpty() ? text : desc;
        it.hint = h == null ? "" : h.toString();
        hash[0] = hash[0] * 31 + text.hashCode();
        n.getBoundsInScreen(it.r);
        it.clickable = n.isClickable();
        it.enabled = n.isEnabled();
        it.visible = n.isVisibleToUser();
        it.editable = n.isEditable();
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

    private void decide(TreeSnap tree, Status status, ButtonBounds visualButton) {
        boolean usable = tree != null && tree.textNodes >= MIN_TEXT_NODES;
        boolean generating = status == Status.BLUE || (tree != null && tree.generating);
        if (usable) treeMode(tree, generating);
        else legacyMode(tree, status, visualButton);
    }

    private void treeMode(TreeSnap tree, boolean generating) {
        AutoTapEngine.Decision d = engine.step(generating, tree.settling, tree.labels, SystemClock.elapsedRealtime());
        lastStatus = "Ενεργό (ετικέτες) — " + (generating ? "το ChatGPT γράφει" : tree.settling ? "η οθόνη αλλάζει" : "ηρεμία")
                + " • κουμπιά: " + tree.labels.size() + " • πατήματα: " + engine.clicks() + "/" + engine.cap
                + " • screenshot: " + shotInfo;
        switch (d.kind) {
            case CLICK: {
                Spot best = null;
                for (Spot s : tree.spots) if (s.label.equals(d.label) && (best == null || s.top > best.top)) best = s;
                if (best == null || !tapAt(best.x, best.y)) stopAuto("δεν μπόρεσα να πατήσω το κουμπί");
                else lastStatus = "Πάτησα: " + d.label;
                break;
            }
            case STOP_AMBIGUOUS: stopAuto("εμφανίστηκαν πολλά νέα κουμπιά, δεν μάντεψα"); break;
            case STOP_UNCONFIRMED: stopAuto("δεν επιβεβαιώθηκε το πάτημα «" + d.label + "»"); break;
            case STOP_CAP: stopAuto("έφτασε το όριο πατημάτων"); break;
            default: break;
        }
    }

    private void legacyMode(TreeSnap tree, Status status, ButtonBounds button) {
        lastStatus = "Ενεργό (οπτικά) — " + status + " • κουμπί: " + (button == null ? "όχι" : "ναι")
                + " • πατήματα: " + legacyTaps + "/" + engine.cap + " • screenshot: " + shotInfo
                + (tree == null ? " • χωρίς δέντρο" : " • κείμενα στο δέντρο: " + tree.textNodes);
        if (status != Status.WHITE) return;
        if (button == null) {
            resetIfTargetAbsent();
            return;
        }
        missesAfterTap = 0;
        if (tapLatched || tapDispatchPending) return;
        long now = SystemClock.elapsedRealtime();
        if (lastLegacyTapAt != 0 && now - lastLegacyTapAt < LEGACY_COOLDOWN_MS) return;
        if (legacyTaps >= engine.cap) { stopAuto("έφτασε το όριο πατημάτων"); return; }
        if (tapAt(button.centerX, button.centerY)) {
            legacyTaps++;
            lastLegacyTapAt = now;
        }
    }

    private boolean tapAt(float x, float y) {
        Path tapPath = new Path();
        tapPath.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(tapPath, 0, 80))
                .build();
        tapDispatchPending = true;
        boolean dispatched = dispatchGesture(gesture, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gestureDescription) {
                tapDispatchPending = false;
                tapLatched = true;
            }
            @Override public void onCancelled(GestureDescription gestureDescription) {
                tapDispatchPending = false;
                tapLatched = false;
            }
        }, handler);
        if (!dispatched) {
            tapDispatchPending = false;
            tapLatched = false;
        }
        return dispatched;
    }

    // ------------------------------------------------------------ visual mode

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
        if (status == Status.BLUE) {
            tapLatched = false;
            missesAfterTap = 0;
        }
        // The pixel search only matters when the target app is opaque to accessibility (mode B).
        ButtonBounds button = null;
        boolean usable = tree != null && tree.textNodes >= MIN_TEXT_NODES;
        // Label mode taps the primary (dark, filled) button only; outlined secondary buttons are ignored (3.2).
        if (usable) keepDarkCandidates(frame, tree);
        if (!usable && status == Status.WHITE) {
            // Find a wide dark pill near the chat composer; choose the lowest candidate.
            button = findNearestDarkButton(frame, left, right, top, bottom);
        }
        decide(tree, status, button);
    }

    private void keepDarkCandidates(Bitmap frame, TreeSnap tree) {
        for (int i = tree.spots.size() - 1; i >= 0; i--) {
            if (!isDark(frame, tree.spots.get(i).rect)) {
                tree.spots.remove(i);
                tree.labels.remove(i);
            }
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

    private ButtonBounds findNearestDarkButton(Bitmap b, int left, int right, int top, int bottom) {
        int w = right - left, h = bottom - top;
        int yStart = top + Math.round(h * 0.40f);
        int yEnd = top + Math.round(h * 0.86f);
        int xStart = left + Math.round(w * 0.035f);
        int xEnd = right - Math.round(w * 0.035f);
        int minWidth = Math.round(w * 0.52f);
        int maxWidth = Math.round(w * 0.97f);
        int minHeight = Math.max(12, Math.round(h * 0.018f));
        int maxHeight = Math.max(minHeight + 1, Math.round(h * 0.105f));
        int rowW = xEnd - xStart;
        if (rowW <= 0 || yEnd > b.getHeight() || xEnd > b.getWidth()) return null;

        int[] pixels = new int[rowW];
        ArrayList<Row> rows = new ArrayList<>();
        for (int y = yStart; y < yEnd; y++) {
            // One bulk read per row (3.1): per-pixel getPixel over the whole band was slow on the main thread.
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
                rows.add(new Row(y, minX, maxX));
            }
        }

        ButtonBounds best = null;
        int i = 0;
        while (i < rows.size()) {
            int j = i + 1;
            while (j < rows.size() && rows.get(j).y <= rows.get(j - 1).y + 2) j++;
            int yTop = rows.get(i).y, yBottom = rows.get(j - 1).y;
            int boxHeight = yBottom - yTop + 1;
            if (boxHeight >= minHeight && boxHeight <= maxHeight) {
                int bx1 = xEnd, bx2 = xStart;
                for (int k = i; k < j; k++) {
                    bx1 = Math.min(bx1, rows.get(k).left);
                    bx2 = Math.max(bx2, rows.get(k).right);
                }
                ButtonBounds candidate = new ButtonBounds(
                        (bx1 + bx2) / 2f, (yTop + yBottom) / 2f, yBottom);
                if (best == null || candidate.bottom > best.bottom) best = candidate;
            }
            i = j;
        }
        return best;
    }

    private void resetIfTargetAbsent() {
        if (tapLatched && ++missesAfterTap >= RESET_AFTER_MISSES) {
            tapLatched = false;
            missesAfterTap = 0;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private enum Status { BLUE, WHITE, UNKNOWN }

    private static final class Row {
        final int y, left, right;
        Row(int y, int left, int right) { this.y = y; this.left = left; this.right = right; }
    }

    private static final class ButtonBounds {
        final float centerX, centerY;
        final int bottom;
        ButtonBounds(float centerX, float centerY, int bottom) {
            this.centerX = centerX; this.centerY = centerY; this.bottom = bottom;
        }
    }
}
