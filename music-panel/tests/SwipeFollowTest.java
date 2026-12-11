package gr.musicpanel.app;

import java.util.Arrays;

/** javac -d out ScreenSignature.java JumpArrow.java SwipeFollow.java SwipeFollowTest.java && java -cp out gr.musicpanel.app.SwipeFollowTest */
public final class SwipeFollowTest {
    static int n;
    static void check(boolean ok) { n++; if (!ok) throw new AssertionError("case " + n); }
    static int[] grid(int top, int bottom) {
        int[] g = new int[ScreenSignature.COLS * ScreenSignature.ROWS];
        int half = g.length / 2;
        Arrays.fill(g, 0, half, top);
        Arrays.fill(g, half, g.length, bottom);
        return g;
    }
    public static void main(String[] args) {
        SwipeFollow f = new SwipeFollow();
        int[] a = grid(255, 255), b = grid(100, 255), b2 = grid(100, 50);
        check(f.decide(0, null) == 0);
        check(f.decide(0, a) == 1);                    // nothing known yet: swipe
        f.swiped(0, a);
        check(f.decide(600, b) == 1);                  // upper half moved: keep following
        f.swiped(600, b);
        check(f.decide(1200, b) == -1);                // nothing moved: at the end
        check(f.decide(2000, b2) == -1);               // inside the 4 s backoff, even though content changed
        check(f.decide(6000, b2) == 1);                // backoff over and new content: try again
        f.swiped(6000, b2);
        check(f.decide(6600, b2) == -1);               // that swipe moved nothing either
        check(f.decide(11000, b2) == -1);              // nothing new since: stay quiet
        check(f.decide(11000, b) == 1);                // content changed: try again
        f.reset();
        check(f.decide(20000, b2) == 1);
        System.out.println("PASS: " + n + " swipe follow checks");
    }
}
