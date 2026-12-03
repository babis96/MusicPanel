package gr.actioncarddemo.app;

/** Fixed offline sample text, not an AI service or a transcript of an external app. */
final class DemoResponse {
 static final int CARD=22, END=32, COUNT=3;
 final String heading,body,title,detail,action,ending;
 private DemoResponse(String heading,String body,String title,String detail,String action,String ending){
  this.heading=heading;this.body=body;this.title=title;this.detail=detail;this.action=action;this.ending=ending;
 }
 static DemoResponse at(int index){
  switch(index){
   case 1:return new DemoResponse("Τοπικός έλεγχος","Εξέτασα τα διαθέσιμα στοιχεία του δοκιμαστικού έργου.\n\nΗ κατάσταση του συστήματος δεν έχει επιβεβαιωθεί. Χρειάζεται πρώτα μια ανεξάρτητη μέτρηση, ώστε η αναφορά να μη βασίζεται σε υποθέσεις.","Απαιτούνται διαγνωστικά συσκευής","Επόμενο βήμα: τοπικός έλεγχος.","Προετοιμασία διαγνωστικών","Η αναφορά αυτή είναι παράδειγμα. Δεν πραγματοποιήθηκε πραγματική διάγνωση.");
   case 2:return new DemoResponse("Επανεξέταση σχεδίου","Το δοκιμαστικό σχέδιο έχει δύο εκκρεμότητες.\n\nΗ αρχική μέθοδος δεν κάλυψε το κριτήριο αποδοχής. Προτείνω να επανεξετάσουμε τις υποθέσεις και να συγκρίνουμε δύο εναλλακτικές λύσεις.","Απαιτείται αλλαγή προσέγγισης","Χρειάζεται αναθεώρηση του σχεδίου.","Αλλαγή προσέγγισης","Το παράδειγμα ολοκληρώθηκε. Καμία πραγματική εργασία δεν εκτελέστηκε.");
   default:return new DemoResponse("Αναφορά δοκιμαστικού έργου","Η υλοποίηση στο παράδειγμα ολοκληρώθηκε.\n\nΑπομένει ο έλεγχος της ποιότητας: επιβεβαίωση των απαιτήσεων, έλεγχος πιθανών σφαλμάτων και καταγραφή των ευρημάτων. Τα αποτελέσματα θα αξιολογηθούν χωριστά.","Η υλοποίηση ολοκληρώθηκε","Εκκρεμεί η πιστοποίηση του κώδικα.","Εκτέλεση QA","Η παραπάνω κάρτα είναι δοκιμαστική. Η τελική κατάσταση θα κριθεί από πραγματικά αποτελέσματα QA.");
  }
 }
 static int advance(int current){return Math.min(END,Math.max(0,current)+1);}
 static String reveal(String text,int progress,int limit){int n=(int)((long)text.length()*Math.min(limit,Math.max(0,progress))/limit);return text.substring(0,n);}
}
