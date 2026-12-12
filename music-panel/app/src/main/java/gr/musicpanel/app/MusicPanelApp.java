package gr.musicpanel.app;

import android.app.AlarmManager;
import android.app.Application;
import android.app.PendingIntent;
import android.content.SharedPreferences;

/**
 * Application entry: remembers the last crash and, only while the helper is running, schedules the panel to reopen a few
 * seconds after the process dies. A second crash within 30 s does not schedule another restart (no crash loops).
 */
public final class MusicPanelApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                onCrash(error);
            } catch (Throwable ignored) {
                // Never let the bookkeeping hide the original crash.
            }
            if (previous != null) previous.uncaughtException(thread, error);
            else System.exit(2);
        });
    }

    private void onCrash(Throwable error) {
        SharedPreferences p = getSharedPreferences(CompanionTapService.PREFS, MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long last = p.getLong(CompanionTapService.KEY_CRASH_AT, 0);
        String summary = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
        if (summary.length() > 160) summary = summary.substring(0, 160);
        p.edit().putLong(CompanionTapService.KEY_CRASH_AT, now).putString(CompanionTapService.KEY_CRASH_MSG, summary).commit();
        if (!RestartPolicy.restartAfterCrash(p.getBoolean(CompanionTapService.KEY_ENABLED, false), last, now)) return;
        PendingIntent pi = PendingIntent.getActivity(this, 77, MainActivity.restartIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        if (am != null) am.set(AlarmManager.RTC, now + 2500, pi);
    }
}
