package gr.musicpanel.app;
import java.util.*;

/** Plain-JVM test: javac -d /tmp/at music-panel/app/src/main/java/gr/musicpanel/app/AutoTap{Policy,Engine}.java music-panel/tests/AutoTapEngineTest.java && java -cp /tmp/at gr.musicpanel.app.AutoTapEngineTest */
public final class AutoTapEngineTest {
 static int fails;
 static void eq(String name, Object a, Object b) { if (!Objects.equals(a, b)) { fails++; System.out.println("FAIL " + name + ": " + a + " != " + b); } }
 static final List<String> NONE = Collections.emptyList();
 static List<String> L(String... s) { return Arrays.asList(s); }
 static AutoTapEngine.Kind k(AutoTapEngine e, boolean gen, boolean settle, List<String> l, long t) { return e.step(gen, settle, l, t).kind; }

 public static void main(String[] a) {
  AutoTapEngine.Kind N = AutoTapEngine.Kind.NOTHING, C = AutoTapEngine.Kind.CLICK;
  // 1. pre-existing button at start is never tapped; no generation means no tap
  AutoTapEngine e = new AutoTapEngine();
  for (int i = 0; i < 6; i++) eq("preexisting" + i, k(e, false, false, L("Εκτέλεση QA"), i * 1500L), N);
  // 2. generation finishes, one new button -> tap after two calm polls
  e = new AutoTapEngine(); k(e, false, false, NONE, 0);
  eq("gen1", k(e, true, true, NONE, 1500), N);
  eq("idle1", k(e, false, false, L("Εκτέλεση QA"), 3000), N);
  AutoTapEngine.Decision d = e.step(false, false, L("Εκτέλεση QA"), 4500);
  eq("click", d.kind, C); eq("clicklabel", d.label, "Εκτέλεση QA");
  // 3. confirmed by generation starting; then the same label reappears after the old one scrolled away
  eq("confirm", k(e, true, true, NONE, 6000), N); eq("clicks", e.clicks(), 1);
  eq("gen2", k(e, true, true, NONE, 7500), N);
  eq("idle2a", k(e, false, false, L("Εκτέλεση QA"), 9000), N);
  eq("click2", k(e, false, false, L("Εκτέλεση QA"), 10500), C);
  // 4. old button still visible + same label new one -> still exactly one new
  e = new AutoTapEngine(); k(e, false, false, L("Α"), 0); k(e, true, true, L("Α"), 1500);
  k(e, false, false, L("Α", "Α"), 3000); eq("dup-label", k(e, false, false, L("Α", "Α"), 4500), C);
  // 5. two new buttons -> stop, never guess
  e = new AutoTapEngine(); k(e, false, false, NONE, 0); k(e, true, true, NONE, 1500);
  k(e, false, false, L("Α", "Β"), 3000); eq("ambiguous", k(e, false, false, L("Α", "Β"), 4500), AutoTapEngine.Kind.STOP_AMBIGUOUS);
  // 6. click that is never confirmed -> stop, no second tap
  e = new AutoTapEngine(); k(e, false, false, NONE, 0); k(e, true, true, NONE, 1500);
  k(e, false, false, L("Α"), 3000); eq("c", k(e, false, false, L("Α"), 4500), C);
  eq("wait", k(e, false, false, L("Α"), 10000), N);
  eq("unconfirmed", k(e, false, false, L("Α"), 4500 + AutoTapEngine.CONFIRM_MS + 1), AutoTapEngine.Kind.STOP_UNCONFIRMED);
  // 7. scrolling old history into view without any generation never taps
  e = new AutoTapEngine(); k(e, false, false, NONE, 0);
  for (int i = 1; i < 8; i++) eq("scroll" + i, k(e, false, i % 2 == 0, L("Β"), i * 1500L), N);
  // 8. unknown stop label: sustained text changes count as generating
  e = new AutoTapEngine(); k(e, false, false, NONE, 0);
  for (int i = 1; i <= 3; i++) k(e, false, true, NONE, i * 1500L);
  k(e, false, false, L("Γ"), 7000); eq("streak-click", k(e, false, false, L("Γ"), 8500), C);
  // 9. cap
  e = new AutoTapEngine(); e.cap = 1; k(e, false, false, NONE, 0); k(e, true, true, NONE, 1);
  k(e, false, false, L("Δ"), 2); eq("cap-click", k(e, false, false, L("Δ"), 3), C);
  eq("cap-stop", k(e, true, true, NONE, 4), AutoTapEngine.Kind.STOP_CAP);
  // 10. resume: a button already waiting at the end of the chat is tapped once after a manual resume
  e = new AutoTapEngine(); e.armResume(); k(e, false, false, L("Ε"), 0);
  eq("resume-wait", k(e, false, false, L("Ε"), 1500), N);
  eq("resume-click", k(e, false, false, L("Ε"), 3000), C);
  // 11. resume with an old button above and the newest below: the lowest one is chosen, not an ambiguity stop
  e = new AutoTapEngine(); e.armResume(); e.step(false, false, L("Ζ", "Η"), 0, "Η");
  e.step(false, false, L("Ζ", "Η"), 1500, "Η");
  d = e.step(false, false, L("Ζ", "Η"), 3000, "Η");
  eq("resume-lowest", d.kind, C); eq("resume-lowest-label", d.label, "Η");
  // 12. without resume, pre-existing buttons stay untouched (scroll/start safety)
  e = new AutoTapEngine(); k(e, false, false, L("Θ"), 0);
  for (int i = 1; i < 6; i++) eq("noresume" + i, k(e, false, false, L("Θ"), i * 1500L), N);
  // 13. arming after the engine already started (used once the start scroll finished)
  e = new AutoTapEngine(); k(e, false, false, L("Ι"), 0);
  eq("armed-late-wait", k(e, false, false, L("Ι"), 1500), N);
  e.armResume();
  eq("armed-late-1", k(e, false, false, L("Ι"), 3000), N);
  eq("armed-late-click", k(e, false, false, L("Ι"), 4500), C);
  // policy
  for (String ok : new String[]{"Εκτέλεση QA", "Προετοιμασία διαγνωστικών", "Ανασχεδιασμός και υλοποίηση", "Continue generating", "Display report"})
   eq("allow " + ok, AutoTapPolicy.denied(ok), false);
  for (String bad : new String[]{"Αποστολή", "Send", "Διαγραφή συνομιλίας", "Upgrade to Plus", "Ask ChatGPT", "Ρώτα οτιδήποτε", "Pay now", "Αναβάθμιση"})
   eq("deny " + bad, AutoTapPolicy.denied(bad), true);
  eq("stop", AutoTapPolicy.stopLabel("Stop"), true); eq("stop-gr", AutoTapPolicy.stopLabel("Διακοπή"), true); eq("nostop", AutoTapPolicy.stopLabel("Εκτέλεση QA"), false);
  eq("cand", AutoTapPolicy.candidate("Εκτέλεση QA", 56, 312, 664, 375, true, true, true, 720, 48, 330, 1330), true);
  eq("cand-narrow-icon", AutoTapPolicy.candidate("Μενού", 28, 100, 100, 170, true, true, true, 720, 48, 330, 1330), false);
  eq("cand-below-composer", AutoTapPolicy.candidate("Εκτέλεση QA", 56, 1350, 664, 1420, true, true, true, 720, 48, 330, 1330), false);
  System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
  if (fails != 0) System.exit(1);
 }
}
