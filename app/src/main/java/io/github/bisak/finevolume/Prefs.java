package io.github.bisak.finevolume;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.Set;

final class Prefs {
    static final String ENABLED = "enabled";
    static final String STEP = "step";
    static final String SCREEN_OFF = "screen_off";
    static final String SKIPPED = "skipped";
    static final String SKIP_DEFAULTS = "skip_defaults";
    static final String SYSTEM_STEP = "system_step";

    static final int DEFAULT_STEP = 2;

    private Prefs() {
    }

    static SharedPreferences of(Context context) {
        return context.getSharedPreferences("prefs", Context.MODE_PRIVATE);
    }

    static boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean(ENABLED, true);
    }

    static boolean screenOff(SharedPreferences prefs) {
        return prefs.getBoolean(SCREEN_OFF, true);
    }

    static int step(SharedPreferences prefs, int systemStep) {
        return Math.max(1, Math.min(prefs.getInt(STEP, DEFAULT_STEP), systemStep));
    }

    static boolean skipDefaults(SharedPreferences prefs) {
        return prefs.getBoolean(SKIP_DEFAULTS, true);
    }

    static Set<String> skipped(SharedPreferences prefs) {
        return prefs.getStringSet(SKIPPED, Collections.emptySet());
    }
}
