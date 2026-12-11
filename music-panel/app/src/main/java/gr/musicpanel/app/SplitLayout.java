package gr.musicpanel.app;

/** Classifies only the app's own window; does not identify or control its neighbour. */
final class SplitLayout {
 enum State { FULL, UNKNOWN, SIDE, TOP, SMALL, LARGE, READY }
 static final int TARGET=30, MIN=28, MAX=38;
 final State state; final int percent;
 private SplitLayout(State s,int p){state=s;percent=p;}
 static SplitLayout measure(boolean split,int x,int y,int w,int h,int fx,int fy,int fw,int fh){
  if(!split)return new SplitLayout(State.FULL,-1);
  if(w<=0||h<=0||fw<=0||fh<=0||w>fw||h>fh)return new SplitLayout(State.UNKNOWN,-1);
  double wr=(double)w/fw,hr=(double)h/fh;
  if(hr>=.80&&wr<.80)return new SplitLayout(State.SIDE,(int)Math.round(wr*100));
  if(wr<.80||hr>=.90)return new SplitLayout(State.UNKNOWN,-1);
  int pct=(int)Math.round(hr*100);
  // Task bounds should share the maximum metrics coordinate space. Reject ambiguous placement.
  long top=(long)y-fy,bottom=(long)fy+fh-y-h;
  if(top<0||bottom<0||Math.abs((long)x-fx)>fw*.12||(long)x+w>(long)fx+fw)return new SplitLayout(State.UNKNOWN,-1);
  if(top<=fh*.12&&bottom>fh*.20)return new SplitLayout(State.TOP,pct);
  if(bottom>fh*.12||top<fh*.20)return new SplitLayout(State.UNKNOWN,-1);
  if(hr<MIN/100.0)return new SplitLayout(State.SMALL,pct);
  if(hr>MAX/100.0)return new SplitLayout(State.LARGE,pct);
  return new SplitLayout(State.READY,pct);
 }
 String key(){return state.name()+":"+percent;}
 boolean verticalRatio(){return state==State.TOP||state==State.SMALL||state==State.LARGE||state==State.READY;}
 static boolean twoColumns(int widthDp,float fontScale){return widthDp>=320&&fontScale<=1.2f&&fontScale>0;}
 String caption(){return verticalRatio()?"Panel "+percent+"% · στόχος "+TARGET+"%":"Στόχος: ChatGPT επάνω, panel κάτω ("+TARGET+"%)";}
 String adjustment(){
  if(state==State.SMALL||state==State.LARGE)return "Στόχος "+TARGET+"% · αποδεκτό "+MIN+"–"+MAX+"%";
  if(state==State.READY)return "Το παράθυρο του panel είναι εντός του στόχου.";
  return "Η αναλογία δεν μπορεί ακόμη να επιβεβαιωθεί.";
 }
 static String diagnostic(boolean split,int sdk,int x,int y,int w,int h,int fx,int fy,int fw,int fh){
  SplitLayout l=measure(split,x,y,w,h,fx,fy,fw,fh);
  return "MusicPanel UX · Android API "+sdk+"\nMulti-window: "+split+"\nWindow: "+x+","+y+" "+w+"×"+h+"\nMaximum: "+fx+","+fy+" "+fw+"×"+fh+"\nLayout: "+l.state+"\nVertical panel ratio: "+(l.verticalRatio()?l.percent+"%":"unknown")+"\nTarget: "+MIN+"–"+MAX+"% ("+TARGET+"%)";
 }
 String message(){
  switch(state){
   case FULL:return "Το MusicPanel ανοίγει το ChatGPT σε διαιρεμένη οθόνη.";
   case TOP:return "Το panel φαίνεται επάνω. Βάλε το ChatGPT επάνω και το MusicPanel κάτω.";
   case SIDE:return "Η διάταξη είναι δίπλα-δίπλα. Χρησιμοποίησε κατακόρυφη οθόνη.";
   case SMALL:return "↑ Σύρε τον διαχωριστή προς τα επάνω." ;
   case LARGE:return "↓ Σύρε τον διαχωριστή προς τα κάτω." ;
   case READY:return "Διάταξη panel εντός στόχου";
   default:return "Δεν επιβεβαιώθηκε η διάταξη. Έλεγξε τη διαιρεμένη οθόνη.";
  }
 }
}
