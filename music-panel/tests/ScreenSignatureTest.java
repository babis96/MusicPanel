package gr.musicpanel.app;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** javac -d out ScreenSignature.java JumpArrow.java ScreenSignatureTest.java && java -cp out gr.musicpanel.app.ScreenSignatureTest <dir with f_NN.png video frames> */
public final class ScreenSignatureTest {
    static int fails;
    static File dir;
    static int[] sig(String name) throws Exception {
        BufferedImage im = ImageIO.read(new File(dir, name));
        return ScreenSignature.of((x, y) -> im.getRGB(x, y), im.getWidth(), im.getHeight(), 0, 0, im.getWidth(), 795);
    }
    static void check(String name, boolean cond) { if (!cond) { fails++; System.out.println("FAIL " + name); } }
    public static void main(String[] a) throws Exception {
        dir = new File(a[0]);
        // consecutive seconds of the same page must not read as moved
        check("same page 1", !ScreenSignature.moved(sig("f_01.png"), sig("f_02.png")));
        check("same page 2", !ScreenSignature.moved(sig("f_61.png"), sig("f_62.png")));
        check("same page 3", !ScreenSignature.moved(sig("f_151.png"), sig("f_152.png")));
        // different pages of the chat (what a scroll produces) must read as moved
        check("generating vs answer", ScreenSignature.moved(sig("f_02.png"), sig("f_151.png")));
        check("answer pages", ScreenSignature.moved(sig("f_61.png"), sig("f_151.png")));
        check("null counts as moved", ScreenSignature.moved(null, sig("f_01.png")));
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        if (fails != 0) System.exit(1);
    }
}
