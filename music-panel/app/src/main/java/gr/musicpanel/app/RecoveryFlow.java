package gr.musicpanel.app;

/**
 * Step-by-step recovery from a full or failed chat: open a new conversation, type the command that could not run and send it.
 * Pure state machine with no Android dependencies; the service feeds it what it sees on screen and performs the returned action.
 * Every wait has a time limit; on failure the caller keeps the command (clipboard) and stops instead of guessing.
 */
final class RecoveryFlow {
    enum Act { NONE, TAP_START_NEW_CHAT, TAP_MENU, TAP_SIDEBAR_NEW_CHAT, SET_TEXT, TAP_SEND, DONE, FAIL }

    private enum Step { IDLE, START, WAIT_CHAT, TYPE, VERIFY_TYPE, VERIFY_SEND }

    /** What the screen shows right now. */
    static final class Obs {
        boolean errorMax, errorStream, generating;
        String lowestCommand = "";
        boolean hasStartNewChat, hasMenu, hasSidebarNewChat;
        boolean hasComposer, composerEmpty, composerHasCommand;
    }

    static final long START_LIMIT_MS = 25000, WAIT_LIMIT_MS = 15000, MENU_LIMIT_MS = 6000;
    private Step step = Step.IDLE;
    private String command = "", failReason = "";
    private boolean maxLength, menuTapped;
    private int seen, freshSeen, typeTries, sendTries;
    private long startedAt, actAt;

    boolean active() { return step != Step.IDLE; }
    String command() { return command; }
    String failReason() { return failReason; }

    void reset() {
        step = Step.IDLE; seen = 0; freshSeen = 0; typeTries = 0; sendTries = 0; menuTapped = false; command = ""; failReason = "";
    }

    String describe() {
        switch (step) {
            case START: return "ανοίγω νέα συνομιλία";
            case WAIT_CHAT: return "περιμένω τη νέα συνομιλία";
            case TYPE: case VERIFY_TYPE: return "γράφω την εντολή";
            case VERIFY_SEND: return "στέλνω την εντολή";
            default: return "";
        }
    }

    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }

    private Act fail(String reason) {
        failReason = reason;
        step = Step.IDLE;
        seen = 0;
        return Act.FAIL;
    }

    Act step(long now, Obs o, String lastTapped) {
        switch (step) {
            case IDLE: {
                boolean err = (o.errorMax || o.errorStream) && !o.generating;
                seen = err ? seen + 1 : 0;
                if (seen < 2) return Act.NONE; // the error must be stable for two scans
                String cmd = o.errorMax && !blank(o.lowestCommand) ? o.lowestCommand : lastTapped;
                if (blank(cmd)) return fail("δεν ξέρω ποια εντολή να ξαναστείλω");
                command = cmd.trim();
                maxLength = o.errorMax;
                step = Step.START;
                startedAt = now; actAt = now;
                menuTapped = false; seen = 0; freshSeen = 0; typeTries = 0; sendTries = 0;
                return Act.NONE;
            }
            case START:
                if (now - startedAt > START_LIMIT_MS) return fail("δεν βρέθηκε τρόπος να ανοίξει νέα συνομιλία");
                if (maxLength && o.hasStartNewChat) { step = Step.WAIT_CHAT; actAt = now; freshSeen = 0; return Act.TAP_START_NEW_CHAT; }
                if (o.hasSidebarNewChat) { step = Step.WAIT_CHAT; actAt = now; freshSeen = 0; return Act.TAP_SIDEBAR_NEW_CHAT; }
                if (!menuTapped && o.hasMenu) { menuTapped = true; actAt = now; return Act.TAP_MENU; }
                if (menuTapped && now - actAt > MENU_LIMIT_MS) return fail("δεν βρέθηκε το «New chat» στο μενού");
                return Act.NONE;
            case WAIT_CHAT: {
                if (now - actAt > WAIT_LIMIT_MS) return fail("δεν άνοιξε νέα συνομιλία");
                if (now - actAt < 1500) return Act.NONE;
                boolean fresh = o.hasComposer && o.composerEmpty && !o.errorMax && !o.errorStream
                        && !o.hasStartNewChat && !o.hasSidebarNewChat && !o.generating;
                freshSeen = fresh ? freshSeen + 1 : 0;
                if (freshSeen >= 2) { step = Step.TYPE; actAt = now; }
                return Act.NONE;
            }
            case TYPE:
                if (!o.hasComposer) return now - actAt > WAIT_LIMIT_MS ? fail("δεν βρέθηκε το πεδίο γραφής") : Act.NONE;
                if (++typeTries > 3) return fail("δεν μπόρεσα να γράψω την εντολή");
                step = Step.VERIFY_TYPE; actAt = now;
                return Act.SET_TEXT;
            case VERIFY_TYPE:
                if (o.composerHasCommand) {
                    if (++sendTries > 3) return fail("δεν στάλθηκε η εντολή");
                    step = Step.VERIFY_SEND; actAt = now;
                    return Act.TAP_SEND;
                }
                if (now - actAt > 3000) { step = Step.TYPE; actAt = now; }
                return Act.NONE;
            case VERIFY_SEND:
                if (o.generating || (o.hasComposer && o.composerEmpty && now - actAt > 2500)) { step = Step.IDLE; seen = 0; return Act.DONE; }
                if (now - actAt > 10000) {
                    if (++sendTries > 3) return fail("δεν στάλθηκε η εντολή");
                    actAt = now;
                    return Act.TAP_SEND;
                }
                return Act.NONE;
            default:
                return Act.NONE;
        }
    }
}
