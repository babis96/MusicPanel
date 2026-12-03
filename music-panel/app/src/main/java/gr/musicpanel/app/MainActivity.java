package gr.musicpanel.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Visual companion for the existing MyMusic player. Only the user's explicit launch actions. */
public final class MainActivity extends Activity {
 private TextView status;
 private static final String MUSIC_PACKAGE="com.mymusicapp";
 private static final int BACKGROUND=0xff111827, PANEL=0xff1f2937, TEXT=0xfff3f4f6, MUTED=0xffb6c2d2;
 private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
 private GradientDrawable rounded(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));return d;}
 private TextView text(String value,int size,int color){
  TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);return v;
 }
 private void button(LinearLayout parent,String title,boolean primary,Runnable action){
  Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(primary?Color.WHITE:TEXT);b.setTextSize(15);
  b.setBackground(rounded(primary?0xff2563eb:0xff374151));b.setMinHeight(dp(48));b.setPadding(dp(12),dp(8),dp(12),dp(8));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);parent.addView(b,lp);b.setOnClickListener(v->action.run());
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(BACKGROUND);getWindow().setNavigationBarColor(BACKGROUND);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BACKGROUND);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(14),dp(16),dp(14));scroll.addView(root);
  TextView title=text("MusicPanel",25,TEXT);title.setTypeface(null,Typeface.BOLD);root.addView(title);
  TextView subtitle=text("MyMusic • συνοδευτικό παράθυρο",13,MUTED);root.addView(subtitle);
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(12),dp(12),dp(12),dp(12));box.setBackground(rounded(PANEL));
  LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,-2);blp.topMargin=dp(14);root.addView(box,blp);
  status=text("",15,TEXT);status.setGravity(Gravity.START);box.addView(status);
  button(box,"Άνοιγμα MyMusic δίπλα",true,()->open(true));
  button(box,"Άνοιγμα MyMusic κανονικά",false,()->open(false));
  button(box,"Έλεγχος κατάστασης παραθύρου",false,this::refresh);
  TextView note=text("Ο μουσικός player παραμένει ξεχωριστή εφαρμογή. Χρησιμοποίησε τα δικά του χειριστήρια. Το Android αποφασίζει αν είναι διαθέσιμη η διαιρεμένη οθόνη.",13,MUTED);
  note.setPadding(0,dp(14),0,0);root.addView(note);setContentView(scroll);refresh();
 }
 private Intent musicIntent(boolean adjacent){
  Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
   .setComponent(new ComponentName(MUSIC_PACKAGE,MUSIC_PACKAGE+".MainActivity"))
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  if(adjacent)i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
  return i;
 }
 private void open(boolean adjacent){
  try{startActivity(musicIntent(adjacent));}
  catch(RuntimeException e){status.setText("Δεν ήταν δυνατό να ανοίξει το εγκατεστημένο MyMusic.");}
 }
 private void refresh(){
  boolean available=musicIntent(false).resolveActivity(getPackageManager())!=null;
  status.setText((available?"MyMusic: εγκατεστημένο":"MyMusic: δεν βρέθηκε")+"\n"+(isInMultiWindowMode()?"Διαιρεμένη οθόνη: ενεργή":"Διαιρεμένη οθόνη: ανενεργή"));
 }
 @Override protected void onResume(){super.onResume();if(status!=null)refresh();}
 @Override public void onMultiWindowModeChanged(boolean active,Configuration configuration){super.onMultiWindowModeChanged(active,configuration);if(status!=null)refresh();}
}
