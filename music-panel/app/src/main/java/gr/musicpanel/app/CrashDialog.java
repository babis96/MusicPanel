package gr.musicpanel.app;

import java.util.List;

/**
 * Recognizes the Android system dialog shown when an app crashed or hangs ("... keeps stopping", "... isn't responding")
 * and picks the button that closes it. Pure text logic with no Android dependencies.
 */
final class CrashDialog {
    private CrashDialog() {}

    private static final String[] PHRASES = {"keeps stopping", "has stopped", "isn't responding", "isnt responding", "stopped working",
            "δεν αποκρινεται", "συνεχιζει να διακοπτεται", "διακοπηκε"};
    private static final String[] BUTTONS = {"close app", "close", "ok", "κλεισιμο εφαρμογης", "κλεισιμο", "οκ"};

    /** Returns the label to click, or null when the labels are not such a dialog. */
    static String pick(List<String> labels) {
        boolean dialog = false;
        for (String l : labels) {
            String n = AutoTapPolicy.norm(l);
            if (n.length() > 120) continue; // dialog titles are short
            for (String p : PHRASES) if (n.contains(p)) { dialog = true; break; }
            if (dialog) break;
        }
        if (!dialog) return null;
        for (String want : BUTTONS) {
            for (String l : labels) if (AutoTapPolicy.norm(l).equals(want)) return l;
        }
        return null;
    }
}
