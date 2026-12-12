package gr.musicpanel.app;

import java.util.Arrays;

/** javac -d out AutoTapPolicy.java RestartPolicy.java CrashDialog.java RestartPolicyTest.java && java -cp out gr.musicpanel.app.RestartPolicyTest */
public final class RestartPolicyTest {
    static int n;
    static void check(boolean ok) { n++; if (!ok) throw new AssertionError("case " + n); }
    public static void main(String[] a) {
        long now = 1_000_000_000L;
        // crash or kill: still "running" and the heartbeat is fresh
        check(RestartPolicy.unexpectedRestart("running", now - 5000, now));
        check(!RestartPolicy.unexpectedRestart("clean", now - 5000, now));       // normal stop
        check(!RestartPolicy.unexpectedRestart("running", now - 300000, now));   // reboot or long gap
        check(!RestartPolicy.unexpectedRestart("running", 0, now));              // first ever start
        check(!RestartPolicy.unexpectedRestart("running", now + 5000, now));     // clock went backwards
        // crash restart only while running unattended and never in a loop
        check(RestartPolicy.restartAfterCrash(true, 0, now));
        check(!RestartPolicy.restartAfterCrash(false, 0, now));
        check(!RestartPolicy.restartAfterCrash(true, now - 10000, now));
        check(RestartPolicy.restartAfterCrash(true, now - 60000, now));
        // rate limits
        check(RestartPolicy.allowPanelRelaunch(new long[]{}, now));
        check(RestartPolicy.allowPanelRelaunch(new long[]{now - 1000, now - 2000}, now));
        check(!RestartPolicy.allowPanelRelaunch(new long[]{now - 1000, now - 2000, now - 3000}, now));
        check(RestartPolicy.allowPanelRelaunch(new long[]{now - 700000, now - 800000, now - 900000}, now)); // old ones expired
        check(RestartPolicy.allowChatLaunch(new long[]{}, now));
        check(!RestartPolicy.allowChatLaunch(new long[]{now - 10000}, now));     // cooldown
        check(RestartPolicy.allowChatLaunch(new long[]{now - 50000}, now));
        check(!RestartPolicy.allowChatLaunch(new long[]{now - 500000, now - 400000, now - 300000, now - 200000}, now));
        // ChatGPT missing while the panel is on screen
        check(RestartPolicy.chatMissingTooLong(now - 16000, now, true));
        check(!RestartPolicy.chatMissingTooLong(now - 16000, now, false));       // the user went to another app
        check(!RestartPolicy.chatMissingTooLong(now - 5000, now, true));
        check(!RestartPolicy.chatMissingTooLong(0, now, true));
        // storage round trip drops expired entries and damaged ones
        long[] times = RestartPolicy.decode(RestartPolicy.encode(new long[]{now - 1000, now - 900000, now - 2000}, now));
        check(times.length == 2);
        check(RestartPolicy.decode("12,x,34").length == 2 && RestartPolicy.decode("").length == 0 && RestartPolicy.decode(null).length == 0);
        // system crash dialog
        check("Close app".equals(CrashDialog.pick(Arrays.asList("ChatGPT keeps stopping", "App info", "Close app"))));
        check("Close app".equals(CrashDialog.pick(Arrays.asList("ChatGPT isn't responding", "Close app", "Wait"))));
        check("OK".equals(CrashDialog.pick(Arrays.asList("Το ChatGPT διακόπηκε", "OK"))));
        check(CrashDialog.pick(Arrays.asList("Κανονικό παράθυρο", "OK", "Close")) == null);
        check(CrashDialog.pick(Arrays.asList("ChatGPT keeps stopping", "App info")) == null);
        System.out.println("PASS: " + n + " restart policy checks");
    }
}
