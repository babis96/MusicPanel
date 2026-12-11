package gr.musicpanel.app;

/** javac -d out LayoutPlan.java LayoutPlanTest.java && java -cp out gr.musicpanel.app.LayoutPlanTest */
public final class LayoutPlanTest {
    static int n;
    static void check(boolean ok) { n++; if (!ok) throw new AssertionError("case " + n); }
    static int[] r(int l, int t, int rr, int b) { return new int[]{l, t, rr, b}; }
    public static void main(String[] args) {
        // phone 720x1612: chat on top, panel below, 50/50 -> drag the divider down to 70% of the span
        LayoutPlan p = LayoutPlan.evaluate(r(0, 812, 720, 1612), r(0, 0, 720, 795), r(0, 795, 720, 812));
        check(p.kind == LayoutPlan.Kind.DRAG && p.percent == 50);
        check(p.fromY == 803 && p.fromX == 360 && p.toY == 1128);
        // already about 30% -> nothing to do
        p = LayoutPlan.evaluate(r(0, 1130, 720, 1612), r(0, 0, 720, 1112), r(0, 1112, 720, 1130));
        check(p.kind == LayoutPlan.Kind.DONE && p.percent == 30);
        // the 1/3 snap the system offers is accepted too
        p = LayoutPlan.evaluate(r(0, 1075, 720, 1612), r(0, 0, 720, 1060), null);
        check(p.kind == LayoutPlan.Kind.DONE && p.percent == 34);
        // panel on top, 50/50 -> divider goes up to 30% of the span
        p = LayoutPlan.evaluate(r(0, 0, 720, 795), r(0, 812, 720, 1612), null);
        check(p.kind == LayoutPlan.Kind.DRAG && p.toY == 484 && p.fromY == 803);
        // panel far too small -> drag up to the target
        p = LayoutPlan.evaluate(r(0, 1400, 720, 1612), r(0, 0, 720, 1385), null);
        check(p.kind == LayoutPlan.Kind.DRAG && p.percent == 13 && p.toY == 1128);
        // missing window, side by side, overlapping windows -> wait
        check(LayoutPlan.evaluate(null, r(0, 0, 720, 795), null).kind == LayoutPlan.Kind.WAIT);
        check(LayoutPlan.evaluate(r(0, 0, 360, 1612), r(360, 0, 720, 1612), null).kind == LayoutPlan.Kind.WAIT);
        check(LayoutPlan.evaluate(r(0, 400, 720, 1612), r(0, 0, 720, 1612), null).kind == LayoutPlan.Kind.WAIT);
        check(LayoutPlan.evaluate(r(0, 0, 0, 0), r(0, 0, 720, 795), null).kind == LayoutPlan.Kind.WAIT);
        System.out.println("PASS: " + n + " split layout planning checks");
    }
}
