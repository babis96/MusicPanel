package gr.musicpanel.app;

/** javac -d out RecoveryFlow.java RecoveryFlowTest.java && java -cp out gr.musicpanel.app.RecoveryFlowTest */
public final class RecoveryFlowTest {
    static int n;
    static void check(boolean ok) { n++; if (!ok) throw new AssertionError("case " + n); }
    static RecoveryFlow.Obs obs() { return new RecoveryFlow.Obs(); }
    static RecoveryFlow.Obs fresh() { RecoveryFlow.Obs o = obs(); o.hasComposer = true; o.composerEmpty = true; return o; }
    public static void main(String[] a) {
        // 1. maximum length: the pending button command is sent in a new chat via the banner button
        RecoveryFlow f = new RecoveryFlow();
        RecoveryFlow.Obs o = obs(); o.errorMax = true; o.lowestCommand = "Συνέχεια — ATLAS-MASTER-TB-092"; o.hasStartNewChat = true; o.hasMenu = true; o.hasComposer = true; o.composerEmpty = true;
        check(f.step(0, o, "").equals(RecoveryFlow.Act.NONE) && !f.active());
        check(f.step(600, o, "") == RecoveryFlow.Act.NONE && f.active() && f.command().equals("Συνέχεια — ATLAS-MASTER-TB-092"));
        check(f.step(1200, o, "") == RecoveryFlow.Act.TAP_START_NEW_CHAT);
        check(f.step(1800, fresh(), "") == RecoveryFlow.Act.NONE);   // too soon after the tap
        check(f.step(3000, fresh(), "") == RecoveryFlow.Act.NONE);   // fresh seen once
        check(f.step(3600, fresh(), "") == RecoveryFlow.Act.NONE);   // fresh seen twice -> typing
        check(f.step(4200, fresh(), "") == RecoveryFlow.Act.SET_TEXT);
        RecoveryFlow.Obs typed = fresh(); typed.composerEmpty = false; typed.composerHasCommand = true;
        check(f.step(4800, typed, "") == RecoveryFlow.Act.TAP_SEND);
        RecoveryFlow.Obs gen = fresh(); gen.generating = true;
        check(f.step(5400, gen, "") == RecoveryFlow.Act.DONE && !f.active());
        // 2. stream error: the last tapped command, new chat through the sidebar
        f = new RecoveryFlow();
        o = obs(); o.errorStream = true; o.hasMenu = true;
        f.step(0, o, "Συνέχεια — Y"); f.step(600, o, "Συνέχεια — Y");
        check(f.step(1200, o, "Συνέχεια — Y") == RecoveryFlow.Act.TAP_MENU);
        check(f.step(1800, o, "Συνέχεια — Y") == RecoveryFlow.Act.NONE);   // sidebar not there yet
        RecoveryFlow.Obs side = obs(); side.hasSidebarNewChat = true; side.errorStream = true;
        check(f.step(2400, side, "Συνέχεια — Y") == RecoveryFlow.Act.TAP_SIDEBAR_NEW_CHAT);
        // 3. no known command -> fail instead of guessing
        f = new RecoveryFlow();
        o = obs(); o.errorStream = true;
        f.step(0, o, ""); check(f.step(600, o, "") == RecoveryFlow.Act.FAIL && f.failReason().contains("εντολή"));
        // 4. no menu and no button -> fails after the time limit
        f = new RecoveryFlow();
        o = obs(); o.errorStream = true;
        f.step(0, o, "X"); f.step(600, o, "X");
        check(f.step(1200 + RecoveryFlow.START_LIMIT_MS, o, "X") == RecoveryFlow.Act.FAIL);
        // 5. a new chat that never appears -> fail
        f = new RecoveryFlow();
        o = obs(); o.errorMax = true; o.lowestCommand = "Z"; o.hasStartNewChat = true;
        f.step(0, o, ""); f.step(600, o, ""); check(f.step(1200, o, "") == RecoveryFlow.Act.TAP_START_NEW_CHAT);
        check(f.step(1200 + RecoveryFlow.WAIT_LIMIT_MS + 10, o, "") == RecoveryFlow.Act.FAIL);
        // 6. a single flicker of an error never starts anything
        f = new RecoveryFlow();
        o = obs(); o.errorStream = true;
        check(f.step(0, o, "X") == RecoveryFlow.Act.NONE);
        check(f.step(600, obs(), "X") == RecoveryFlow.Act.NONE && !f.active());
        check(f.step(1200, o, "X") == RecoveryFlow.Act.NONE && !f.active());
        // 7. typing is retried and gives up
        f = new RecoveryFlow();
        o = obs(); o.errorMax = true; o.lowestCommand = "Z"; o.hasStartNewChat = true;
        f.step(0, o, ""); f.step(600, o, ""); f.step(1200, o, "");
        f.step(3000, fresh(), ""); f.step(3600, fresh(), "");
        long t = 4200; int sets = 0; RecoveryFlow.Act act;
        do { act = f.step(t, fresh(), ""); if (act == RecoveryFlow.Act.SET_TEXT) sets++; t += 3100; } while (act != RecoveryFlow.Act.FAIL && t < 60000);
        check(act == RecoveryFlow.Act.FAIL && sets == 3);
        System.out.println("PASS: " + n + " recovery flow checks");
    }
}
