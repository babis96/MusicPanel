package gr.musicpanel.app;

import java.util.List;

/**
 * Recognizes the two chat errors that need a fresh conversation: "maximum length reached" and a failed message stream.
 * Pure text logic with no Android dependencies. The error text must be the lowest real content on screen, so an old error
 * that is merely visible while scrolling through the history never counts.
 */
final class ChatError {
    private ChatError() {}

    enum Kind { NONE, MAX_LENGTH, STREAM }

    private static final String[] IGNORE = {"start new chat", "new chat", "retry", "try again", "regenerate", "info", "dismiss"};

    static Kind classify(String label) {
        String n = AutoTapPolicy.norm(label);
        if (n.contains("maximum length for this conversation") || n.contains("reached the maximum length")
                || n.contains("μεγιστο μηκος")) return Kind.MAX_LENGTH;
        if (n.length() <= 70 && (n.startsWith("error in message stream") || n.startsWith("something went wrong")
                || n.startsWith("network error") || n.startsWith("error generating") || n.startsWith("there was an error")
                || n.startsWith("an error occurred") || n.startsWith("κατι πηγε στραβα") || n.startsWith("σφαλμα"))) return Kind.STREAM;
        return Kind.NONE;
    }

    private static boolean ignorable(String label) {
        String n = AutoTapPolicy.norm(label);
        if (n.length() <= 14) return true; // icon descriptions such as "Copy" or "Good response" are short
        for (String s : IGNORE) if (n.equals(s)) return true;
        return false;
    }

    /** labels/tops: every visible text of the chat window with its top edge; limitBottom: top of the composer. */
    static Kind detect(List<String> labels, List<Integer> tops, int limitBottom) {
        Kind kind = Kind.NONE;
        int errTop = Integer.MIN_VALUE;
        for (int i = 0; i < labels.size(); i++) {
            int top = tops.get(i);
            if (top >= limitBottom) continue;
            Kind k = classify(labels.get(i));
            if (k != Kind.NONE && top >= errTop) { kind = k; errTop = top; }
        }
        if (kind == Kind.NONE) return kind;
        for (int i = 0; i < labels.size(); i++) {
            int top = tops.get(i);
            if (top >= limitBottom) continue;
            if (top > errTop + 140 && !ignorable(labels.get(i))) return Kind.NONE; // real content below: an old error
        }
        return kind;
    }
}
