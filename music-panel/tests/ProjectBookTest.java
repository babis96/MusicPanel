package gr.musicpanel.app;
public final class ProjectBookTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void reject(Runnable r){try{r.run();throw new AssertionError("expected rejection");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  ProjectBook b=new ProjectBook();check(b.active()==null);
  ProjectBook.Project a=b.add("Έργο Α");b.edit(a,"Έργο Α","Στόχος","owner/repo","Εργασία\n2","Επόμενο",ProjectBook.PHASES[2]);
  reject(()->b.edit(a,"Έργο Α","","","","",ProjectBook.PHASES[4]));
  b.record(a,"PASS","Build evidence",123);b.edit(a,a.name,a.goal,a.repo,a.tasks,a.next,ProjectBook.PHASES[4]);
  ProjectBook.Project c=b.add("Έργο Β");check(c.history.isEmpty());b.select(a.id);
  ProjectBook restored=ProjectBook.decode(b.encode());check(restored.projects.size()==2);check(restored.active().name.equals(a.name));check(restored.active().history.get(0).time==123);check(restored.active().tasks.equals(a.tasks));check(restored.brief(restored.active()).contains("Build evidence"));
  restored.record(restored.active(),"FAIL","Regression",124);check(restored.active().phase.equals(ProjectBook.PHASES[2]));
  restored.record(restored.active(),"PASS","New evidence",125);ProjectBook.Project a2=restored.active();restored.edit(a2,a2.name,"New scope",a2.repo,a2.tasks,a2.next,ProjectBook.PHASES[0]);check(a2.history.get(a2.history.size()-1).result.equals("NOT VERIFIED"));reject(()->restored.edit(a2,a2.name,a2.goal,a2.repo,a2.tasks,a2.next,ProjectBook.PHASES[4]));
  reject(()->restored.record(restored.active(),"PASS","",0));reject(()->ProjectBook.decode("version=2"));
  reject(()->restored.add(" "));reject(()->restored.select("missing"));
  ProjectBook.Task low=restored.putTask(a2,null,"Later","P3",ProjectBook.TASK_STATES[0],"");
  ProjectBook.Task high=restored.putTask(a2,null,"First","P1",ProjectBook.TASK_STATES[0],"");
  check(restored.recommended(a2)==high);check(restored.doneCount(a2)==0);check(restored.draft(a2).contains("Επιλεγμένη εργασία: First"));
  reject(()->restored.putTask(a2,high.id,high.title,"P1",ProjectBook.TASK_STATES[3],""));
  restored.putTask(a2,high.id,high.title,"P1",ProjectBook.TASK_STATES[2],"Dependency");
  check(restored.recommended(a2)==low);
  restored.record(a2,"PASS","partial evidence",126);
  reject(()->restored.edit(a2,a2.name,a2.goal,a2.repo,a2.tasks,a2.next,ProjectBook.PHASES[4]));
  restored.putTask(a2,high.id,high.title,"P1",ProjectBook.TASK_STATES[3],"Verified sample");
  check(a2.history.get(a2.history.size()-1).result.equals("NOT VERIFIED"));
  restored.putTask(a2,low.id,low.title,"P3",ProjectBook.TASK_STATES[3],"Verified sample");
  check(restored.allTasksDone(a2));check(restored.recommended(a2)==null);
  ProjectBook round=ProjectBook.decode(restored.encode());check(round.doneCount(round.active())==2);check(round.active().queue.get(0).id.equals(low.id));
  check(ProjectBook.decode(b.encode().replaceAll("(?m)^p\\.[0-9]+\\.queue=0\\r?\\n","")).projects.size()==2);
  System.out.println("PASS: isolation, round trip, QA gate, task queue, priorities, legacy data");
 }
}
