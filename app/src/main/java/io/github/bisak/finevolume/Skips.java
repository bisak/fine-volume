package io.github.bisak.finevolume;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.provider.AlarmClock;
import android.provider.MediaStore;

import java.util.HashSet;
import java.util.Set;

final class Skips {
    private static final String[] KEY_USERS = {
            MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
            MediaStore.INTENT_ACTION_VIDEO_CAMERA,
            MediaStore.ACTION_IMAGE_CAPTURE,
            AlarmClock.ACTION_SHOW_ALARMS,
    };

    private static Set<String> defaults;

    private Skips() {
    }

    static synchronized Set<String> defaults(Context context) {
        if (defaults == null) {
            Set<String> found = new HashSet<>();
            for (String action : KEY_USERS) {
                for (ResolveInfo info : context.getPackageManager().queryIntentActivities(new Intent(action), 0)) {
                    found.add(info.activityInfo.packageName);
                }
            }
            defaults = found;
        }
        return defaults;
    }

    static Set<String> of(Context context, SharedPreferences prefs) {
        Set<String> chosen = Prefs.skipped(prefs);
        if (!Prefs.skipDefaults(prefs)) return chosen;
        Set<String> all = new HashSet<>(defaults(context));
        all.addAll(chosen);
        return all;
    }
}
