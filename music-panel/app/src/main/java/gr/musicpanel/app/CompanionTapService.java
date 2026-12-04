package gr.musicpanel.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Companion-panel visual watcher.
 *
 * Watches the configured app's window, detects a white (non-blue) chat control,
 * locates the nearest dark, wide button above it, and taps its center once.
 * Requires Android 11/API 30+ for AccessibilityService.takeScreenshot().
 */
public final class CompanionTapService extends AccessibilityService {
    public static final String PREFS = "companion_panel";
    public static final String KEY_ENABLED = "auto_tap_enabled";
    public static final String KEY_TARGET_PACKAGE = "target_package";
    private static final long SCAN_INTERVAL_MS = 1200L;
    private static final int RESET_AFTER_MISSES = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scanPending;
    private boolean tapLatched;
    private boolean tapDispatchPending;
    private int missesAfterTap;

    private final Runnable scanLoop = new Runnable() {
        @Override public void run() {
            scanPending = false;
            if (!isEnabledByPanel()) { scheduleNextScan(); return; }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) captureAndInspect();
            scheduleNextScan();
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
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
    public void onDestroy() {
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

    @android.annotation.TargetApi(Build.VERSION_CODES.R)     private void captureAndInspect() {
        final AccessibilityWindowInfo target = findTargetWindow();
        if (target == null) {
            resetIfTargetAbsent();
            return;
        }

        final android.graphics.Rect targetBounds = new android.graphics.Rect();
        target.getBoundsInScreen(targetBounds);
        if (targetBounds.isEmpty()) return;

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
                            }
                        } catch (RuntimeException ignored) {
                            // A later scan can retry if the display cannot be captured.
                        } finally {
                            if (buffer != null) buffer.close();
                        }

                        if (bitmap == null) {
                            resetIfTargetAbsent();
                            return;
                        }
                        try {
                            inspectFrame(bitmap, targetBounds);
                        } finally {
                            bitmap.recycle();
                        }
                    }

                    @Override public void onFailure(int errorCode) {
                        // Do not tap on a failed or stale capture.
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

    private void inspectFrame(Bitmap frame, android.graphics.Rect window) {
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
            return;
        }
        if (status != Status.WHITE) return;

        // Find a wide dark pill near the chat composer; choose the lowest candidate.
        ButtonBounds button = findNearestDarkButton(frame, left, right, top, bottom);
        if (button == null) {
            resetIfTargetAbsent();
            return;
        }
        missesAfterTap = 0;
        if (tapLatched || tapDispatchPending) return;

        float x = button.centerX;
        float y = button.centerY;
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

        ArrayList<Row> rows = new ArrayList<>();
        for (int y = yStart; y < yEnd; y++) {
            int darkCount = 0, minX = xEnd, maxX = xStart;
            for (int x = xStart; x < xEnd; x++) {
                int c = b.getPixel(x, y);
                if (Color.red(c) < 70 && Color.green(c) < 70 && Color.blue(c) < 70) {
                    darkCount++;
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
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
