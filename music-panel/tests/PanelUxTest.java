package gr.musicpanel.app;
public final class PanelUxTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  ProjectBook b=new ProjectBook();ProjectBook.Project a=b.add("Bologna Spesa"),c=b.add("MusicPanel — Project Control Center");
  b.select(a.id);
  check(PanelUx.quick(b.projects,b.selected).get(0)==a);
  check(PanelUx.quick(b.projects,c.id).get(0)==a);
  check(PanelUx.name(c).equals("MusicPanel"));
  check(PanelUx.label(b,a).startsWith("✓ "));check(!PanelUx.label(b,c).startsWith("✓ "));
  check(PanelUx.label(b,a).contains("Σύνδεση"));
  b.linkChat(a,"https://chatgpt.com/c/00000000-0000-0000-0000-000000000001",1L);
  check(!PanelUx.label(b,a).contains("Σύνδεση"));
  for(int i=2;i<30;i++)b.add("Έργο "+i);
  check(b.projects.size()==30);
  check(PanelUx.quick(b.projects,b.selected).size()==2);
  check(PanelUx.quick(b.projects,b.selected).get(0)==b.active());
  check(PanelUx.search(b.projects,"εργο").size()==28);
  check(PanelUx.search(b.projects,"ΕΡΓΟ 29").get(0)==b.active());
  check(PanelUx.search(b.projects,"musicpanel").get(0)==c);
  check(PanelUx.search(b.projects,"  ").size()==30);
  check(PanelUx.search(b.projects,"unmatched").isEmpty());
  check(PanelUx.normalized("ΤΕΛΟΣ").equals(PanelUx.normalized("τέλος")));
  check(PanelUx.columns(320,1f));check(!PanelUx.columns(319,1f));check(!PanelUx.columns(360,1.3f));
  check(PanelUx.contrast(PanelUx.LIGHT_TEXT,PanelUx.LIGHT_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_MUTED,PanelUx.LIGHT_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_TEXT,PanelUx.LIGHT_SURFACE)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_TEXT,PanelUx.DARK_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_MUTED,PanelUx.DARK_BG)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_TEXT,PanelUx.DARK_SURFACE)>=4.5);
  check(PanelUx.contrast(PanelUx.LIGHT_BG,PanelUx.LIGHT_TEXT)>=4.5);
  check(PanelUx.contrast(PanelUx.DARK_BG,PanelUx.DARK_TEXT)>=4.5);
  ProjectBook restored=ProjectBook.decode(b.encode());
  check(restored.projects.size()==30);check(restored.selected.equals(b.selected));check(!restored.currentChat(restored.projects.get(0)).isEmpty());
  System.out.println("PASS: "+n+" UX search, quick projects, access, contrast, migration checks");
 }
}
