package io.github.bisak.finevolume;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private static final int CONTENT_WIDTH_DP = 640;
    private static final int GUTTER_DP = 16;
    private static final long POLL_MS = 200;
    private static final long COPIED_MS = 2000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> render();
    private final Runnable poll = this::render;

    private SharedPreferences prefs;
    private Volume volume;
    private Sessions sessions;
    private boolean rendering;
    private boolean inPhoneSettings;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Prefs.of(this);
        volume = new Volume(this);
        sessions = new Sessions(this);
        drawBehindSystemBars();
        setContentView(R.layout.main);
        View content = findViewById(R.id.content);
        findViewById(R.id.scroll).setOnApplyWindowInsetsListener((scroll, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int width = getResources().getConfiguration().screenWidthDp;
            int side = dp(Math.max(GUTTER_DP, (width - CONTENT_WIDTH_DP) / 2));
            scroll.setPadding(0, bars.top, 0, 0);
            content.setPadding(side + bars.left, 0, side + bars.right, dp(GUTTER_DP) + bars.bottom);
            return insets;
        });
        text(R.id.version, getString(R.string.version, BuildConfig.VERSION_NAME));

        click(R.id.setup_open, v -> turnOnService());
        click(R.id.battery_allow, v -> requestBatteryExemption());
        toggle(R.id.enabled, Prefs.ENABLED);
        toggle(R.id.screen_off, Prefs.SCREEN_OFF);
        toggle(R.id.skip_defaults, Prefs.SKIP_DEFAULTS);
        click(R.id.step_smaller, v -> changeStep(-1));
        click(R.id.step_larger, v -> changeStep(1));
        click(R.id.background_copy, v -> copyCommand(v, R.string.background_command));
        click(R.id.cast_copy, v -> copyCommand(v, R.string.cast_command));
        click(R.id.skip_choose, v -> chooseApps());
    }

    @SuppressWarnings("deprecation")
    private void drawBehindSystemBars() {
        getWindow().setDecorFitsSystemWindows(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        inPhoneSettings = false;
        prefs.registerOnSharedPreferenceChangeListener(watcher);
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.unregisterOnSharedPreferenceChangeListener(watcher);
        main.removeCallbacks(poll);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (inPhoneSettings || isChangingConfigurations() || isFinishing()) return;
        if (getSystemService(PowerManager.class).isInteractive()) finishAndRemoveTask();
    }

    private void openPhoneSettings(Intent screen) {
        inPhoneSettings = true;
        startActivity(screen);
    }

    private void render() {
        main.removeCallbacks(poll);
        main.postDelayed(poll, POLL_MS);
        boolean supported = volume.supported();
        boolean connected = KeyService.connected();
        show(R.id.state_unsupported, !supported);
        show(R.id.state_setup, supported && !connected);
        show(R.id.ready, supported && connected);
        int max = volume.max();
        if (!supported) {
            text(R.id.unsupported_body, getString(R.string.unsupported_body, max));
            return;
        }
        if (!connected) {
            boolean direct = canTurnOnService();
            text(R.id.setup_body, getString(direct ? R.string.setup_body_direct : R.string.setup_body));
            text(R.id.setup_open, getString(direct ? R.string.setup_turn_on : R.string.setup_open));
            show(R.id.setup_restricted, !direct);
            return;
        }
        show(R.id.notice_battery, !getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()));

        boolean enabled = Prefs.enabled(prefs);
        int step = volume.step();
        int systemStep = volume.systemStep();
        check(R.id.enabled, enabled);
        findViewById(R.id.hero).setActivated(enabled && step < systemStep);
        if (!enabled) {
            text(R.id.status, getString(R.string.status_off, systemStep, max));
        } else if (Stepper.pausedForMs() > 0) {
            text(R.id.status, getString(R.string.status_paused));
        } else if (step < systemStep) {
            text(R.id.status, getString(R.string.status_on, step, max, systemStep));
        } else {
            text(R.id.status, getString(R.string.status_same, step, max));
        }
        text(R.id.level, getString(R.string.level_value, volume.get(), max));
        text(R.id.step, String.valueOf(step));
        int presses = (max + step - 1) / step;
        text(R.id.step_presses, getResources().getQuantityString(R.plurals.step_presses, presses, presses));
        findViewById(R.id.step_smaller).setEnabled(step > 1);
        findViewById(R.id.step_larger).setEnabled(step < systemStep);

        boolean screenOff = Prefs.screenOff(prefs);
        check(R.id.screen_off, screenOff);
        show(R.id.notice_background, enabled && screenOff && !volume.allowedInBackground());
        boolean seesCasting = sessions.visible();
        text(R.id.cast_body, getString(seesCasting ? R.string.cast_on : R.string.cast_off));
        show(R.id.cast_setup, !seesCasting);

        check(R.id.skip_defaults, Prefs.skipDefaults(prefs));
        int skipped = Prefs.skipped(prefs).size();
        text(R.id.skip_summary, skipped == 0 ? getString(R.string.skip_none)
                : getResources().getQuantityString(R.plurals.skip_count, skipped, skipped));
    }

    private boolean canTurnOnService() {
        return checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    private void turnOnService() {
        if (!canTurnOnService()) {
            openPhoneSettings(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        ContentResolver settings = getContentResolver();
        String service = new ComponentName(this, KeyService.class).flattenToString();
        String on = Settings.Secure.getString(settings, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null || on.isEmpty()) {
            on = service;
        } else if (!(":" + on + ":").contains(":" + service + ":")) {
            on = on + ":" + service;
        }
        Settings.Secure.putString(settings, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, on);
        Settings.Secure.putInt(settings, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
    }

    private void requestBatteryExemption() {
        try {
            openPhoneSettings(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException e) {
            openPhoneSettings(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void changeStep(int by) {
        int step = Math.max(1, Math.min(volume.step() + by, volume.systemStep()));
        prefs.edit().putInt(Prefs.STEP, step).apply();
    }

    private void chooseApps() {
        PackageManager packages = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        TreeMap<String, String> byLabel = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo info : packages.queryIntentActivities(launcher, 0)) {
            String name = info.activityInfo.packageName;
            if (!name.equals(getPackageName())) byLabel.put(info.loadLabel(packages) + "\u0000" + name, name);
        }
        List<String> names = new ArrayList<>(byLabel.values());
        String[] labels = new String[names.size()];
        boolean[] checked = new boolean[names.size()];
        Set<String> chosen = new HashSet<>(Prefs.skipped(prefs));
        int i = 0;
        for (String key : byLabel.keySet()) {
            labels[i] = key.substring(0, key.indexOf('\u0000'));
            checked[i] = chosen.contains(names.get(i));
            i++;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.skip_title)
                .setMultiChoiceItems(labels, checked, (dialog, which, on) -> {
                    if (on) chosen.add(names.get(which));
                    else chosen.remove(names.get(which));
                })
                .setPositiveButton(R.string.skip_done, (dialog, which) -> {
                    chosen.retainAll(names);
                    prefs.edit().putStringSet(Prefs.SKIPPED, chosen).apply();
                })
                .show();
    }

    private void copyCommand(View button, int command) {
        getSystemService(ClipboardManager.class).setPrimaryClip(
                ClipData.newPlainText(getString(R.string.app_name), getString(command)));
        ((Button) button).setText(R.string.copied);
        main.postDelayed(() -> ((Button) button).setText(R.string.copy), COPIED_MS);
    }

    private void toggle(int id, String key) {
        this.<Switch>findViewById(id).setOnCheckedChangeListener((v, checked) -> {
            if (!rendering) prefs.edit().putBoolean(key, checked).apply();
        });
    }

    private void click(int id, View.OnClickListener listener) {
        findViewById(id).setOnClickListener(listener);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void check(int id, boolean checked) {
        rendering = true;
        this.<Switch>findViewById(id).setChecked(checked);
        rendering = false;
    }

    private void text(int id, CharSequence value) {
        TextView view = findViewById(id);
        if (!value.toString().contentEquals(view.getText())) view.setText(value);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
