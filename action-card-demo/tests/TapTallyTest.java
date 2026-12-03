package gr.actioncarddemo.app;
public final class TapTallyTest {
 public static void main(String[] args){
  TapTally t=new TapTally(0,0);
  t.record(false);t.record(false);t.record(true);t.record(false);
  if(t.correct()!=3||t.wrong()!=1)throw new AssertionError("state classification");
  TapTally restored=new TapTally(t.correct(),t.wrong());restored.record(true);
  if(restored.correct()!=3||restored.wrong()!=2)throw new AssertionError("restored counters");
  TapTally limit=new TapTally(Long.MAX_VALUE,Long.MAX_VALUE);limit.record(true);limit.record(false);
  if(limit.correct()!=Long.MAX_VALUE||limit.wrong()!=Long.MAX_VALUE)throw new AssertionError("overflow");
  System.out.println("PASS: local tap counter tests");
 }
}
