package gr.musicpanel.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.text.TextUtils;

/** Small integration helper for the existing panel's enable switch. */
public final class CompanionTapConfig {
    private CompanionTapConfig() { }

    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(CompanionTapService.PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(CompanionTapService.KEY_ENABLED, enabled).apply();
    }

    public static void setCap(Context context, int maxTaps) {
        context.getSharedPreferences(CompanionTapService.PREFS, Context.MODE_PRIVATE)
                .edit().putInt(CompanionTapService.KEY_CAP, Math.max(1, maxTaps)).apply();
    }

    public static void setTargetPackage(Context context, String packageName) {
        context.getSharedPreferences(CompanionTapService.PREFS, Context.MODE_PRIVATE)
                .edit().putString(CompanionTapService.KEY_TARGET_PACKAGE, packageName).apply();
    }

    public static boolean isAccessibilityServiceEnabled(Context context) {
        if (CompanionTapService.connected) return true; // the running service is the best proof
        String enabledServices = Settings.Secure.getString(
                context.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabledServices)) return false;
        String expected = new ComponentName(context, CompanionTapService.class).flattenToString();
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabledServices);
        while (splitter.hasNext()) {
            String entry = splitter.next();
            if (expected.equalsIgnoreCase(entry)) return true;
            ComponentName parsed = ComponentName.unflattenFromString(entry); // short form: pkg/.Class
            if (parsed != null && parsed.equals(new ComponentName(context, CompanionTapService.class))) return true;
        }
        return false;
    }

    public static Intent accessibilitySettingsIntent() {
        return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
    }
}
