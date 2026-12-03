package gr.actioncarddemo.app;
public final class DemoResponseTest {
 public static void main(String[] args){
  for(int i=0;i<DemoResponse.COUNT;i++){
   DemoResponse d=DemoResponse.at(i);
   if(!DemoResponse.reveal(d.body,0,DemoResponse.CARD).isEmpty())throw new AssertionError("initial");
   if(!DemoResponse.reveal(d.body,DemoResponse.CARD,DemoResponse.CARD).equals(d.body))throw new AssertionError("full body");
   if(!DemoResponse.reveal(d.ending,DemoResponse.END-DemoResponse.CARD,DemoResponse.END-DemoResponse.CARD).equals(d.ending))throw new AssertionError("full ending");
   int p=0;for(int j=0;j<DemoResponse.END+2;j++)p=DemoResponse.advance(p);
   if(p!=DemoResponse.END)throw new AssertionError("bounded");
  }
  System.out.println("PASS: fixed local response rendering");
 }
}
