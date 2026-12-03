package gr.musicpanel.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Compact, user-operated MyMusic companion. Android owns the split-screen divider and order. */
public final class MainActivity extends Activity {
 private TextView status, description, title;
 private Button primary;
 private LinearLayout root, card;
 private static final String MUSIC_PACKAGE="gr.actioncarddemo.app";
 private static final int BACKGROUND=0xff111827, PANEL=0xff1f2937, TEXT=0xfff3f4f6, MUTED=0xffb6c2d2;
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 private GradientDrawable rounded(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));return d;}
 private TextView text(String value,int size,int color){
  TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(BACKGROUND);getWindow().setNavigationBarColor(BACKGROUND);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BACKGROUND);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);scroll.addView(root);
  title=text("MusicPanel",22,TEXT);title.setTypeface(null,Typeface.BOLD);root.addView(title);
  card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(rounded(PANEL));
  LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(6);root.addView(card,cp);
  status=text("",15,TEXT);status.setTypeface(null,Typeface.BOLD);card.addView(status);
  description=text("",13,MUTED);card.addView(description);
  primary=new Button(this);primary.setAllCaps(false);primary.setTextColor(Color.WHITE);primary.setTextSize(15);
  primary.setBackground(rounded(0xff2563eb));primary.setMinHeight(dp(48));primary.setPadding(dp(8),dp(4),dp(8),dp(4));
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.topMargin=dp(6);card.addView(primary,bp);
  primary.setOnClickListener(v->onPrimary());
  setContentView(scroll);refresh();
 }
 private Intent musicIntent(boolean adjacent){
  Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
   .setComponent(new ComponentName(MUSIC_PACKAGE,MUSIC_PACKAGE+".MainActivity"))
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  if(adjacent)i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
  return i;
 }
 private boolean installed(){return musicIntent(false).resolveActivity(getPackageManager())!=null;}
 private void onPrimary(){
  // Always recheck the current state on a real user tap. No external UI automation.
  if(!installed()){refresh();return;}
  if(isInMultiWindowMode()){showLayoutHelp();return;}
  try{startActivity(musicIntent(true));}
  catch(RuntimeException e){status.setText("Δεν ήταν δυνατό να ανοίξει το MyMusic.");}
 }
 private void showLayoutHelp(){
  new AlertDialog.Builder(this).setTitle("Διάταξη 1/3 – 2/3")
   .setMessage("Σύρε τη διαχωριστική γραμμή του Android ώστε το MusicPanel να έχει περίπου το 1/3 και το MyMusic τα 2/3. Για αντίστροφη σειρά, ξεκίνησε τη διαιρεμένη οθόνη από το MyMusic και επίλεξε MusicPanel ως δεύτερη εφαρμογή. Η διαθεσιμότητα εξαρτάται από τη συσκευή. Το MusicPanel δεν μετακινεί μόνο του τον διαχωριστή.")
   .setPositiveButton("Εντάξει",null).show();
 }
 private void refresh(){
  boolean available=installed(),split=isInMultiWindowMode();
  int h=getResources().getConfiguration().screenHeightDp;
  boolean compact=split&&h<340;
  root.setPadding(dp(compact?8:16),dp(compact?6:14),dp(compact?8:16),dp(compact?6:14));
  card.setPadding(dp(compact?8:12),dp(compact?6:12),dp(compact?8:12),dp(compact?6:12));
  title.setTextSize(compact?18:22);
  status.setText(!available?"Δεν βρέθηκε το MyMusic":split?"Διαιρεμένη οθόνη ενεργή":"MyMusic διαθέσιμο");
  description.setText(!available?"Εγκατάστησε το MyMusic για να συνεχίσεις.":split?"MusicPanel 1/3 · MyMusic 2/3 (στόχος)":"Άνοιξε τον μουσικό player σε διαιρεμένη οθόνη.");
  primary.setText(!available?"Απαιτείται MyMusic":split?"Οδηγίες διάταξης":"Άνοιγμα MyMusic δίπλα");
  primary.setEnabled(available);primary.setAlpha(available?1f:0.6f);
 }
 @Override protected void onResume(){super.onResume();if(status!=null)refresh();}
 @Override public void onMultiWindowModeChanged(boolean active,Configuration configuration){super.onMultiWindowModeChanged(active,configuration);if(status!=null)refresh();}
}
