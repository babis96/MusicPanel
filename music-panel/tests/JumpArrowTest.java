package gr.musicpanel.app;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** javac -d out JumpArrow.java JumpArrowTest.java && java -cp out gr.musicpanel.app.JumpArrowTest <screenshots-dir> <video-frames-dir> */
public final class JumpArrowTest {
    static int fails;
    static float density = 2.0f;
    static int[] run(File f, int bottom) throws Exception {
        BufferedImage im = ImageIO.read(f);
        return JumpArrow.find((x, y) -> im.getRGB(x, y), im.getWidth(), im.getHeight(), 0, 0, im.getWidth(), bottom, density);
    }
    static void expectNear(String name, int[] got, int x, int y) {
        boolean ok = got != null && Math.abs(got[0] - x) <= 12 && Math.abs(got[1] - y) <= 12;
        if (!ok) { fails++; System.out.println("FAIL " + name + ": " + (got == null ? "none" : got[0] + "," + got[1]) + " expected near " + x + "," + y); }
    }
    static void expectNone(String name, int[] got) {
        if (got != null) { fails++; System.out.println("FAIL " + name + ": false positive at " + got[0] + "," + got[1]); }
    }
    public static void main(String[] a) throws Exception {
        File shots = new File(a[0]), frames = new File(a[1]);
        File[] list = frames.listFiles((d, name) -> name.endsWith(".png"));
        int n = 0;
        for (float d : new float[]{1.75f, 2.0f, 2.25f}) {
            density = d;
            expectNear("arrow over text @" + d, run(new File(shots, "1000017378.png"), 795), 361, 520);
            expectNear("arrow full screen @" + d, run(new File(shots, "1000016624.png"), 1530), 361, 1250);
            expectNone("no arrow 1 @" + d, run(new File(shots, "1000017369.png"), 1105));
            expectNone("no arrow 2 @" + d, run(new File(shots, "1000017357.png"), 800));
            expectNone("text page, arrow absent @" + d, run(new File(shots, "1000017395.png"), 1105));
            for (File f : list) { n++; expectNone("video " + f.getName() + " @" + d, run(f, 795)); }
        }
        System.out.println(fails == 0 ? "ALL PASSED (" + n + " video checks)" : fails + " FAILED");
        if (fails != 0) System.exit(1);
    }
}
