package gr.actioncarddemo.app;

/** Counts local demo button presses using the state before each press. */
final class TapTally {
 private long correct, wrong;
 TapTally(long correct,long wrong){this.correct=Math.max(0,correct);this.wrong=Math.max(0,wrong);}
 long correct(){return correct;}
 long wrong(){return wrong;}
 void record(boolean responding){
  if(responding){if(wrong<Long.MAX_VALUE)wrong++;}
  else if(correct<Long.MAX_VALUE)correct++;
 }
}
