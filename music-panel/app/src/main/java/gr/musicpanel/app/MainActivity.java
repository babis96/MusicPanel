
package gr.musicpanel.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;

/** Local project workspace. Every external action is initiated by the user. */
public final class MainActivity extends Activity {
 private int BG,PANEL,TEXT,MUTED,PRIMARY,ON_PRIMARY;
 private void palette(){
  boolean dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  BG=dark?PanelUx.DARK_BG:PanelUx.LIGHT_BG;PANEL=dark?PanelUx.DARK_SURFACE:PanelUx.LIGHT_SURFACE;
  TEXT=dark?PanelUx.DARK_TEXT:PanelUx.LIGHT_TEXT;MUTED=dark?PanelUx.DARK_MUTED:PanelUx.LIGHT_MUTED;
  PRIMARY=TEXT;ON_PRIMARY=BG;
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
 }
 private static final String DEMO_PACKAGE="gr.actioncarddemo.app",KEY="project_book_v1";
 private SharedPreferences prefs;
 private ProjectBook book;
 private LinearLayout root,body;
 private TextView header,subtitle,ratioCaption;
 private TextView tapStatus;
 private final android.os.Handler tapHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable tapRefresh=new Runnable(){@Override public void run(){if(tapStatus==null)return;tapStatus.setText("Αυτόματο πάτημα: "+(CompanionTapService.connected?(CompanionTapService.lastStatus.isEmpty()?"ξεκινά…":CompanionTapService.lastStatus):"η υπηρεσία δεν είναι ενεργή στην Προσβασιμότητα"));tapHandler.postDelayed(this,1500);}};
 private RatioGuide ratioBar;
 private ScrollView viewport;
 private String layoutKey="";
 private boolean layoutQueued;
 private boolean blocked,writeFailed,showManagement;
 private String storedRaw="";
 private static final Object STORE_LOCK=new Object();
 private static final int EXPORT_BOOK=710,IMPORT_BOOK=711;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;}
 private TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 private void add(LinearLayout parent,View v,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);parent.addView(v,lp);}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private LinearLayout card(LinearLayout parent){LinearLayout l=column();l.setBackground(shape(PANEL));l.setPadding(dp(10),dp(10),dp(10),dp(10));add(parent,l,8);return l;}
 private Button makeButton(String label,boolean primary,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextColor(primary?ON_PRIMARY:TEXT);b.setTextSize(14);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(dp(48));b.setPadding(dp(10),dp(6),dp(10),dp(6));
  int ripple=primary?0x33ffffff:0x33088888;
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple),shape(primary?PRIMARY:PANEL),null));
  b.setElevation(0);b.setStateListAnimator(null);b.setOnClickListener(v->action.run());return b;
 }
 private void button(LinearLayout parent,String label,boolean primary,Runnable action){add(parent,makeButton(label,primary,action),6);}
 private boolean twoColumns(){
  Configuration c=getResources().getConfiguration();
  return PanelUx.columns(c.screenWidthDp,c.fontScale);
 }
 private void pair(String a,boolean primary,Runnable first,String b,boolean secondPrimary,Runnable second){
  if(!twoColumns()){button(body,a,primary,first);button(body,b,secondPrimary,second);return;}
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
  Button left=makeButton(a,primary,first),right=makeButton(b,secondPrimary,second);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.rightMargin=dp(6);
  row.addView(left,lp);row.addView(right,new LinearLayout.LayoutParams(0,-2,1f));add(body,row,6);
 }
 private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);palette();
  CompanionTapConfig.setTargetPackage(this, "com.openai.chatgpt");
  CompanionTapConfig.setEnabled(this, true);
  prefs=getSharedPreferences("project_control",MODE_PRIVATE);
  synchronized(STORE_LOCK){
   reload();
   if(!blocked&&!book.seeded){
    String before=storedRaw;
    try{if(book.seedDefaults()){String after=book.encode();if(after.length()>6000000)throw new IllegalArgumentException("Όριο αποθήκευσης");
      if(!prefs.edit().putString(KEY,after).commit()){writeFailed=true;throw new IllegalStateException("Αποτυχία εγγραφής");}storedRaw=after;}}
    catch(RuntimeException e){book=ProjectBook.decode(before);blocked=true;}
   }
  }
  ScrollView scroll=new ScrollView(this);viewport=scroll;scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
  root=column();scroll.addView(root);header=text("Project Control Center",20,TEXT,true);add(root,header,0);
  subtitle=text("MusicPanel · Συνέχεια έργων",12,MUTED,false);add(root,subtitle,2);
  tapStatus=text("Αυτόματο πάτημα: …",11,MUTED,false);add(root,tapStatus,2);tapStatus.setOnClickListener(v->{boolean wasOn=getSharedPreferences(CompanionTapService.PREFS,MODE_PRIVATE).getBoolean(CompanionTapService.KEY_ENABLED,false);CompanionTapConfig.setEnabled(this,!wasOn);toast(wasOn?"Αυτόματο πάτημα: σε παύση":"Αυτόματο πάτημα: ενεργό");});
  body=column();add(root,body,4);setContentView(scroll);
  viewport.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{if(r-l!=orr-ol||b-t!=ob-ot)scheduleLayoutCheck();});
  render();scheduleLayoutCheck();if(state==null)receiveShare(getIntent());
 }
 @Override protected void onPause(){if(tapStatus!=null)tapHandler.removeCallbacks(tapRefresh);super.onPause();}
 @Override protected void onResume(){  super.onResume();  if(tapStatus!=null){tapHandler.removeCallbacks(tapRefresh);tapHandler.post(tapRefresh);}  if(body!=null&&!CompanionTapConfig.isAccessibilityServiceEnabled(this)){   new AlertDialog.Builder(this)    .setTitle("Ενεργοποίηση αυτόματου πατήματος")    .setMessage("Android 13+: το APK εγκαταστάθηκε από το GitHub, οπότε το Android μπλοκάρει αυτή την ευαίσθητη άδεια. Πήγαινε Ρυθμίσεις > Εφαρμογές > MusicPanel > ⋮ > Allow restricted settings. Μετά γύρνα εδώ και άνοιξε Προσβασιμότητα > MusicPanel για να ενεργοποιήσεις την υπηρεσία. Απαιτείται Android 11+. Η υπηρεσία παρακολουθεί μόνο το ChatGPT και πατά το σκούρο κουμπί όταν το χειριστήριο δίπλα στο chat είναι λευκό.")    .setPositiveButton("Άνοιγμα ρυθμίσεων",(dialog,which)->startActivity(CompanionTapConfig.accessibilitySettingsIntent()))    .setNegativeButton("Αργότερα",null)    .show();  }  if(body!=null&&!writeFailed){   synchronized(STORE_LOCK){reloadIfChanged();}   render();  } }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(!writeFailed){synchronized(STORE_LOCK){reloadIfChanged();}render();}receiveShare(intent);}
 private void reload(){
  try{String raw=prefs.getString(KEY,"");ProjectBook loaded=ProjectBook.decode(raw);book=loaded;storedRaw=raw;blocked=false;}
  catch(RuntimeException e){blocked=true;book=new ProjectBook();}
 }
 private boolean reloadIfChanged(){
  try{if(!blocked&&storedRaw.equals(prefs.getString(KEY,"")))return false;}catch(RuntimeException ignored){}
  reload();return true;
 }
 private void receiveShare(Intent intent){
  if(intent==null||!Intent.ACTION_SEND.equals(intent.getAction())||!"text/plain".equals(intent.getType()))return;
  String incoming=intent.getStringExtra(Intent.EXTRA_TEXT);
  if(incoming==null||incoming.trim().isEmpty()||incoming.length()>ProjectBook.MAX_TEXT){toast("Μη έγκυρο κείμενο ή υπέρβαση ορίου");return;}
  if(blocked||book.projects.isEmpty()){toast("Δημιούργησε πρώτα ένα έργο και κοινοποίησε ξανά");return;}
  String expected=storedRaw;
  String sharedChat=null;try{sharedChat=ProjectBook.chatUrl(incoming);}catch(IllegalArgumentException ignored){}
  final String chat=sharedChat;
  String[] names=new String[book.projects.size()],ids=new String[names.length];for(int i=0;i<names.length;i++){names[i]=book.projects.get(i).name;ids[i]=book.projects.get(i).id;}
  new AlertDialog.Builder(this).setTitle(chat==null?"Εισαγωγή κειμένου — επίλεξε έργο":"Σύνδεση ιδιωτικής συνομιλίας — επίλεξε έργο").setItems(names,(d,i)->{
   String id=ids[i];
   if(chat!=null){
    new AlertDialog.Builder(this).setTitle("Σύνδεση στο "+names[i]).setMessage("Ο σύνδεσμος θα γίνει ενεργός και ο προηγούμενος θα παραμείνει στο ιστορικό.").setNegativeButton("Άκυρο",null).setPositiveButton("Σύνδεση",(a,b)->saveAt(expected,()->{book.select(id);book.linkChat(book.active(),chat,System.currentTimeMillis());})).show();return;
   }
   LinearLayout l=dialogForm();EditText preview=field(l,"Προεπισκόπηση (μη επαληθευμένο αποτέλεσμα)",incoming,true,ProjectBook.MAX_TEXT);
   AlertDialog confirm=new AlertDialog.Builder(this).setTitle("Αποθήκευση στο "+names[i]).setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton("Καταγραφή",null).create();
   confirm.setOnShowListener(v->confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(id);book.record(book.active(),"NOT VERIFIED",val(preview),System.currentTimeMillis());}))confirm.dismiss();}));confirm.show();
  }).setNegativeButton("Άκυρο",null).show();
 }
 private boolean saveAt(String expected,Runnable change){
  synchronized(STORE_LOCK){
   if(writeFailed){toast("Αποτυχία εγγραφής — επανεκκίνησε την εφαρμογή");return false;}
   boolean changed=reloadIfChanged();
   if(blocked){render();return false;}
   if(changed||!storedRaw.equals(expected)){render();toast("Τα δεδομένα άλλαξαν. Κλείσε και άνοιξε ξανά τη φόρμα.");return false;}
   String before=storedRaw;
   try{
    change.run();String after=book.encode();
    if(after.length()>6000000)throw new IllegalArgumentException("Όριο τοπικής αποθήκευσης");
    if(!prefs.edit().putString(KEY,after).commit()){writeFailed=true;blocked=true;throw new IllegalStateException("Αποτυχία εγγραφής — απαιτείται επανεκκίνηση");}
    storedRaw=after;
   }catch(RuntimeException e){book=ProjectBook.decode(before);render();toast(e.getMessage()==null?"Η αλλαγή δεν αποθηκεύτηκε":e.getMessage());return false;}
   render();return true;
  }
 }
 private SplitLayout windowLayout(){
  boolean split=isInMultiWindowMode();
  if(!split||android.os.Build.VERSION.SDK_INT<30)return SplitLayout.measure(split,0,0,0,0,0,0,0,0);
  try{
   android.graphics.Rect c=getWindowManager().getCurrentWindowMetrics().getBounds();
   android.graphics.Rect m=getWindowManager().getMaximumWindowMetrics().getBounds();
   return SplitLayout.measure(true,c.left,c.top,c.width(),c.height(),m.left,m.top,m.width(),m.height());
  }catch(RuntimeException e){return SplitLayout.measure(true,0,0,0,0,0,0,0,0);}
 }
 private void scheduleLayoutCheck(){
  if(viewport==null||layoutQueued)return;
  layoutQueued=true;
  viewport.post(()->{
   layoutQueued=false;if(isDestroyed()||isFinishing())return;
   SplitLayout current=windowLayout();
   if(!renderKey(current).equals(layoutKey))render();
   else updateRatio(current);
  });
 }
 private String renderKey(SplitLayout layout){return isInMultiWindowMode()+":"+twoColumns()+":"+getResources().getConfiguration().fontScale;}
 private void updateRatio(SplitLayout layout){
  if(ratioCaption!=null)ratioCaption.setText(layoutSummary(layout));
  if(ratioBar!=null&&layout.verticalRatio()){
   ratioBar.setPercent(layout.percent);
  }
 }
 /** Static visual guide only: system divider remains under Android control. */
 private final class RatioGuide extends View {
  private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  private int percent;
  RatioGuide(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
  void setPercent(int value){percent=Math.max(0,Math.min(100,value));setContentDescription("Panel "+percent+"%. Στόχος 33%. Αποδεκτό 28 έως 38%.");invalidate();}
  @Override protected void onMeasure(int ws,int hs){setMeasuredDimension(resolveSize(dp(220),ws),resolveSize(dp(22),hs));}
  @Override protected void onDraw(android.graphics.Canvas c){
   super.onDraw(c);float left=dp(7),right=getWidth()-dp(7),width=right-left,mid=getHeight()/2f;if(width<=0)return;
   paint.setColor(0xff374151);c.drawRoundRect(left,mid-dp(4),right,mid+dp(4),dp(4),dp(4),paint);
   paint.setColor(0xff166534);c.drawRect(left+width*SplitLayout.MIN/100f,mid-dp(4),left+width*SplitLayout.MAX/100f,mid+dp(4),paint);
   paint.setColor(0xff86efac);c.drawRect(left+width*SplitLayout.TARGET/100f-dp(1),mid-dp(7),left+width*SplitLayout.TARGET/100f+dp(1),mid+dp(7),paint);
   paint.setColor(Color.WHITE);c.drawCircle(left+width*percent/100f,mid,dp(5),paint);
  }
 }
 private String layoutDiagnostic(){
  boolean split=isInMultiWindowMode();int sdk=android.os.Build.VERSION.SDK_INT;
  if(sdk>=30){try{
    android.graphics.Rect c=getWindowManager().getCurrentWindowMetrics().getBounds(),m=getWindowManager().getMaximumWindowMetrics().getBounds();
    return SplitLayout.diagnostic(split,sdk,c.left,c.top,c.width(),c.height(),m.left,m.top,m.width(),m.height());
  }catch(RuntimeException ignored){}}
  return SplitLayout.diagnostic(split,sdk,0,0,0,0,0,0,0,0);
 }
 private String layoutSummary(SplitLayout l){
  if(l.state==SplitLayout.State.FULL)return "";
  if(l.verticalRatio())return "Panel "+l.percent+"%"+(l.state==SplitLayout.State.READY?"":" · στόχος 33%");
  return "Διαιρεμένη οθόνη";
 }
 private void quickProjects(ProjectBook.Project active){
  java.util.List<ProjectBook.Project> quick=PanelUx.quick(book.projects,book.selected);
  if(quick.isEmpty()){button(body,"+ Νέο έργο",true,this::newProject);return;}
  ProjectBook.Project a=quick.get(0);
  if(quick.size()==1)button(body,PanelUx.label(book,a),a.id.equals(book.selected),()->continueProject(a));
  else{
   ProjectBook.Project b=quick.get(1);
   pair(PanelUx.label(book,a),a.id.equals(book.selected),()->continueProject(a),PanelUx.label(book,b),b.id.equals(book.selected),()->continueProject(b));
  }
  if(book.projects.size()>2)button(body,"Όλα τα έργα ("+book.projects.size()+")",false,this::chooseAndOpen);
  pair("Νέα συνομιλία",false,()->{if(active!=null)handoffDialog(active);},"Ρυθμίσεις",false,()->{showManagement=true;render();});
 }
 private void render(){
  SplitLayout layout=windowLayout();layoutKey=renderKey(layout);ratioCaption=null;ratioBar=null;
  boolean compact=isInMultiWindowMode();
  root.setPadding(dp(compact?10:16),dp(8),dp(compact?10:16),dp(8));header.setTextSize(compact?16:22);
  header.setText(showManagement?"Ρυθμίσεις":"Έργα");subtitle.setVisibility(View.GONE);
  body.removeAllViews();
  if(blocked){add(body,text("Η αποθήκευση δεν είναι διαθέσιμη. Επανεκκίνησε την εφαρμογή.",15,TEXT,true),8);return;}
  ProjectBook.Project p=book.active();
  if(!showManagement){
   quickProjects(p);
   if(compact){ratioCaption=text(layoutSummary(layout),11,MUTED,false);add(body,ratioCaption,4);}
   return;
  }
  button(body,"Επιστροφή στα έργα",true,()->{showManagement=false;render();});
  if(p!=null){
   add(body,text("Ενεργό έργο · "+PanelUx.name(p),14,TEXT,true),10);
   button(body,"Επιλογή άλλου έργου",false,this::chooseProject);
   button(body,"Σύνδεσμοι συνομιλιών",false,()->chats(p));
   button(body,"Αντιγραφή εντολής συνέχειας",false,()->copy(continuation(p)));
   if(!book.currentChat(p).isEmpty())button(body,"Αντιγραφή εντολής και άνοιγμα",false,()->{if(copyText(continuation(p)))openChat(book.currentChat(p));});
   button(body,"Μεταφορά σε νέα συνομιλία",false,()->handoffDialog(p));
   button(body,"Στόχος · εκκρεμότητες · επόμενο βήμα",false,()->edit(p));
   button(body,"Ουρά εργασιών",false,()->tasks(p));
   button(body,"Καταγραφή αποτελέσματος / QA",false,()->record(p));
   button(body,"Ιστορικό κύκλων",false,()->history(p));
   button(body,"Αντιγραφή πλήρους σύνοψης",false,()->copy(book.brief(p)));
   button(body,"Κοινοποίηση σύνοψης",false,()->share(book.brief(p)));
   button(body,"Εξαγωγή ιστορικού",false,()->share(fullHistory(p)));
  }
  add(body,text("Εφαρμογή",14,TEXT,true),12);
  button(body,"+ Νέο έργο",false,this::newProject);
  button(body,"Διάταξη οθόνης",false,this::layoutHelp);
  button(body,"Αντίγραφο ασφαλείας έργων",false,this::exportBook);
  button(body,"Επαναφορά αντιγράφου έργων",false,this::importBook);
 }
 private void chooseAndOpen(){projectPicker(true);}
 private void projectPicker(boolean open){
  final String expected=storedRaw;
  final java.util.ArrayList<ProjectBook.Project> snapshot=new java.util.ArrayList<>(book.projects);
  final java.util.ArrayList<ProjectBook.Project> visible=new java.util.ArrayList<>();
  LinearLayout l=dialogForm();
  EditText search=field(l,"Αναζήτηση έργου","",false,120);
  TextView count=text("",12,MUTED,false);add(l,count,4);
  ListView list=new ListView(this);list.setDividerHeight(dp(1));
  java.util.ArrayList<String> labels=new java.util.ArrayList<>();
  ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,labels){
   @Override public View getView(int pos,View view,android.view.ViewGroup parent){
    TextView t=(TextView)super.getView(pos,view,parent);t.setTextColor(TEXT);t.setTextSize(15);t.setMinHeight(dp(48));return t;
   }
  };
  list.setAdapter(adapter);
  int height=Math.max(96,Math.min(260,getResources().getConfiguration().screenHeightDp/2));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(height));l.addView(list,lp);
  Runnable refresh=()->{
   visible.clear();visible.addAll(PanelUx.search(snapshot,val(search)));labels.clear();
   for(ProjectBook.Project project:visible)labels.add(PanelUx.label(book,project));
   adapter.notifyDataSetChanged();count.setText(visible.isEmpty()?"Δεν βρέθηκε έργο":visible.size()+" από "+snapshot.size()+" έργα");
  };
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence v,int a,int c,int f){}
   public void onTextChanged(CharSequence v,int a,int before,int count){refresh.run();}
   public void afterTextChanged(android.text.Editable e){}
  });
  AlertDialog d=new AlertDialog.Builder(this).setTitle(open?"Όλα τα έργα":"Επιλογή έργου").setView(wrap(l)).setNegativeButton("Κλείσιμο",null).setNeutralButton("+ Νέο έργο",(x,i)->newProject()).create();
  list.setOnItemClickListener((parent,view,pos,id)->{
   if(pos<0||pos>=visible.size())return;
   ProjectBook.Project chosen=visible.get(pos);d.dismiss();
   if(!expected.equals(storedRaw)){render();toast("Τα έργα άλλαξαν. Επίλεξε ξανά.");return;}
   if(open)continueProject(chosen);else saveAt(expected,()->book.select(chosen.id));
  });
  refresh.run();d.show();if(d.getWindow()!=null)d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
 }
 private String continuation(ProjectBook.Project p){
  return "Συνέχισε το έργο "+p.name+" από το τελευταίο πραγματικό checkpoint της παρούσας συνομιλίας. Διαχειρίσου εσύ τον σχεδιασμό, την υλοποίηση και το QA με τα διαθέσιμα εργαλεία. Στο τέλος δώσε μία συγκεκριμένη επόμενη ενέργεια ή ένα κουμπί συνέχειας για να το ενεργοποιήσω εγώ. Μην θεωρήσεις εκκρεμή ή ανεπιβεβαίωτη εργασία ολοκληρωμένη.";
 }
 private void continueProject(ProjectBook.Project p){
  String expected=storedRaw,id=p.id;
  // A repeated tap on the active project must not rewrite the entire local book.
  synchronized(STORE_LOCK){
   if(writeFailed){toast("Επανεκκίνησε πρώτα την εφαρμογή");return;}
   if(reloadIfChanged()){render();toast("Τα έργα άλλαξαν. Επίλεξε ξανά.");return;}
  }
  if(!id.equals(book.selected)&&!saveAt(expected,()->book.select(id)))return;
  ProjectBook.Project selected=book.active();if(selected==null)return;
  String url=book.currentChat(selected);
  if(url.isEmpty())linkDialog(selected,"",true);else openChat(url);
 }
 private LinearLayout dialogForm(){LinearLayout l=column();l.setPadding(dp(18),dp(8),dp(18),dp(8));return l;}
 private ScrollView wrap(LinearLayout l){ScrollView s=new ScrollView(this);s.addView(l);return s;}
 private EditText field(LinearLayout l,String label,String value,boolean multi,int max){
  add(l,text(label,13,TEXT,true),8);
  EditText e=new EditText(this);e.setText(value);e.setTextSize(15);e.setSingleLine(!multi);
  if(multi){e.setMinLines(2);e.setMaxLines(6);e.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);}
  e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});add(l,e,3);return e;
 }
 private Spinner choice(LinearLayout l,String label,String[] options,String value){
  add(l,text(label,13,TEXT,true),8);
  Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);int index=java.util.Arrays.asList(options).indexOf(value);s.setSelection(Math.max(0,index));add(l,s,2);return s;
 }
 private String val(EditText e){return e.getText().toString();}
 private void newProject(){
  String expected=storedRaw;
  LinearLayout l=dialogForm();EditText name=field(l,"Όνομα έργου","",false,120);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Νέο έργο").setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton("Δημιουργία",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->book.add(val(name)))){d.dismiss();linkDialog(book.active(),"",true);}}));d.show();
 }
 private void chooseProject(){projectPicker(false);}
 private void edit(ProjectBook.Project p){
  String expected=storedRaw;
  LinearLayout l=dialogForm();
  EditText name=field(l,"Όνομα",p.name,false,120),goal=field(l,"Στόχος / απαιτήσεις",p.goal,true,ProjectBook.MAX_TEXT),repo=field(l,"GitHub (owner/repo)",p.repo,false,200),tasks=field(l,"Εργασίες / εκκρεμότητες",p.tasks,true,ProjectBook.MAX_TEXT),next=field(l,"Επόμενο prompt ή ενέργεια",p.next,true,ProjectBook.MAX_TEXT);
  Spinner phase=choice(l,"Φάση",ProjectBook.PHASES,p.phase);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Επεξεργασία έργου").setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(p.id);book.edit(book.active(),val(name),val(goal),val(repo),val(tasks),val(next),(String)phase.getSelectedItem());}))d.dismiss();}));d.show();
 }
 private void chats(ProjectBook.Project p){
  String expected=storedRaw;
  LinearLayout l=dialogForm();
  add(l,text("Η αλλαγή ενεργής συνομιλίας διατηρεί την προηγούμενη στο ιστορικό. Μπορείς να επανασυνδέσεις παλιό σύνδεσμο.",14,TEXT,false),0);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Συνομιλίες · "+p.name).setView(wrap(l)).setNegativeButton("Κλείσιμο",null).create();
  button(l,"Σύνδεση υπάρχουσας / νέας συνομιλίας",true,()->{d.dismiss();linkDialog(p,"");});
  button(l,"Προετοιμασία μεταφοράς σε νέα συνομιλία",false,()->{d.dismiss();handoffDialog(p);});
  for(int i=p.chats.size()-1;i>=0;i--){
   ProjectBook.ChatLink c=p.chats.get(i);
   String label=(i==p.chats.size()-1?"Ενεργή":"Αρχειοθετημένη")+" · "+DateFormat.getDateTimeInstance().format(new Date(c.time));
   button(l,label,false,()->openChat(c.url));
  }
  d.show();
 }
 private void linkDialog(ProjectBook.Project p,String incoming){linkDialog(p,incoming,false);}
 private void linkDialog(ProjectBook.Project p,String incoming,boolean openAfter){
  String expected=storedRaw;
  LinearLayout l=dialogForm();
  EditText url=field(l,"Ιδιωτική διεύθυνση chatgpt.com/c/…",incoming,false,500);
  button(l,"Επικόλληση συνδέσμου",true,()->pasteChatLink(url));
  add(l,text("Αντέγραψε τη διεύθυνση από τον browser. Επικόλλησε εδώ μία φορά. Δεν χρειάζεται δημόσιος σύνδεσμος Share.",13,MUTED,false),8);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Σύνδεση · "+p.name).setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton(openAfter?"Σύνδεση και άνοιγμα":"Αποθήκευση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(p.id);book.linkChat(book.active(),val(url),System.currentTimeMillis());})){d.dismiss();if(openAfter)openChat(book.currentChat(book.active()));}}));d.show();
 }
 private void pasteChatLink(EditText target){
  try{
   ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
   ClipData clip=cm==null?null:cm.getPrimaryClip();
   CharSequence value=clip==null||clip.getItemCount()!=1?null:clip.getItemAt(0).getText();
   if(value==null||value.length()>500){toast("Αντέγραψε πρώτα την ιδιωτική διεύθυνση");return;}
   target.setText(ProjectBook.chatUrl(value.toString()));target.setSelection(target.length());
  }catch(RuntimeException e){toast("Το πρόχειρο δεν περιέχει έγκυρη ιδιωτική διεύθυνση");}
 }
 private void openChat(String input){
  try{String url=ProjectBook.chatUrl(input);openAdjacent(url);}catch(RuntimeException e){toast("Δεν ήταν δυνατό το άνοιγμα της συνομιλίας");}
 }
 private void openAdjacent(String url){
  Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
  intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
  startActivity(intent);
 }
 private void handoffDialog(ProjectBook.Project p){
  LinearLayout l=dialogForm();
  add(l,text("Αν η συνομιλία έφτασε στο όριό της, αντέγραψε τη σύνοψη, άνοιξε εσύ νέα συνομιλία, επικόλλησε και στείλε την. Σύνδεσε μετά τη νέα ιδιωτική διεύθυνση. Η παλιά διατηρείται μέχρι τότε.",14,TEXT,false),0);
  String handoff=book.handoff(p);
  add(l,text("Η σύνοψη περιλαμβάνει τους στόχους, τις εργασίες και το τελευταίο καταγεγραμμένο QA. Δεν αποτελεί πλήρες ιστορικό ChatGPT.",13,MUTED,false),8);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Μεταφορά έργου").setView(wrap(l)).setNegativeButton("Κλείσιμο",null).create();
  button(l,"Αντιγραφή σύνοψης και άνοιγμα ChatGPT",true,()->{
   if(!copyText(handoff))return;
   try{openAdjacent("https://chatgpt.com/");}catch(RuntimeException e){toast("Δεν υπάρχει διαθέσιμη εφαρμογή");}
  });
  button(l,"Σύνδεση νέας συνομιλίας",false,()->{d.dismiss();linkDialog(p,"");});
  d.show();
 }
 private void tasks(ProjectBook.Project p){
  String expected=storedRaw;
  java.util.ArrayList<ProjectBook.Task> rows=book.ordered(p);
  String[] names=new String[rows.size()+1];names[0]="+ Νέα εργασία";
  for(int i=0;i<rows.size();i++){ProjectBook.Task t=rows.get(i);names[i+1]=t.priority+" · "+t.state+"\n"+t.title;}
  new AlertDialog.Builder(this).setTitle("Εργασίες · "+p.name).setItems(names,(d,i)->taskEditor(p,i==0?null:rows.get(i-1),expected)).setNegativeButton("Κλείσιμο",null).show();
 }
 private void taskEditor(ProjectBook.Project p,ProjectBook.Task t,String expected){
  LinearLayout l=dialogForm();EditText name=field(l,"Εργασία",t==null?"":t.title,false,160);
  Spinner priority=choice(l,"Προτεραιότητα",ProjectBook.PRIORITIES,t==null?"P2":t.priority);
  Spinner state=choice(l,"Κατάσταση",ProjectBook.TASK_STATES,t==null?ProjectBook.TASK_STATES[0]:t.state);
  EditText note=field(l,"Σημείωση / τεκμηρίωση",t==null?"":t.note,true,1000);
  String id=t==null?null:t.id;
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Εργασία · "+p.name).setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(p.id);book.putTask(book.active(),id,val(name),(String)priority.getSelectedItem(),(String)state.getSelectedItem(),val(note));}))d.dismiss();}));d.show();
 }
 private void draft(ProjectBook.Project p){
  String expected=storedRaw;
  LinearLayout l=dialogForm();EditText preview=field(l,"Επεξεργάσιμο προσχέδιο · δεν αποστέλλεται αυτόματα",book.draft(p),true,ProjectBook.MAX_TEXT);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Προετοιμασία prompt").setView(wrap(l)).setNegativeButton("Άκυρο",null).setNeutralButton("Αντιγραφή",null).setPositiveButton("Αποθήκευση",null).create();
  d.setOnShowListener(v->{
   d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x->copy(val(preview)));
   d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(p.id);book.active().next=ProjectBook.clean(val(preview),ProjectBook.MAX_TEXT);}))d.dismiss();});
  });d.show();
 }
 private void record(ProjectBook.Project p){
  String expected=storedRaw;
  LinearLayout l=dialogForm();Spinner result=choice(l,"Αποτέλεσμα (δική σου καταγραφή)",ProjectBook.RESULTS,"NOT VERIFIED");
  EditText note=field(l,"Τεκμηρίωση / επικόλληση αποτελέσματος","",true,ProjectBook.MAX_TEXT);
  EditText next=field(l,"Επόμενη ενέργεια",p.next,true,ProjectBook.MAX_TEXT);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Νέος κύκλος ΤΒ / QA").setView(wrap(l)).setNegativeButton("Άκυρο",null).setPositiveButton("Καταγραφή",null).create();
  d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{if(saveAt(expected,()->{book.select(p.id);ProjectBook.Project a=book.active();book.record(a,(String)result.getSelectedItem(),val(note),System.currentTimeMillis());a.next=ProjectBook.clean(val(next),ProjectBook.MAX_TEXT);}))d.dismiss();}));d.show();
 }
 private String fullHistory(ProjectBook.Project p){
  StringBuilder out=new StringBuilder("Έργο: "+p.name+"\n");
  for(int i=p.history.size()-1;i>=0;i--){ProjectBook.Entry e=p.history.get(i);out.append("#").append(i+1).append(" · ").append(DateFormat.getDateTimeInstance().format(new Date(e.time))).append("\n").append(e.phase).append(" · ").append(e.result).append("\n").append(e.note).append("\n\n");}
  return out.toString();
 }
 private void history(ProjectBook.Project p){
  StringBuilder out=new StringBuilder();for(int i=p.history.size()-1;i>=Math.max(0,p.history.size()-20);i--){ProjectBook.Entry e=p.history.get(i);out.append("#").append(i+1).append(" · ").append(DateFormat.getDateTimeInstance().format(new Date(e.time))).append("\n").append(e.phase).append(" · ").append(e.result).append("\n").append(e.note).append("\n\n");}
  String value=out.length()==0?"Δεν υπάρχουν καταγραφές":out.toString();
  new AlertDialog.Builder(this).setTitle("Ιστορικό · "+p.name).setMessage(value).setNegativeButton("Κλείσιμο",null).setPositiveButton("Αντιγραφή",(d,i)->copy(value)).show();
 }
 private void copy(String value){copyText(value);}
 private boolean copyText(String value){
  if(value.trim().isEmpty()||value.length()>180000){toast("Κενό ή πολύ μεγάλο κείμενο");return false;}
  try{ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);if(cm==null)throw new IllegalStateException();cm.setPrimaryClip(ClipData.newPlainText("MusicPanel",value));toast("Αντιγράφηκε — επικόλληση από εσένα");return true;}
  catch(RuntimeException e){toast("Η αντιγραφή απέτυχε");return false;}
 }
 private void share(String value){if(value.length()>180000){toast("Μεγάλο ιστορικό — χρησιμοποίησε αντιγραφή ανά τμήμα");return;}Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value);try{startActivity(Intent.createChooser(i,"Κοινοποίηση από MusicPanel"));}catch(RuntimeException e){toast("Η κοινοποίηση απέτυχε");}}
 private void repository(ProjectBook.Project p){if(!p.repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")){toast("Χρησιμοποίησε owner/repo");return;}try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+p.repo+"/actions")));}catch(RuntimeException e){toast("Δεν υπάρχει διαθέσιμη εφαρμογή");}}
 private void exportBook(){
  new AlertDialog.Builder(this).setTitle("Αντίγραφο ασφαλείας").setMessage("Εξάγει τα έργα, τις εργασίες, τους ιδιωτικούς συνδέσμους συνομιλιών και το ιστορικό σε αναγνώσιμο αρχείο κειμένου χωρίς κρυπτογράφηση. Διάλεξε ασφαλή θέση. Μπορείς να επαναφέρεις το αρχείο στην έκδοση 2.6 ή νεότερη.").setNegativeButton("Άκυρο",null).setPositiveButton("Επιλογή αρχείου",(d,i)->{
   Intent target=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"MusicPanel-projects.properties");
   try{startActivityForResult(target,EXPORT_BOOK);}catch(RuntimeException e){toast("Δεν είναι διαθέσιμη η επιλογή αρχείου");}
  }).show();
 }
 private void importBook(){
  Intent source=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
  try{startActivityForResult(source,IMPORT_BOOK);}catch(RuntimeException e){toast("Δεν είναι διαθέσιμη η επιλογή αρχείου");}
 }
 private void readBackup(Uri uri){
  final String expected;
  synchronized(STORE_LOCK){if(writeFailed){toast("Επανεκκίνησε πρώτα την εφαρμογή");return;}reloadIfChanged();if(blocked){render();toast("Η αποθήκευση δεν διαβάζεται");return;}expected=storedRaw;}
  new Thread(()->{
   ProjectBook imported;
   try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
    if(in==null)throw new java.io.IOException("No stream");
    java.io.Reader reader=new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8.newDecoder());
    StringBuilder raw=new StringBuilder();char[] chunk=new char[8192];int n;
    while((n=reader.read(chunk))!=-1){if(raw.length()+n>6000000)throw new java.io.IOException("Size");raw.append(chunk,0,n);}
    if(raw.toString().trim().isEmpty())throw new java.io.IOException("Empty");
    imported=ProjectBook.decode(raw.toString());
    if(imported.projects.isEmpty())throw new IllegalArgumentException("Empty project book");
   }catch(java.io.IOException|RuntimeException e){runOnUiThread(()->{if(!isDestroyed())toast("Μη έγκυρο ή υπερβολικά μεγάλο αντίγραφο");});return;}
   final ProjectBook restored=imported;
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing())return;
    new AlertDialog.Builder(this).setTitle("Επαναφορά "+restored.projects.size()+" έργων")
      .setMessage("Θα αντικατασταθούν τα τοπικά έργα αυτής της εγκατάστασης. Η παλιά εφαρμογή και το αρχείο δεν επηρεάζονται. Συνέχισε μόνο με το δικό σου αντίγραφο.")
      .setNegativeButton("Άκυρο",null).setPositiveButton("Επαναφορά",(d,i)->{
       if(saveAt(expected,()->book=restored))toast("Τα έργα επανήλθαν");
      }).show();
   });
  },"musicpanel-import").start();
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
  if(requestCode==IMPORT_BOOK){readBackup(data.getData());return;}
  if(requestCode!=EXPORT_BOOK)return;
  final Uri dest=data.getData();
  final String snapshot;
  synchronized(STORE_LOCK){
   if(writeFailed){toast("Επανεκκίνησε πρώτα την εφαρμογή");return;}
   reloadIfChanged();if(blocked){render();toast("Μη διαθέσιμη αποθήκευση");return;}
   snapshot=book.encode();
  }
  new Thread(()->{
   boolean ok=false;
   try(java.io.OutputStream out=getContentResolver().openOutputStream(dest,"wt")){
    if(out==null)throw new java.io.IOException("No stream");
    out.write(snapshot.getBytes(java.nio.charset.StandardCharsets.UTF_8));out.flush();ok=true;
   }catch(java.io.IOException|RuntimeException ignored){ok=false;}
   final boolean success=ok;runOnUiThread(()->{if(!isDestroyed())toast(success?"Το αντίγραφο αποθηκεύτηκε":"Αποτυχία εξαγωγής — έλεγξε το αρχείο");});
  },"musicpanel-export").start();
 }
 private void layoutHelp(){
  SplitLayout current=windowLayout();
  String guidance;
  switch(current.state){
   case SMALL:case LARGE:guidance=current.message()+" Στόχος περίπου 33%. Τα έργα παραμένουν διαθέσιμα ανεξάρτητα από το ποσοστό.";break;
   case READY:guidance="Το παράθυρο του MusicPanel είναι εντός στόχου. Επιβεβαίωσε οπτικά ότι το ChatGPT είναι επάνω.";break;
   default:guidance="Στις πρόσφατες εφαρμογές, ξεκίνησε τη διαιρεμένη οθόνη από το ChatGPT και επίλεξε MusicPanel ως δεύτερη εφαρμογή.";break;
  }
  new AlertDialog.Builder(this).setTitle("Διάταξη 2/3 – 1/3").setMessage(guidance+"\n\nΟ διαχωριστής ελέγχεται από το Android. Αν δεν υπάρχει στάση κοντά στο 33%, στείλε μου τη διάγνωση διάταξης. Δεν περιλαμβάνει συνδέσμους ή κείμενο συνομιλιών.")
    .setNeutralButton("Αντιγραφή διάγνωσης",(d,i)->copy(layoutDiagnostic()))
    .setPositiveButton("Εντάξει",null).show();
 }
 private void openDemo(){Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(DEMO_PACKAGE,DEMO_PACKAGE+".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);try{startActivity(i);}catch(RuntimeException e){toast("Δεν βρέθηκε το Action Cards");}}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);scheduleLayoutCheck();}
 @Override public void onMultiWindowModeChanged(boolean active,Configuration c){super.onMultiWindowModeChanged(active,c);if(body!=null){showManagement=false;render();scheduleLayoutCheck();}}
}
