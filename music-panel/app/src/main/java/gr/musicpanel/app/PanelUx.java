package gr.musicpanel.app;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure local presentation policy, independent of chat or other apps. */
final class PanelUx {
 static final int LIGHT_BG=0xfffafafa,LIGHT_SURFACE=0xffeeeeee,LIGHT_TEXT=0xff171717,LIGHT_MUTED=0xff555555;
 static final int DARK_BG=0xff171717,DARK_SURFACE=0xff303030,DARK_TEXT=0xfff5f5f5,DARK_MUTED=0xffbdbdbd;
 static String name(ProjectBook.Project p){return p.name.equals("MusicPanel — Project Control Center")?"MusicPanel":p.name;}
 static String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replace('ς','σ').trim();}
 static List<ProjectBook.Project> search(List<ProjectBook.Project> rows,String query){
  String q=normalized(query);List<ProjectBook.Project> out=new ArrayList<>();
  for(ProjectBook.Project p:rows)if(normalized(name(p)).contains(q)||normalized(p.name).contains(q))out.add(p);
  return out;
 }
 static List<ProjectBook.Project> quick(List<ProjectBook.Project> rows,String active){
  List<ProjectBook.Project> out=new ArrayList<>();
  if(rows.size()<=2){out.addAll(rows);return out;}
  for(ProjectBook.Project p:rows)if(p.id.equals(active)){out.add(p);break;}
  for(ProjectBook.Project p:rows)if(out.size()<2&&!out.contains(p))out.add(p);
  return out;
 }
 static String label(ProjectBook book,ProjectBook.Project p){
  return (p.id.equals(book.selected)?"✓ ":"")+name(p)+(book.currentChat(p).isEmpty()?" · Σύνδεση":"");
 }
 static boolean columns(int width,float scale){return width>=320&&scale>0&&scale<=1.2f;}
 static double luminance(int color){
  double[] rgb={((color>>16)&255)/255.0,((color>>8)&255)/255.0,(color&255)/255.0};
  for(int i=0;i<3;i++)rgb[i]=rgb[i]<=.04045?rgb[i]/12.92:Math.pow((rgb[i]+.055)/1.055,2.4);
  return .2126*rgb[0]+.7152*rgb[1]+.0722*rgb[2];
 }
 static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
}
