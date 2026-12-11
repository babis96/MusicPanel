package gr.musicpanel.app;
public final class SplitLayoutTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static SplitLayout m(int y,int h){return SplitLayout.measure(true,0,y,1080,h,0,0,1080,2400);}
 public static void main(String[] args){
  check(m(1600,800).state==SplitLayout.State.READY);
  check(m(1728,672).state==SplitLayout.State.READY);
  check(m(1488,912).state==SplitLayout.State.READY);
  check(m(1729,671).state==SplitLayout.State.SMALL);
  check(m(1487,913).state==SplitLayout.State.LARGE);
  check(m(1200,1200).state==SplitLayout.State.LARGE);
  check(m(0,800).state==SplitLayout.State.TOP);
  check(m(600,800).state==SplitLayout.State.UNKNOWN);
  check(m(0,2400).state==SplitLayout.State.UNKNOWN);
  check(m(1600,0).state==SplitLayout.State.UNKNOWN);
  check(m(1800,800).state==SplitLayout.State.UNKNOWN);
  check(SplitLayout.measure(true,1600,0,800,1080,0,0,2400,1080).state==SplitLayout.State.SIDE);
  check(SplitLayout.measure(false,0,0,1080,2400,0,0,1080,2400).state==SplitLayout.State.FULL);
  check(SplitLayout.measure(true,0,1630,1080,800,0,30,1080,2400).percent==33);
  check(m(1600,800).key().equals("READY:33"));
  check(!m(600,800).verticalRatio());check(m(600,800).percent==-1);
  check(m(1600,800).verticalRatio());check(m(1600,800).caption().contains("30%"));
  check(!SplitLayout.measure(true,1600,0,800,1080,0,0,2400,1080).verticalRatio());
  check(SplitLayout.measure(true,40,1600,1080,800,0,0,1080,2400).state==SplitLayout.State.UNKNOWN);
  check(SplitLayout.twoColumns(320,1f));check(!SplitLayout.twoColumns(319,1f));check(!SplitLayout.twoColumns(360,1.3f));check(!SplitLayout.twoColumns(360,0f));
  check(SplitLayout.TARGET==30&&SplitLayout.MIN==28&&SplitLayout.MAX==38);
  check(m(1200,1200).adjustment().contains("28–38%"));
  check(m(1600,800).adjustment().contains("εντός"));
  String report=SplitLayout.diagnostic(true,34,0,1600,1080,800,0,0,1080,2400);
  check(report.contains("READY")&&report.contains("33%")&&report.contains("API 34"));
  check(!report.contains("https://"));
  check(SplitLayout.diagnostic(true,34,0,0,0,0,0,0,0,0).contains("unknown"));
  check(SplitLayout.diagnostic(false,34,0,0,1080,2400,0,0,1080,2400).contains("FULL"));
  System.out.println("PASS: 32 split geometry, target guide, diagnostics and adaptive checks");
 }
}
