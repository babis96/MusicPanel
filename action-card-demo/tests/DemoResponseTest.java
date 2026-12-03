package gr.actioncarddemo.app;
import java.util.HashSet;
public final class DemoResponseTest {
 public static void main(String[] args){
  HashSet<String> actions=new HashSet<>();
  if(DemoResponse.COUNT!=15)throw new AssertionError("count");
  for(int i=0;i<DemoResponse.COUNT;i++){
   DemoResponse d=DemoResponse.at(i);
   if(!actions.add(d.action))throw new AssertionError("duplicate action");
   if(d.bodySteps<1||d.textEnd<=d.bodySteps||d.end<d.textEnd||d.delayMs<=0)throw new AssertionError("invalid presentation");
   if(!DemoResponse.reveal(d.body,0,d.bodySteps).isEmpty())throw new AssertionError("initial");
   if(!DemoResponse.reveal(d.body,d.bodySteps,d.bodySteps).equals(d.body))throw new AssertionError("body");
   if(!DemoResponse.reveal(d.ending,d.textEnd-d.bodySteps,d.textEnd-d.bodySteps).equals(d.ending))throw new AssertionError("ending");
  }
  System.out.println("PASS: 15 unique local presentation samples");
 }
}
