package gr.actioncarddemo.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Standalone visual demo. All buttons act only inside this screen. */
public final class MainActivity extends Activity {
 private boolean responding;
 private int scenarioIndex, position;
 private boolean started, interrupted;
 private TextView answerText, endingText, scenarioHeading;
 private LinearLayout actionSlot;
 private ScrollView transcript;
 private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable tick=new Runnable(){@Override public void run(){advance();}};
 private TapTally tally;
 private TextView correctCount,wrongCount;
 private TextView hint;
 private Button stateToggle;
 private android.widget.ImageButton stop;
 private static final int BG=0xfff7f7f7,INK=0xff171717,MUTED=0xff666666;
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 private TextView text(String value,int sp,int color,boolean bold){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
  if(bold)t.setTypeface(null,Typeface.BOLD);return t;
 }
 private GradientDrawable shape(int color,int radius,boolean border){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border)d.setStroke(dp(1),0xffdedede);return d;
 }
 private void add(LinearLayout parent,View child,int margin){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);parent.addView(child,lp);
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  responding=state!=null&&state.getBoolean("responding");
  started=state!=null&&state.getBoolean("started");
  interrupted=state!=null&&state.getBoolean("interrupted");
  scenarioIndex=state==null?0:Math.floorMod(state.getInt("scenario"),DemoResponse.COUNT);
  position=state==null?0:Math.max(0,Math.min(DemoResponse.END,state.getInt("position")));
  tally=new TapTally(state==null?0:state.getLong("correct"),state==null?0:state.getLong("wrong"));
  LinearLayout frame=new LinearLayout(this);frame.setOrientation(LinearLayout.VERTICAL);frame.setBackgroundColor(BG);
  ScrollView scroll=new ScrollView(this);transcript=scroll;scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
  frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(root);
  add(root,text("Action Cards · Τοπική προσομοίωση",14,MUTED,true),0);
  stateToggle=new Button(this);stateToggle.setAllCaps(false);stateToggle.setTextColor(Color.WHITE);stateToggle.setTextSize(13);stateToggle.setBackground(shape(0xff444444,20,false));stateToggle.setMinHeight(dp(44));add(root,stateToggle,10);
  stateToggle.setOnClickListener(v->{if(!responding)startDemo();});
  scenarioHeading=text("",17,INK,true);add(root,scenarioHeading,18);
  answerText=text("",18,INK,false);answerText.setLineSpacing(dp(4),1f);add(root,answerText,10);
  actionSlot=new LinearLayout(this);actionSlot.setOrientation(LinearLayout.VERTICAL);add(root,actionSlot,8);
  endingText=text("",17,INK,false);endingText.setLineSpacing(dp(4),1f);add(root,endingText,10);
  frame.addView(counters(),new LinearLayout.LayoutParams(-1,-2));
  frame.addView(composer(),new LinearLayout.LayoutParams(-1,-2));
  setContentView(frame);renderDemo();applyState();
 }
 @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putBoolean("responding",responding);out.putBoolean("started",started);out.putBoolean("interrupted",interrupted);out.putInt("scenario",scenarioIndex);out.putInt("position",position);out.putLong("correct",tally.correct());out.putLong("wrong",tally.wrong());}
 private LinearLayout counters(){
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(dp(16),dp(4),dp(16),dp(4));
  correctCount=text("",16,0xff00804a,true);wrongCount=text("",16,0xffb91c1c,true);
  correctCount.setGravity(Gravity.CENTER);wrongCount.setGravity(Gravity.CENTER);
  row.addView(correctCount,new LinearLayout.LayoutParams(0,-2,1f));row.addView(wrongCount,new LinearLayout.LayoutParams(0,-2,1f));
  updateCounters();return row;
 }
 private void updateCounters(){correctCount.setText("Σωστά κλικ: "+tally.correct());wrongCount.setText("Λάθος κλικ: "+tally.wrong());}
 private void recordTap(){tally.record(responding);updateCounters();}
 @Override protected void onStart(){super.onStart();if(responding)schedule();}
 @Override protected void onStop(){timer.removeCallbacks(tick);super.onStop();}
 private void schedule(){timer.removeCallbacks(tick);timer.postDelayed(tick,180);}
 private void startDemo(){
  if(started)scenarioIndex=(scenarioIndex+1)%DemoResponse.COUNT;
  started=true;interrupted=false;responding=true;position=0;actionSlot.removeAllViews();renderDemo();applyState();schedule();
 }
 private void advance(){
  if(!responding||isFinishing()||isDestroyed())return;
  position=DemoResponse.advance(position);
  if(position==DemoResponse.END)responding=false;
  renderDemo();applyState();
  if(responding)schedule();
 }
 private void stopDemo(){
  timer.removeCallbacks(tick);responding=false;interrupted=true;renderDemo();applyState();
 }
 private void renderDemo(){
  if(!started){scenarioHeading.setText("Δοκιμαστική συνομιλία");answerText.setText("Πάτησε Έναρξη προσομοίωσης για να εμφανιστεί μια προκαθορισμένη απάντηση.");endingText.setText("");return;}
  DemoResponse sample=DemoResponse.at(scenarioIndex);
  scenarioHeading.setText(sample.heading);
  answerText.setText(DemoResponse.reveal(sample.body,Math.min(position,DemoResponse.CARD),DemoResponse.CARD));
  if(position>=DemoResponse.CARD&&actionSlot.getChildCount()==0)example(actionSlot,"Επόμενη ενέργεια","✓",0xff00804a,sample.title,sample.detail,sample.action);
  endingText.setText(DemoResponse.reveal(sample.ending,Math.max(0,position-DemoResponse.CARD),DemoResponse.END-DemoResponse.CARD)+(interrupted?"\n\nΗ προσομοίωση διακόπηκε.":""));
 }
 private void applyState(){
  hint.setText(responding?"Follow up":"Ask ChatGPT");
  stop.setVisibility(responding?View.VISIBLE:View.GONE);
  stateToggle.setText(responding?"Εμφανίζεται απάντηση…":started?"Νέα δοκιμαστική απάντηση":"Έναρξη προσομοίωσης");stateToggle.setEnabled(!responding);
 }
 private void localFeedback(){Toast.makeText(this,"Τοπική προσομοίωση",Toast.LENGTH_SHORT).show();}
 private android.widget.ImageButton glyph(int res,String label,int background,int tint){
  android.widget.ImageButton b=new android.widget.ImageButton(this);b.setImageResource(res);b.setColorFilter(tint);b.setContentDescription(label);b.setBackground(shape(background,24,false));b.setPadding(dp(10),dp(10),dp(10),dp(10));b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);return b;
 }
 private LinearLayout composer(){
  LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);bottom.setPadding(dp(16),dp(6),dp(16),dp(8));bottom.setBackgroundColor(BG);
  LinearLayout bar=new LinearLayout(this);bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(4),dp(4),dp(4),dp(4));bar.setBackground(shape(Color.WHITE,30,true));add(bottom,bar,0);
  android.widget.ImageButton plus=glyph(R.drawable.ic_plus,"Προσθήκη (δοκιμή)",Color.WHITE,INK);bar.addView(plus,new LinearLayout.LayoutParams(dp(44),dp(44)));plus.setOnClickListener(v->{recordTap();localFeedback();});
  hint=text("",16,0xff858585,false);hint.setGravity(Gravity.CENTER);hint.setSingleLine(true);bar.addView(hint,new LinearLayout.LayoutParams(0,-2,1f));
  android.widget.ImageButton mic=glyph(R.drawable.ic_mic,"Μικρόφωνο (δοκιμή)",Color.WHITE,INK);bar.addView(mic,new LinearLayout.LayoutParams(dp(44),dp(44)));mic.setOnClickListener(v->{recordTap();localFeedback();});
  stop=glyph(R.drawable.ic_stop,"Διακοπή τοπικής προσομοίωσης",0xff04a9ef,Color.WHITE);bar.addView(stop,new LinearLayout.LayoutParams(dp(44),dp(44)));stop.setOnClickListener(v->{recordTap();stopDemo();});
  LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);nav.setGravity(Gravity.CENTER);add(bottom,nav,10);
  int[] icons={R.drawable.ic_home,R.drawable.ic_middle,R.drawable.ic_grid};String[] names={"Αρχική","Κεντρική καρτέλα (δοκιμή)","Πλέγμα (δοκιμή)"};
  for(int i=0;i<icons.length;i++){android.widget.ImageButton item=glyph(icons[i],names[i],i==0?0xffeaeaea:BG,i==0?INK:MUTED);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1f);lp.leftMargin=dp(4);lp.rightMargin=dp(4);nav.addView(item,lp);item.setOnClickListener(v->{recordTap();localFeedback();});}
  return bottom;
 }
 private void example(LinearLayout root,String heading,String symbol,int symbolColor,String title,String detail,String action){
  add(root,text(heading,19,INK,true),28);
  LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(15),dp(16),dp(15),dp(15));card.setBackground(shape(Color.WHITE,18,true));add(root,card,18);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);card.addView(row,new LinearLayout.LayoutParams(-1,-2));
  TextView icon=text(symbol,21,symbolColor,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(26),-2));
  LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.leftMargin=dp(8);row.addView(words,wp);
  add(words,text(title,18,INK,true),0);add(words,text(detail,16,MUTED,false),5);
  Button b=new Button(this);b.setAllCaps(false);b.setText(action);b.setTextSize(15);b.setTextColor(Color.WHITE);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(44));b.setPadding(dp(12),dp(5),dp(12),dp(5));b.setBackground(shape(INK,28,false));add(card,b,14);
  b.setOnClickListener(v->{recordTap();Toast.makeText(this,"Δοκιμαστικό κουμπί — καμία εξωτερική ενέργεια",Toast.LENGTH_SHORT).show();});
 }
}
