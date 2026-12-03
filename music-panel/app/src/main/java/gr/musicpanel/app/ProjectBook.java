package gr.musicpanel.app;
import java.util.*;
import java.io.*;

/** Local project records. No inference of external execution or automatic actions. */
final class ProjectBook {
 static final int MAX_PROJECTS=40, MAX_HISTORY=100, MAX_TEXT=12000;
 static final String[] PHASES={"Σχεδιασμός","Υλοποίηση","QA","Εκκρεμότητα","Ολοκληρώθηκε"};
 static final int MAX_TASKS=60;
 static final String[] PRIORITIES={"P1","P2","P3"}, TASK_STATES={"Εκκρεμεί","Σε εξέλιξη","Μπλοκαρισμένη","Ολοκληρώθηκε"};
 static final class Task {
  final String id; String title,priority,state,note;
  Task(String id,String t,String p,String s,String n){this.id=id;title=t;priority=p;state=s;note=n;}
 }
 static final String[] RESULTS={"NOT VERIFIED","PASS","FAIL","BLOCKED"};
 static final class Entry {
  final long time; final String phase,result,note;
  Entry(long t,String p,String r,String n){time=t;phase=p;result=r;note=n;}
 }
 static final class Project {
  final String id; String name,goal="",repo="",next="",tasks="",phase=PHASES[0];
  final ArrayList<Entry> history=new ArrayList<>();
  final ArrayList<Task> queue=new ArrayList<>();
  Project(String id,String name){this.id=id;this.name=name;}
 }
 final ArrayList<Project> projects=new ArrayList<>();
 String selected="";
 static String clean(String s,int max){s=s==null?"":s.trim();if(s.length()>max)throw new IllegalArgumentException("Υπέρβαση ορίου κειμένου");return s;}
 static boolean member(String[] a,String x){return Arrays.asList(a).contains(x);}
 Project active(){for(Project p:projects)if(p.id.equals(selected))return p;return null;}
 Project add(String name){name=clean(name,120);if(name.isEmpty()||projects.size()>=MAX_PROJECTS)throw new IllegalArgumentException("Μη έγκυρο όνομα ή όριο έργων");Project p=new Project(UUID.randomUUID().toString(),name);projects.add(p);selected=p.id;return p;}
 void select(String id){for(Project p:projects)if(p.id.equals(id)){selected=id;return;}throw new IllegalArgumentException("Άγνωστο έργο");}
 Task task(Project p,String id){for(Task t:p.queue)if(t.id.equals(id))return t;throw new IllegalArgumentException("Άγνωστη εργασία");}
 private void invalidateTaskChange(Project p){
  if(!p.history.isEmpty()&&"PASS".equals(p.history.get(p.history.size()-1).result))record(p,"NOT VERIFIED","Αλλαγή ουράς εργασιών — απαιτείται νέος έλεγχος",System.currentTimeMillis());
  if(PHASES[4].equals(p.phase))p.phase=PHASES[2];
 }
 Task putTask(Project p,String id,String title,String priority,String state,String note){
  title=clean(title,160);note=clean(note,1000);
  if(title.isEmpty()||!member(PRIORITIES,priority)||!member(TASK_STATES,state))throw new IllegalArgumentException("Μη έγκυρη εργασία");
  if((TASK_STATES[2].equals(state)||TASK_STATES[3].equals(state))&&note.isEmpty())throw new IllegalArgumentException("Χρειάζεται αιτιολογία ή τεκμηρίωση");
  Task t=id==null?null:task(p,id);
  if(t==null&&p.queue.size()>=MAX_TASKS)throw new IllegalArgumentException("Όριο εργασιών");
  if(t!=null&&t.title.equals(title)&&t.priority.equals(priority)&&t.state.equals(state)&&t.note.equals(note))return t;
  invalidateTaskChange(p);
  if(t==null){t=new Task(UUID.randomUUID().toString(),title,priority,state,note);p.queue.add(t);}
  else{t.title=title;t.priority=priority;t.state=state;t.note=note;}
  return t;
 }
 boolean allTasksDone(Project p){for(Task t:p.queue)if(!TASK_STATES[3].equals(t.state))return false;return true;}
 int doneCount(Project p){int n=0;for(Task t:p.queue)if(TASK_STATES[3].equals(t.state))n++;return n;}
 ArrayList<Task> ordered(Project p){
  ArrayList<Task> out=new ArrayList<>(p.queue);
  out.sort(Comparator.comparingInt((Task t)->TASK_STATES[3].equals(t.state)?3:TASK_STATES[2].equals(t.state)?2:0).thenComparing(t->t.priority).thenComparingInt(t->TASK_STATES[1].equals(t.state)?0:1));
  return out;
 }
 Task recommended(Project p){for(Task t:ordered(p))if(TASK_STATES[0].equals(t.state)||TASK_STATES[1].equals(t.state))return t;return null;}
 String taskSummary(Project p){StringBuilder s=new StringBuilder();for(Task t:ordered(p))s.append(t.priority).append(" · ").append(t.state).append(" · ").append(t.title).append(t.note.isEmpty()?"":" — "+t.note).append("\n");return s.toString();}
 void edit(Project p,String name,String goal,String repo,String tasks,String next,String phase){
  String n=clean(name,120),g=clean(goal,MAX_TEXT),r=clean(repo,200),t=clean(tasks,MAX_TEXT),x=clean(next,MAX_TEXT);
  if(n.isEmpty()||!member(PHASES,phase))throw new IllegalArgumentException("Μη έγκυρα στοιχεία");
  boolean changed=!p.goal.equals(g)||!p.repo.equals(r)||!p.tasks.equals(t);
  if(PHASES[4].equals(phase)&&(!allTasksDone(p)||changed||p.history.isEmpty()||!"PASS".equals(p.history.get(p.history.size()-1).result)))throw new IllegalArgumentException("Αποθήκευσε πρώτα τις νέες απαιτήσεις και κατέγραψε νέο PASS");
  if(changed&&!p.history.isEmpty())record(p,"NOT VERIFIED","Αλλαγή στόχου, αποθετηρίου ή εργασιών — απαιτείται νέος έλεγχος",System.currentTimeMillis());
  p.name=n;p.goal=g;p.repo=r;p.tasks=t;p.next=x;p.phase=phase;
 }
 void record(Project p,String result,String note,long now){
  note=clean(note,MAX_TEXT);if(!member(RESULTS,result)||note.isEmpty())throw new IllegalArgumentException("Απαιτείται αποτέλεσμα και τεκμηρίωση");
  if(p.history.size()>=MAX_HISTORY)throw new IllegalArgumentException("Όριο ιστορικού — εξήγαγε πρώτα τα στοιχεία");
  p.history.add(new Entry(now,p.phase,result,note));
  if(!"PASS".equals(result)&&PHASES[4].equals(p.phase))p.phase=PHASES[2];
 }
 String encode(){
  Properties a=new Properties();a.setProperty("version","1");a.setProperty("selected",selected);a.setProperty("count",""+projects.size());
  for(int i=0;i<projects.size();i++){Project p=projects.get(i);String k="p."+i+".";
   String[] names={"id","name","goal","repo","tasks","next","phase"};String[] vals={p.id,p.name,p.goal,p.repo,p.tasks,p.next,p.phase};
   for(int j=0;j<names.length;j++)a.setProperty(k+names[j],vals[j]);
   a.setProperty(k+"queue",""+p.queue.size());
   for(int j=0;j<p.queue.size();j++){Task t=p.queue.get(j);String q=k+"q."+j+".";a.setProperty(q+"id",t.id);a.setProperty(q+"title",t.title);a.setProperty(q+"priority",t.priority);a.setProperty(q+"state",t.state);a.setProperty(q+"note",t.note);}
   a.setProperty(k+"history",""+p.history.size());
   for(int j=0;j<p.history.size();j++){Entry e=p.history.get(j);String h=k+"h."+j+".";a.setProperty(h+"time",""+e.time);a.setProperty(h+"phase",e.phase);a.setProperty(h+"result",e.result);a.setProperty(h+"note",e.note);}
  }
  try{StringWriter w=new StringWriter();a.store(w,"MusicPanel local v1");return w.toString();}catch(IOException e){throw new IllegalStateException(e);}
 }
 static String req(Properties a,String k,int max){String v=a.getProperty(k);if(v==null||v.length()>max)throw new IllegalArgumentException("Invalid "+k);return v;}
 static int count(Properties a,String k,int max){int n=Integer.parseInt(req(a,k,10));if(n<0||n>max)throw new IllegalArgumentException("Invalid count");return n;}
 static ProjectBook decode(String raw){
  ProjectBook b=new ProjectBook();if(raw==null||raw.isEmpty())return b;
  if(raw.length()>6000000)throw new IllegalArgumentException("Storage limit");
  Properties a=new Properties();try{a.load(new StringReader(raw));}catch(IOException e){throw new IllegalArgumentException(e);}
  if(!"1".equals(req(a,"version",4)))throw new IllegalArgumentException("Unsupported schema");
  HashSet<String> ids=new HashSet<>();
  int n=count(a,"count",MAX_PROJECTS);
  for(int i=0;i<n;i++){String k="p."+i+".";String id=req(a,k+"id",36),name=req(a,k+"name",120);UUID.fromString(id);if(!ids.add(id)||name.trim().isEmpty())throw new IllegalArgumentException("Invalid project");
   Project p=new Project(id,name);p.goal=req(a,k+"goal",MAX_TEXT);p.repo=req(a,k+"repo",200);p.tasks=req(a,k+"tasks",MAX_TEXT);p.next=req(a,k+"next",MAX_TEXT);p.phase=req(a,k+"phase",80);if(!member(PHASES,p.phase))throw new IllegalArgumentException("Invalid phase");
   int h=count(a,k+"history",MAX_HISTORY);
   for(int j=0;j<h;j++){String q=k+"h."+j+".";String ph=req(a,q+"phase",80),res=req(a,q+"result",80),note=req(a,q+"note",MAX_TEXT);if(!member(PHASES,ph)||!member(RESULTS,res)||note.trim().isEmpty())throw new IllegalArgumentException("Invalid entry");p.history.add(new Entry(Long.parseLong(req(a,q+"time",24)),ph,res,note));}
   int qn=a.containsKey(k+"queue")?count(a,k+"queue",MAX_TASKS):0;HashSet<String> taskIds=new HashSet<>();
   for(int j=0;j<qn;j++){String q=k+"q."+j+".";String tid=req(a,q+"id",36),title=req(a,q+"title",160),priority=req(a,q+"priority",8),state=req(a,q+"state",80),note=req(a,q+"note",1000);UUID.fromString(tid);
    if(!taskIds.add(tid)||title.trim().isEmpty()||!member(PRIORITIES,priority)||!member(TASK_STATES,state)||((TASK_STATES[2].equals(state)||TASK_STATES[3].equals(state))&&note.trim().isEmpty()))throw new IllegalArgumentException("Invalid task");
    p.queue.add(new Task(tid,title,priority,state,note));}
   b.projects.add(p);
  }
  b.selected=req(a,"selected",36);if((n>0&&b.active()==null)||(n==0&&!b.selected.isEmpty()))throw new IllegalArgumentException("Invalid selection");return b;
 }
 String draft(Project p){
  Task t=recommended(p);
  String action=t==null?(p.queue.isEmpty()?p.next:allTasksDone(p)?"Αξιολόγησε τα καταγεγραμμένα αποτελέσματα QA.":"Επανεξέτασε τις μπλοκαρισμένες εργασίες και τις εξαρτήσεις τους."):t.title+(t.note.isEmpty()?"":" — "+t.note);
  String goal=p.goal.length()>4000?p.goal.substring(0,4000)+" [σύνοψη πεδίου — ανατρέξε στο πλήρες έργο]":p.goal;
  String scope=p.tasks.length()>2000?p.tasks.substring(0,2000)+" [μερική προβολή]":p.tasks;
  if(action.length()>3500)action=action.substring(0,3500)+" [μερική προβολή]";
  return "Έργο: "+p.name+"\nΣτόχος: "+goal+"\nΑποθετήριο: "+p.repo+"\nΦάση: "+p.phase+"\nΕκκρεμότητες: "+scope+"\nΕπιλεγμένη εργασία: "+(action.trim().isEmpty()?"Ορισμός επόμενης εργασίας":action)+"\nΖητούμενο: αξιολόγησε την επιλεγμένη εργασία με τα πραγματικά διαθέσιμα στοιχεία. Κατάγραψε παραδοτέο, ελέγχους, εκκρεμότητες και επόμενη προτεινόμενη ενέργεια. Μην χαρακτηρίσεις ανεπιβεβαίωτη εργασία ολοκληρωμένη.";
 }
 String brief(Project p){
  return "Έργο: "+p.name+"\nΣτόχος: "+p.goal+"\nΑποθετήριο: "+p.repo+"\nΦάση: "+p.phase+"\nΕκκρεμότητες:\n"+p.tasks+"\nΟυρά εργασιών:\n"+taskSummary(p)+"\nΤελευταίο καταγεγραμμένο QA: "+(p.history.isEmpty()?"NOT VERIFIED":p.history.get(p.history.size()-1).result+" — "+p.history.get(p.history.size()-1).note)+"\nΕπόμενη ενέργεια:\n"+p.next;
 }
}
