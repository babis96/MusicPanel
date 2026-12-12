package gr.musicpanel.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * MusicPanel control panel (3.8). Opening the app opens ChatGPT beside it and sets the split to 70% chat / 30% panel.
 * The auto-tap helper starts paused: pick the conversation in ChatGPT, then press "Ενεργοποίηση" here.
 */
public final class MainActivity extends Activity {
    private static final String CHAT_PACKAGE = "com.openai.chatgpt";
    static final String EXTRA_RESTART = "gr.musicpanel.app.extra.RESTART";

    /** Intent that brings the panel back after a crash: it reopens ChatGPT and the split but keeps the helper running. */
    static Intent restartIntent(Context context) {
        return new Intent(context, MainActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .putExtra(EXTRA_RESTART, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    private int bg, surface, ink, muted;
    private TextView ratio, status;
    private Button toggle, accessibility;
    private boolean accessibilityPrompted;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private void palette() {
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        bg = dark ? PanelUx.DARK_BG : PanelUx.LIGHT_BG;
        surface = dark ? PanelUx.DARK_SURFACE : PanelUx.LIGHT_SURFACE;
        ink = dark ? PanelUx.DARK_TEXT : PanelUx.LIGHT_TEXT;
        muted = dark ? PanelUx.DARK_MUTED : PanelUx.LIGHT_MUTED;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    private GradientDrawable shape(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(12));
        return d;
    }

    private TextView label(String value, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private Button button(String value, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(value);
        b.setTextColor(primary ? bg : ink);
        b.setTextSize(14);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        int ripple = primary ? 0x33ffffff : 0x33088888;
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), shape(primary ? ink : surface), null));
        b.setElevation(0);
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void add(LinearLayout parent, View v, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(gap);
        parent.addView(v, lp);
    }

    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private SharedPreferences tapPrefs() { return getSharedPreferences(CompanionTapService.PREFS, MODE_PRIVATE); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        palette();
        CompanionTapConfig.setTargetPackage(this, CHAT_PACKAGE);
        buildUi();
        if (state == null) {
            if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_RESTART, false)) restoreSession();
            else startSession();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && Intent.ACTION_MAIN.equals(intent.getAction())) {
            if (intent.getBooleanExtra(EXTRA_RESTART, false)) restoreSession();
            else startSession();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        handler.removeCallbacks(refresh);
        handler.post(refresh);
        if (!accessibilityPrompted && !CompanionTapConfig.isAccessibilityServiceEnabled(this)) {
            accessibilityPrompted = true;
            showAccessibilityDialog();
        }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        render();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = label("MusicPanel", 17, ink, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        ratio = label("", 12, muted, false);
        ratio.setGravity(Gravity.END);
        header.addView(ratio, new LinearLayout.LayoutParams(-2, -2));
        add(root, header, 0);

        status = label("", 11, muted, false);
        add(root, status, 2);

        toggle = button("", true, this::onToggle);
        add(root, toggle, 6);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button open = button("Άνοιγμα ChatGPT", false, this::startSession);
        Button split = button("Διάταξη 70/30", false, () -> {
            CompanionTapService.requestLayout();
            if (!CompanionTapService.connected) toast("Χρειάζεται η υπηρεσία Προσβασιμότητας.");
        });
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, -2, 1f);
        first.rightMargin = dp(6);
        row.addView(open, first);
        row.addView(split, new LinearLayout.LayoutParams(0, -2, 1f));
        add(root, row, 6);

        accessibility = button("Ενεργοποίηση υπηρεσίας (Προσβασιμότητα)", false,
                () -> startActivity(CompanionTapConfig.accessibilitySettingsIntent()));
        add(root, accessibility, 6);

        Button battery = button("Ρυθμίσεις μπαταρίας (να μην κλείνει)", false,
                () -> startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        add(root, battery, 6);

        setContentView(scroll);
        render();
    }

    /** Fresh start: auto-tap paused, ChatGPT opened beside the panel, split brought to 70/30. */
    private void startSession() {
        CompanionTapConfig.setEnabled(this, false);
        openChat();
        CompanionTapService.requestLayout();
        if (toggle != null) render();
    }

    /** After a crash restart: ChatGPT and the split come back, the helper keeps its state (it was running). */
    private void restoreSession() {
        openChat();
        CompanionTapService.requestLayout();
        if (toggle != null) render();
    }

    private void openChat() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(CHAT_PACKAGE);
        if (intent == null) intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/"));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            toast("Δεν ήταν δυνατό το άνοιγμα του ChatGPT");
        }
    }

    private void onToggle() {
        if (!CompanionTapService.connected) {
            toast("Ενεργοποίησε πρώτα την υπηρεσία στην Προσβασιμότητα.");
            startActivity(CompanionTapConfig.accessibilitySettingsIntent());
            return;
        }
        boolean on = tapPrefs().getBoolean(CompanionTapService.KEY_ENABLED, false);
        CompanionTapConfig.setEnabled(this, !on);
        render();
    }

    private SplitLayout windowLayout() {
        boolean split = isInMultiWindowMode();
        if (!split || android.os.Build.VERSION.SDK_INT < 30) return SplitLayout.measure(split, 0, 0, 0, 0, 0, 0, 0, 0);
        try {
            android.graphics.Rect c = getWindowManager().getCurrentWindowMetrics().getBounds();
            android.graphics.Rect m = getWindowManager().getMaximumWindowMetrics().getBounds();
            return SplitLayout.measure(true, c.left, c.top, c.width(), c.height(), m.left, m.top, m.width(), m.height());
        } catch (RuntimeException e) {
            return SplitLayout.measure(true, 0, 0, 0, 0, 0, 0, 0, 0);
        }
    }

    private void render() {
        if (toggle == null) return;
        boolean connected = CompanionTapService.connected;
        boolean on = tapPrefs().getBoolean(CompanionTapService.KEY_ENABLED, false);
        toggle.setText(on ? "⏸ Παύση αυτόματου πατήματος" : "▶ Ενεργοποίηση αυτόματου πατήματος");
        accessibility.setVisibility(connected ? View.GONE : View.VISIBLE);
        SplitLayout layout = windowLayout();
        ratio.setText(layout.verticalRatio() ? "Panel " + layout.percent + "%" : "");
        StringBuilder sb = new StringBuilder();
        if (!connected) {
            sb.append("Η υπηρεσία Προσβασιμότητας δεν είναι ενεργή.");
        } else {
            sb.append(CompanionTapService.lastStatus.isEmpty() ? "Η υπηρεσία ξεκινά…" : CompanionTapService.lastStatus);
            if (!CompanionTapService.layoutStatus.isEmpty()) sb.append('\n').append(CompanionTapService.layoutStatus);
        }
        if (!CompanionTapService.restartNote.isEmpty()) sb.append('\n').append(CompanionTapService.restartNote);
        long crashAt = tapPrefs().getLong(CompanionTapService.KEY_CRASH_AT, 0);
        if (crashAt > 0 && System.currentTimeMillis() - crashAt < 600000L) {
            sb.append("\nΤελευταίο κρασάρισμα: ").append(tapPrefs().getString(CompanionTapService.KEY_CRASH_MSG, ""));
        }
        status.setText(sb.toString());
    }

    private void showAccessibilityDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Ενεργοποίηση υπηρεσίας")
                .setMessage("Για να πατάει κουμπιά, να κυλάει τη συνομιλία και να ρυθμίζει τη διάταξη 70/30, το MusicPanel χρειάζεται "
                        + "την υπηρεσία Προσβασιμότητας. Αν εμφανίζεται γκρι: Ρυθμίσεις > Εφαρμογές > MusicPanel > ⋮ > "
                        + "Allow restricted settings, και μετά Προσβασιμότητα > MusicPanel. Παρακολουθεί μόνο το ChatGPT.")
                .setPositiveButton("Άνοιγμα ρυθμίσεων", (d, w) -> startActivity(CompanionTapConfig.accessibilitySettingsIntent()))
                .setNegativeButton("Αργότερα", null)
                .show();
    }
}
