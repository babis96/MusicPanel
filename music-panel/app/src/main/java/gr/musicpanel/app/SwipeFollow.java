package gr.musicpanel.app;

/**
 * State of the swipe fallback of the scroll follower (used only when the chat exposes no scrollable list and no jump arrow).
 * A swipe is verified on the next scan by the upper half of the screen having moved; after a swipe that moved nothing the end
 * was reached: wait 4 s, then try again only when the content changed. Pure logic with no Android dependencies.
 */
final class SwipeFollow {
    static final long BACKOFF_MS = 4000L;
    private long lastSwipeAt, blockedUntil;
    private int[] startSig, endSig;

    void reset() { lastSwipeAt = 0; blockedUntil = 0; startSig = null; endSig = null; }

    /** Returns 1 = swipe now (then call swiped), -1 = at the end, 0 = nothing known. */
    int decide(long now, int[] sig) {
        if (sig == null) return 0;
        if (lastSwipeAt != 0) { // verify the previous swipe
            lastSwipeAt = 0;
            if (!ScreenSignature.movedTop(startSig, sig)) {
                blockedUntil = now + BACKOFF_MS;
                endSig = sig;
                return -1;
            }
        }
        if (now < blockedUntil) return -1;
        if (endSig != null && !ScreenSignature.moved(endSig, sig)) return -1; // nothing new since the end was reached
        endSig = null;
        return 1;
    }

    void swiped(long now, int[] sig) { lastSwipeAt = now; startSig = sig; }
}
