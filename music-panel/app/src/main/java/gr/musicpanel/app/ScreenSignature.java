package gr.musicpanel.app;

/**
 * Coarse brightness grid of the chat area, used to tell whether a scroll actually moved the content.
 * Pure pixel logic with no Android dependencies (tested on real video frames).
 */
final class ScreenSignature {
    private ScreenSignature() {}

    static final int COLS = 16, ROWS = 24;

    private static int luma(int c) {
        return (((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF)) / 3;
    }

    /** Samples the area between the top bar and the composer; coordinates are in the pixel source's space. */
    static int[] of(JumpArrow.Pixels p, int bitmapW, int bitmapH, int left, int top, int right, int bottom) {
        left = Math.max(0, left); top = Math.max(0, top);
        right = Math.min(bitmapW, right); bottom = Math.min(bitmapH, bottom);
        int w = right - left, h = bottom - top;
        int x0 = left + Math.round(w * 0.04f), x1 = right - Math.round(w * 0.04f);
        int y0 = top + Math.round(h * 0.12f), y1 = top + Math.round(h * 0.78f);
        int[] sig = new int[COLS * ROWS];
        if (x1 <= x0 || y1 <= y0) return sig;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int xa = x0 + (x1 - x0) * c / COLS, xb = x0 + (x1 - x0) * (c + 1) / COLS;
                int ya = y0 + (y1 - y0) * r / ROWS, yb = y0 + (y1 - y0) * (r + 1) / ROWS;
                int sx = Math.max(1, (xb - xa) / 4), sy = Math.max(1, (yb - ya) / 4);
                int min = 255;
                // Darkest sample of the cell: text strokes show up reliably, a single point would mostly hit blank paper.
                for (int y = ya; y < yb; y += sy) {
                    for (int x = xa; x < xb; x += sx) {
                        int l = luma(p.argb(Math.max(0, Math.min(bitmapW - 1, x)), Math.max(0, Math.min(bitmapH - 1, y))));
                        if (l < min) min = l;
                    }
                }
                sig[r * COLS + c] = min;
            }
        }
        return sig;
    }

    /** Like moved(), but looks only at the upper half of the area: new text at the bottom does not count, a scroll does. */
    static boolean movedTop(int[] a, int[] b) {
        if (a == null || b == null || a.length != b.length) return true;
        int limit = COLS * (ROWS / 2), diff = 0;
        for (int i = 0; i < limit; i++) if (Math.abs(a[i] - b[i]) > 40) diff++;
        return diff >= limit * 0.06f;
    }

    /** True when the two grids differ in at least 6% of their cells by more than 40 brightness levels. */
    static boolean moved(int[] a, int[] b) {
        if (a == null || b == null || a.length != b.length) return true;
        int diff = 0;
        for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - b[i]) > 40) diff++;
        return diff >= a.length * 0.06f;
    }
}
