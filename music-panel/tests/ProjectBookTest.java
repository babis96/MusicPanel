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
  System.out.println("PASS: isolation, round trip, QA gate, validation, regression");
 }
}
