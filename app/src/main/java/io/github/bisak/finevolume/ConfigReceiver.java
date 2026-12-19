package io.github.bisak.finevolume;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.Arrays;
import java.util.HashSet;

public class ConfigReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences.Editor edit = Prefs.of(context).edit();
        if (intent.hasExtra("enabled")) edit.putBoolean(Prefs.ENABLED, intent.getBooleanExtra("enabled", true));
        if (intent.hasExtra("screen_off")) edit.putBoolean(Prefs.SCREEN_OFF, intent.getBooleanExtra("screen_off", true));
        if (intent.hasExtra("step")) edit.putInt(Prefs.STEP, Math.max(1, intent.getIntExtra("step", Prefs.DEFAULT_STEP)));
        if (intent.hasExtra("system_step")) edit.putInt(Prefs.SYSTEM_STEP, Math.max(0, intent.getIntExtra("system_step", 0)));
        if (intent.hasExtra("skip_defaults")) edit.putBoolean(Prefs.SKIP_DEFAULTS, intent.getBooleanExtra("skip_defaults", true));
        String skipped = intent.getStringExtra("skipped");
        if (skipped != null) {
            HashSet<String> packages = new HashSet<>(Arrays.asList(TextUtils.split(skipped, ",")));
            packages.remove("");
            edit.putStringSet(Prefs.SKIPPED, packages);
        }
        edit.apply();
        Volume volume = new Volume(context);
        setResultData("enabled=" + Prefs.enabled(Prefs.of(context))
                + " step=" + volume.step()
                + " system_step=" + volume.systemStep()
                + " level=" + volume.get() + "/" + volume.max()
                + " service=" + KeyService.connected()
                + " protected=" + KeyService.shielded()
                + " background_allowed=" + volume.allowedInBackground()
                + " sees_casting=" + new Sessions(context).visible()
                + " paused_s=" + Stepper.pausedForMs() / 1000);
    }
}
