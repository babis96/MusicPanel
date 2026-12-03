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
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(root);
  add(root,text("Action Cards · Δοκιμή",14,MUTED,true),0);
  TextView intro=text("Ένα μόνο δυναμικό κουμπί, που αντιπροσωπεύει την καταλληλότερη επόμενη ενέργεια. Ο ΤΒ αποφασίζει τι χρειάζεται να γίνει και δημιουργεί το αντίστοιχο κουμπί.",20,INK,false);
  intro.setLineSpacing(dp(4),1f);add(root,intro,18);
  example(root,"Παράδειγμα 1 – Ολοκληρώθηκε μια υλοποίηση","✓",0xff00804a,"Η υλοποίηση ολοκληρώθηκε","Εκκρεμεί η πιστοποίηση του κώδικα.","♢  Εκτέλεση QA");
  example(root,"Παράδειγμα 2 – Χρειάζεται τοπικός έλεγχος","▣",INK,"Απαιτούνται διαγνωστικά συσκευής","Επόμενο βήμα: έλεγχος μέσω Termux.","▣  Προετοιμασία διαγνωστικών");
  example(root,"Παράδειγμα 3 – Η υπάρχουσα στρατηγική απέτυχε","⑂",0xffa35420,"Απαιτείται αλλαγή προσέγγισης","Η επανάληψη της ίδιας μεθόδου δεν προσφέρει πρόοδο.","Αλλαγή προσέγγισης");
  setContentView(scroll);
 }
 private void example(LinearLayout root,String heading,String symbol,int symbolColor,String title,String detail,String action){
  add(root,text(heading,19,INK,true),28);
  LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(15),dp(16),dp(15),dp(15));card.setBackground(shape(Color.WHITE,18,true));add(root,card,18);
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);card.addView(row,new LinearLayout.LayoutParams(-1,-2));
  TextView icon=text(symbol,21,symbolColor,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(26),-2));
  LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1);wp.leftMargin=dp(8);row.addView(words,wp);
  add(words,text(title,18,INK,true),0);add(words,text(detail,16,MUTED,false),5);
  Button b=new Button(this);b.setAllCaps(false);b.setText(action);b.setTextSize(15);b.setTextColor(Color.WHITE);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(44));b.setPadding(dp(12),dp(5),dp(12),dp(5));b.setBackground(shape(INK,28,false));add(card,b,14);
  b.setOnClickListener(v->Toast.makeText(this,"Δοκιμαστικό κουμπί — καμία εξωτερική ενέργεια",Toast.LENGTH_SHORT).show());
 }
}
