package io.github.bisak.finevolume;

import android.content.ComponentName;
import android.content.Context;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.Settings;

final class Sessions {
    private static final String LISTENERS = "enabled_notification_listeners";

    private final Context context;
    private final MediaSessionManager manager;
    private final ComponentName access;

    Sessions(Context context) {
        this.context = context.getApplicationContext();
        manager = this.context.getSystemService(MediaSessionManager.class);
        access = new ComponentName(this.context, SessionAccess.class);
    }

    boolean visible() {
        String enabled = Settings.Secure.getString(context.getContentResolver(), LISTENERS);
        return enabled != null && (":" + enabled + ":").contains(":" + access.flattenToString() + ":");
    }

    boolean buttonsBelongToCast() {
        if (!visible()) return false;
        try {
            for (MediaController controller : manager.getActiveSessions(access)) {
                if (context.getPackageName().equals(controller.getPackageName())) continue;
                PlaybackState state = controller.getPlaybackState();
                if (state == null || !state.isActive()) continue;
                MediaController.PlaybackInfo info = controller.getPlaybackInfo();
                return info != null && info.getPlaybackType() == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE;
            }
        } catch (SecurityException accessWasRemoved) {
            return false;
        }
        return false;
    }
}
