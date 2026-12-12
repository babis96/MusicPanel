package gr.musicpanel.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** javac -d out AutoTapPolicy.java ChatError.java ChatErrorTest.java && java -cp out gr.musicpanel.app.ChatErrorTest */
public final class ChatErrorTest {
    static int n;
    static void check(boolean ok) { n++; if (!ok) throw new AssertionError("case " + n); }
    static ChatError.Kind run(int limit, Object... pairs) {
        List<String> labels = new ArrayList<>(); List<Integer> tops = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) { labels.add((String) pairs[i]); tops.add((Integer) pairs[i + 1]); }
        return ChatError.detect(labels, tops, limit);
    }
    public static void main(String[] a) {
        String max = "You've reached the maximum length for this conversation, but you can keep talking by starting a new chat.";
        // the real screenshot: button above, icons, banner, then its own "Start new chat" button
        check(run(880, "Συνέχεια — ATLAS-MASTER-TB-092", 248, "Copy", 350, "Good response", 350, "Sources", 350, max, 440, "Start new chat", 620) == ChatError.Kind.MAX_LENGTH);
        check(run(880, "Δεν πραγματοποιήθηκαν αλλαγές", 150, "Error in message stream", 420) == ChatError.Kind.STREAM);
        check(run(880, "Something went wrong", 420, "Retry", 480) == ChatError.Kind.STREAM);
        // an old error with real content below it is ignored
        check(run(880, "Error in message stream", 100, "Μια κανονική απάντηση που συνεχίζεται κάτω από το σφάλμα και είναι μεγάλη", 400) == ChatError.Kind.NONE);
        // a normal sentence that merely mentions the words is not an error
        check(run(880, "In this log, something went wrong while the build ran, so we retried the whole step carefully.", 300) == ChatError.Kind.NONE);
        check(run(880, "Κανονική συνομιλία", 200, "Συνέχεια — X", 300) == ChatError.Kind.NONE);
        // below the composer limit does not count
        check(run(500, max, 700) == ChatError.Kind.NONE);
        check(run(880) == ChatError.Kind.NONE);
        check(ChatError.classify("Κάτι πήγε στραβά") == ChatError.Kind.STREAM);
        check(ChatError.classify("Έχετε φτάσει στο μέγιστο μήκος") == ChatError.Kind.MAX_LENGTH);
        System.out.println("PASS: " + n + " chat error checks");
    }
}
