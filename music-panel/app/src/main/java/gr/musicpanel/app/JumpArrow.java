package gr.musicpanel.app;

/**
 * Finds the chat's round "jump to bottom" arrow button (shown only while the conversation is not scrolled to its end).
 * Pure pixel logic with no Android dependencies: a uniformly light disc (two sample rings) with a dark vertical shaft
 * in its middle, horizontally near the window center. Verified on real screenshots and on 30 frames without the arrow.
 */
final class JumpArrow {
    private JumpArrow() {}

    interface Pixels { int argb(int x, int y); }

    private static int luma(int c) {
        return (((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF)) / 3;
    }

    /** Returns {centerX, centerY} in the same coordinates as the pixel source, or null when no arrow is visible. */
    static int[] find(Pixels p, int bitmapW, int bitmapH, int left, int top, int right, int bottom, float density) {
        left = Math.max(0, left); top = Math.max(0, top);
        right = Math.min(bitmapW, right); bottom = Math.min(bitmapH, bottom);
        int r = Math.round(20 * density);
        int half = Math.round(0.3f * r);
        int cxm = (left + right) / 2, dx = Math.round((right - left) * 0.12f);
        int[] best = null;
        int bestSpread = Integer.MAX_VALUE;
        for (int cy = top + r; cy < bottom - r; cy += 2) {
            for (int cx = cxm - dx; cx <= cxm + dx; cx += 2) {
                if (cx - r < 0 || cx + r >= bitmapW) continue;
                if (luma(p.argb(cx, cy)) >= 90) continue; // the shaft of the arrow is dark
                boolean shaft = false;
                for (int x = cx - 2; x <= cx + 2 && !shaft; x++) {
                    int dark = 0;
                    for (int y = cy - half; y <= cy + half; y++) if (luma(p.argb(x, y)) < 90) dark++;
                    shaft = dark >= 0.85f * (2 * half + 1);
                }
                if (!shaft) continue;
                int min = 255, max = 0;
                for (int ring = 0; ring < 2; ring++) {
                    float rr = ring == 0 ? 0.55f : 0.8f;
                    for (int k = 0; k < 16; k++) {
                        double a = k * Math.PI / 8;
                        int l = luma(p.argb(cx + (int) Math.round(rr * r * Math.cos(a)), cy + (int) Math.round(rr * r * Math.sin(a))));
                        if (l < min) min = l;
                        if (l > max) max = l;
                    }
                }
                if (min < 225 || max - min > 6) continue;
                if (max - min < bestSpread) { bestSpread = max - min; best = new int[]{cx, cy}; }
            }
        }
        return best;
    }
}
