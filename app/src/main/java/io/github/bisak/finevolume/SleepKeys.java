package io.github.bisak.finevolume;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

/**
 * Takes the volume buttons while the screen is off. Android sends them to the media session that
 * ranks first, and a session with remote playback gets each press as a call instead of a level change.
 */
final class SleepKeys {
    private static final String TAG = "FineVolume";
    private static final long RAISE_WINDOW_MS = 10_000;
    private static final int RAISES_PER_WINDOW = 6;

    private final Context context;
    private final Volume volume;
    private final Stepper stepper;
    private final Handler main;

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            if (intent.getIntExtra(Volume.CHANGED_STREAM, -1) == AudioManager.STREAM_MUSIC) onLevelChanged();
        }
    };

    private MediaSession session;
    private VolumeProvider provider;
    private long raiseWindowStart;
    private int raises;

    SleepKeys(Context context, Volume volume, Stepper stepper, Handler main) {
        this.context = context;
        this.volume = volume;
        this.stepper = stepper;
        this.main = main;
    }

    boolean armed() {
        return session != null;
    }

    void arm() {
        if (session != null) return;
        int level = volume.get();
        provider = new VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, volume.max(), level) {
            @Override
            public void onAdjustVolume(int direction) {
                onPress(direction);
            }
        };
        session = new MediaSession(context, TAG);
        session.setCallback(new MediaSession.Callback() {
        }, main);
        session.setPlaybackToRemote(provider);
        session.setPlaybackState(state(PlaybackState.STATE_PLAYING));
        session.setActive(true);
        context.registerReceiver(changes, new IntentFilter(Volume.CHANGED), Context.RECEIVER_NOT_EXPORTED);
        Log.i(TAG, "screen-off buttons taken at level " + level);
    }

    void disarm() {
        if (session == null) return;
        MediaSession ended = session;
        session = null;
        provider = null;
        try {
            context.unregisterReceiver(changes);
        } finally {
            ended.release();
            Log.i(TAG, "screen-off buttons released");
        }
    }

    void raise() {
        if (session == null) return;
        long now = SystemClock.uptimeMillis();
        if (now - raiseWindowStart > RAISE_WINDOW_MS) {
            raiseWindowStart = now;
            raises = 0;
        }
        if (++raises > RAISES_PER_WINDOW) return;
        session.setPlaybackState(state(PlaybackState.STATE_PAUSED));
        session.setPlaybackState(state(PlaybackState.STATE_PLAYING));
    }

    private void onPress(int direction) {
        if (session == null || direction == AudioManager.ADJUST_SAME) return;
        try {
            if (direction != AudioManager.ADJUST_RAISE && direction != AudioManager.ADJUST_LOWER
                    || !stepper.ready() || !volume.keysMeanMedia()) {
                disarm();
                volume.phoneDecides(direction);
                return;
            }
            stepper.beginPress();
            provider.setCurrentVolume(stepper.step(direction, volume.max()));
        } catch (RuntimeException e) {
            Log.w(TAG, "screen-off press left to the phone", e);
            disarm();
        }
    }

    private void onLevelChanged() {
        if (session == null) return;
        int level = volume.get();
        provider.setCurrentVolume(level);
        if (!stepper.made(level)) raise();
    }

    private static PlaybackState state(int state) {
        return new PlaybackState.Builder()
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build();
    }
}
