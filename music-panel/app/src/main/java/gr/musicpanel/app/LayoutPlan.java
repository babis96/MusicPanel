package gr.musicpanel.app;

/**
 * Plans the divider drag that gives the MusicPanel window 30% of the split screen and the chat 70%.
 * Pure geometry with no Android dependencies. Rectangles are {left, top, right, bottom} in screen pixels.
 */
final class LayoutPlan {
    static final int TARGET = 30, MIN = 26, MAX = 36;

    enum Kind { WAIT, DONE, DRAG }

    final Kind kind;
    final int percent, fromX, fromY, toY;

    private LayoutPlan(Kind kind, int percent, int fromX, int fromY, int toY) {
        this.kind = kind; this.percent = percent; this.fromX = fromX; this.fromY = fromY; this.toY = toY;
    }

    static LayoutPlan evaluate(int[] own, int[] chat, int[] divider) {
        if (own == null || chat == null) return new LayoutPlan(Kind.WAIT, -1, 0, 0, 0);
        int ow = own[2] - own[0], oh = own[3] - own[1], cw = chat[2] - chat[0], ch = chat[3] - chat[1];
        if (ow <= 0 || oh <= 0 || cw <= 0 || ch <= 0) return new LayoutPlan(Kind.WAIT, -1, 0, 0, 0);
        int overlap = Math.min(own[2], chat[2]) - Math.max(own[0], chat[0]);
        if (overlap < 0.8f * Math.min(ow, cw)) return new LayoutPlan(Kind.WAIT, -1, 0, 0, 0); // side by side
        boolean panelAbove = own[1] < chat[1];
        if (panelAbove ? own[3] > chat[1] + 8 : chat[3] > own[1] + 8) return new LayoutPlan(Kind.WAIT, -1, 0, 0, 0); // overlapping
        int percent = Math.round(100f * oh / (oh + ch));
        if (percent >= MIN && percent <= MAX) return new LayoutPlan(Kind.DONE, percent, 0, 0, 0);
        int top = Math.min(own[1], chat[1]), bottom = Math.max(own[3], chat[3]);
        int span = bottom - top;
        int toY = panelAbove ? top + Math.round(span * TARGET / 100f) : top + Math.round(span * (100 - TARGET) / 100f);
        int fromX, fromY;
        if (divider != null && divider[2] > divider[0] && divider[3] > divider[1]) {
            fromX = (divider[0] + divider[2]) / 2;
            fromY = (divider[1] + divider[3]) / 2;
        } else {
            fromX = (Math.max(own[0], chat[0]) + Math.min(own[2], chat[2])) / 2;
            fromY = panelAbove ? (own[3] + chat[1]) / 2 : (chat[3] + own[1]) / 2;
        }
        if (Math.abs(toY - fromY) < 24) return new LayoutPlan(Kind.DONE, percent, 0, 0, 0);
        return new LayoutPlan(Kind.DRAG, percent, fromX, fromY, toY);
    }
}
