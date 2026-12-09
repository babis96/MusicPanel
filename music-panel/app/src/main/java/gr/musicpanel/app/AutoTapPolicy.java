package gr.musicpanel.app;
import java.text.Normalizer;
import java.util.Locale;

/** Pure label/geometry rules for AutoTapService. No Android dependencies, so it is unit-testable on a plain JVM. */
final class AutoTapPolicy {
 private AutoTapPolicy() {}
 // Token prefixes (accents stripped, lower case). A label containing any of these is never tapped.
 private static final String[] DENY_PREFIX = {"send","αποστολ","stop","διακοπ","σταματ","voice","φων","copy","αντιγραφ","share","κοινοποι",
  "delete","διαγραφ","remove","αφαιρ","upgrade","αναβαθμ","buy","αγορ","pay","πληρωμ","subscribe","συνδρομ","settings","ρυθμισ",
  "attach","επισυναψ","microphone","μικροφων","camera","καμερα","logout","αποσυνδ"};
 private static final String[] DENY_PHRASE = {"ask chatgpt","message chatgpt","ρωτα το chatgpt","ρωτα","log out","sign out","new chat","νεα συνομιλ"};

 static String norm(String s) {
  String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
  return n.toLowerCase(Locale.ROOT).trim();
 }
 static boolean denied(String label) {
  String n = norm(label);
  for (String p : DENY_PHRASE) if (n.contains(p)) return true;
  for (String tok : n.split("[^\\p{L}\\p{N}]+")) {
   if (tok.isEmpty()) continue;
   for (String p : DENY_PREFIX) if (tok.startsWith(p)) return true;
  }
  return false;
 }
 /** A short clickable label that means "ChatGPT is generating right now" (the composer's stop button). */
 static boolean stopLabel(String label) {
  String n = norm(label);
  if (n.isEmpty() || n.length() > 40) return false;
  for (String tok : n.split("[^\\p{L}\\p{N}]+")) if (tok.startsWith("stop") || tok.startsWith("διακοπ") || tok.startsWith("σταματ")) return true;
  return false;
 }
 static boolean composerHint(String label) {
  String n = norm(label);
  return !n.isEmpty() && n.length() <= 40 && (n.contains("ask chatgpt") || n.contains("message chatgpt") || n.contains("ρωτα"));
 }
 /** Wide, tall-enough, enabled, visible, clickable button above the composer whose label is not on the deny list. */
 static boolean candidate(String label, int l, int t, int r, int b, boolean clickable, boolean enabled, boolean visible,
                          int screenW, int minH, int maxH, int limitBottom) {
  if (label == null) return false;
  String s = label.trim();
  if (s.length() < 2 || s.length() > 80) return false;
  if (!clickable || !enabled || !visible) return false;
  int w = r - l, h = b - t;
  if (w < screenW / 2 || h < minH || h > maxH) return false;
  if (b > limitBottom) return false;
  return !denied(s);
 }
}
