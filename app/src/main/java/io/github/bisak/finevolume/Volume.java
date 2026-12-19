package io.github.bisak.finevolume;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.MediaRouter;
import android.os.Process;

final class Volume {
    static final String CHANGED = "android.media.VOLUME_CHANGED_ACTION";
    static final String CHANGED_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";

    private static final int STEPLESS_ABOVE = 100;
    private static final int STEPLESS_KEY_STEP = 10;
    private static final String[] BACKGROUND_OPS = {"android:control_audio_partial", "android:control_audio"};

    private final Context context;
    private final SharedPreferences prefs;
    private final AudioManager audio;
    private final MediaRouter.RouteInfo route;

    Volume(Context context) {
        this.context = context.getApplicationContext();
        prefs = Prefs.of(this.context);
        audio = this.context.getSystemService(AudioManager.class);
        route = this.context.getSystemService(MediaRouter.class).getDefaultRoute();
    }

    int max() {
        return audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    }

    int get() {
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC);
    }

    void set(int level) {
        route.requestSetVolume(level);
    }

    int systemStep() {
        int forced = prefs.getInt(Prefs.SYSTEM_STEP, 0);
        if (forced > 0) return forced;
        return max() > STEPLESS_ABOVE ? STEPLESS_KEY_STEP : 1;
    }

    int step() {
        return Prefs.step(prefs, systemStep());
    }

    boolean finer() {
        return step() < systemStep();
    }

    boolean supported() {
        return systemStep() > 1;
    }

    boolean calm() {
        return audio.getMode() == AudioManager.MODE_NORMAL;
    }

    boolean playing() {
        return audio.isMusicActive();
    }

    boolean keysMeanMedia() {
        if (!calm()) return false;
        for (AudioPlaybackConfiguration player : audio.getActivePlaybackConfigurations()) {
            if (Rules.belongsToOtherSound(player.getAudioAttributes().getUsage())) return false;
        }
        return true;
    }

    void showPanel() {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI);
    }

    void phoneStep(int direction) {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
    }

    void phoneDecides(int direction) {
        audio.adjustSuggestedStreamVolume(direction, AudioManager.USE_DEFAULT_STREAM_TYPE, 0);
    }

    @SuppressWarnings("deprecation")
    boolean allowedInBackground() {
        AppOpsManager ops = context.getSystemService(AppOpsManager.class);
        for (String op : BACKGROUND_OPS) {
            try {
                int mode = ops.unsafeCheckOpRawNoThrow(op, Process.myUid(), context.getPackageName());
                if (mode != AppOpsManager.MODE_ALLOWED) return false;
            } catch (IllegalArgumentException unknownOnThisAndroid) {
                return true;
            }
        }
        return true;
    }
}
