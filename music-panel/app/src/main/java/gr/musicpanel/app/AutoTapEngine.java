package gr.musicpanel.app;
import java.util.*;

/**
 * Decision logic for AutoTapService (no Android dependencies).
 * A button is tapped only when: a generation was observed and has finished, the screen is stable for two polls,
 * and exactly ONE new matching button appeared. Anything unclear stops the feature instead of guessing.
 */
final class AutoTapEngine {
 enum Kind { NOTHING, CLICK, STOP_AMBIGUOUS, STOP_UNCONFIRMED, STOP_CAP }
 static final class Decision {
  final Kind kind; final String label;
  Decision(Kind k, String l) { kind = k; label = l; }
 }
 static final long CONFIRM_MS = 25000;
 private static final Decision NOTHING = new Decision(Kind.NOTHING, "");
 private final Map<String, Integer> baseline = new HashMap<>();
 private boolean started, sawGen, awaiting, resumeArmed, resumeSelect;
 private int idle, clicks, awaitCount, settleStreak;
 private String awaitLabel = "";
 private long awaitSince;
 int cap = 20;

 int clicks() { return clicks; }
 boolean awaiting() { return awaiting; }
 /** After a pause/stop and a manual resume: a button already waiting at the end of the chat is tapped once. */
 void armResume() {
  if (!started) { resumeArmed = true; return; }
  baseline.clear(); sawGen = true; resumeSelect = true; idle = 0;
 }
 void reset() { resumeArmed = false; resumeSelect = false; baseline.clear(); started = false; sawGen = false; awaiting = false; idle = 0; clicks = 0; awaitCount = 0; settleStreak = 0; awaitLabel = ""; }

 private static Map<String, Integer> count(List<String> labels) {
  Map<String, Integer> m = new HashMap<>();
  for (String l : labels) m.put(l, m.getOrDefault(l, 0) + 1);
  return m;
 }
 private void adopt(Map<String, Integer> cur) { baseline.clear(); baseline.putAll(cur); }
 private void lower(Map<String, Integer> cur) {
  for (Map.Entry<String, Integer> e : baseline.entrySet()) e.setValue(Math.min(e.getValue(), cur.getOrDefault(e.getKey(), 0)));
 }

 /** generating: stop button seen. settling: screen text changed since previous poll. labels: one entry per candidate button. */
 Decision step(boolean generating, boolean settling, List<String> labels, long now) { return step(generating, settling, labels, now, null); }

 /** lowest: label of the lowest candidate on screen (only used to pick among several right after a resume). */
 Decision step(boolean generating, boolean settling, List<String> labels, long now, String lowest) {
  Map<String, Integer> cur = count(labels);
  settleStreak = settling ? settleStreak + 1 : 0;
  boolean gen = generating || settleStreak >= 3;
  if (!started) {
  if (resumeArmed) { baseline.clear(); sawGen = true; resumeSelect = true; resumeArmed = false; } else adopt(cur);
  started = true; return NOTHING;
 }
  if (awaiting) {
   boolean gone = cur.getOrDefault(awaitLabel, 0) < awaitCount;
   if (gen || gone) {
    awaiting = false; clicks++; sawGen = true; idle = 0; lower(cur);
    if (clicks >= cap) return new Decision(Kind.STOP_CAP, "");
    return NOTHING;
   }
   if (now - awaitSince > CONFIRM_MS) { awaiting = false; return new Decision(Kind.STOP_UNCONFIRMED, awaitLabel); }
   return NOTHING;
  }
  if (gen) { sawGen = true; idle = 0; lower(cur); return NOTHING; }
  if (settling) { idle = 0; if (!sawGen) adopt(cur); return NOTHING; }
  if (!sawGen) { adopt(cur); return NOTHING; }
  if (++idle < 2) return NOTHING;
  String fresh = ""; int extra = 0;
  for (Map.Entry<String, Integer> e : cur.entrySet()) {
   int d = e.getValue() - baseline.getOrDefault(e.getKey(), 0);
   if (d > 0) { extra += d; fresh = e.getKey(); }
  }
  if (extra > 1 && resumeSelect && lowest != null && cur.containsKey(lowest)) { fresh = lowest; extra = 1; }
 if (extra == 0) { sawGen = false; idle = 0; resumeSelect = false; adopt(cur); return NOTHING; }
  if (extra > 1) return new Decision(Kind.STOP_AMBIGUOUS, "");
  if (clicks >= cap) return new Decision(Kind.STOP_CAP, "");
  resumeSelect = false;
 awaiting = true; awaitLabel = fresh; awaitSince = now; awaitCount = cur.get(fresh);
  adopt(cur); sawGen = false; idle = 0;
  return new Decision(Kind.CLICK, fresh);
 }
}
