package gr.musicpanel.app;
public final class PanelUxTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  check(PanelUx.columns(320,1f));check(!PanelUx.columns(319,1f));check(!PanelUx.columns(360,1.3f));check(!PanelUx.columns(360,0f));
  check(PanelUx.contrast(PanelUx.LIGHT_TEXT,PanelUx.LIGHT_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_MUTED,PanelUx.LIGHT_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_TEXT,PanelUx.LIGHT_SURFACE)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_MUTED,PanelUx.LIGHT_SURFACE)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_TEXT,PanelUx.DARK_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_MUTED,PanelUx.DARK_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_TEXT,PanelUx.DARK_SURFACE)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_MUTED,PanelUx.DARK_SURFACE)>=4.5);
  System.out.println("PASS: "+n+" palette, column and contrast checks");
 }
}
