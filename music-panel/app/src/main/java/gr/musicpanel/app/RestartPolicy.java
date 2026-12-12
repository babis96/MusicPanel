package gr.musicpanel.app;

/**
 * Rules for reopening the apps when one of them closes unexpectedly. Pure logic with no Android dependencies:
 * the service records a heartbeat, so a start that follows a recent heartbeat without a clean stop was a crash or a kill;
 * every reopening is rate limited so a crash loop cannot run away.
 */
final class RestartPolicy {
    private RestartPolicy() {}

    static final long ALIVE_MAX_AGE_MS = 120000L;   // older heartbeat = reboot or long pause, not a crash
    static final long CHAT_MISSING_MS = 15000L;     // ChatGPT absent this long while the panel is on screen
    static final long CHAT_COOLDOWN_MS = 45000L;    // minimum time between two ChatGPT launches
    static final long WINDOW_MS = 600000L;          // rate limit window
    static final long CRASH_LOOP_MS = 30000L;       // a second crash this soon does not schedule another restart
    static final int MAX_PANEL_RELAUNCHES = 3, MAX_CHAT_LAUNCHES = 4;

    static boolean unexpectedRestart(String runState, long aliveAt, long now) {
        long age = now - aliveAt;
        return "running".equals(runState) && aliveAt > 0 && age >= 0 && age < ALIVE_MAX_AGE_MS;
    }

    static boolean restartAfterCrash(boolean enabled, long lastCrashAt, long now) {
        return enabled && (lastCrashAt == 0 || now - lastCrashAt >= CRASH_LOOP_MS);
    }

    static boolean allowPanelRelaunch(long[] times, long now) {
        return countRecent(times, now) < MAX_PANEL_RELAUNCHES;
    }

    static boolean allowChatLaunch(long[] times, long now) {
        long latest = 0;
        for (long t : times) latest = Math.max(latest, t);
        return countRecent(times, now) < MAX_CHAT_LAUNCHES && (latest == 0 || now - latest >= CHAT_COOLDOWN_MS);
    }

    static boolean chatMissingTooLong(long missingSince, long now, boolean panelVisible) {
        return panelVisible && missingSince != 0 && now - missingSince >= CHAT_MISSING_MS;
    }

    static int countRecent(long[] times, long now) {
        int n = 0;
        for (long t : times) if (now - t >= 0 && now - t < WINDOW_MS) n++;
        return n;
    }

    static long[] decode(String csv) {
        if (csv == null || csv.trim().isEmpty()) return new long[0];
        String[] parts = csv.split(",");
        long[] out = new long[parts.length];
        int k = 0;
        for (String p : parts) {
            try { out[k] = Long.parseLong(p.trim()); k++; } catch (NumberFormatException ignored) { /* skip a damaged entry */ }
        }
        return java.util.Arrays.copyOf(out, k);
    }

    /** Keeps only the entries that still matter for the rate limit. */
    static String encode(long[] times, long now) {
        StringBuilder sb = new StringBuilder();
        for (long t : times) {
            if (now - t < 0 || now - t >= WINDOW_MS) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(t);
        }
        return sb.toString();
    }
}
