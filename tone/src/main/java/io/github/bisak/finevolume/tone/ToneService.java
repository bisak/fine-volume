package io.github.bisak.finevolume.tone;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.IBinder;
import android.util.Log;

public class ToneService extends Service {
    private static final String TAG = "FVTone";
    private static final int RATE = 48000;
    private static final double AMPLITUDE = 0.02;

    private AudioTrack track;
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("tone", "Test tone", NotificationManager.IMPORTANCE_LOW));
        Notification notification = new Notification.Builder(this, "tone")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Test tone")
                .build();
        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getBooleanExtra("next_track", false) && session != null) {
            session.setPlaybackState(state(PlaybackState.STATE_PAUSED));
            session.setPlaybackState(state(PlaybackState.STATE_PLAYING));
            return START_NOT_STICKY;
        }
        if (intent != null && intent.hasExtra("set_level")) {
            getSystemService(AudioManager.class).setStreamVolume(
                    AudioManager.STREAM_MUSIC, intent.getIntExtra("set_level", 0), 0);
            return START_NOT_STICKY;
        }
        if (intent != null && intent.hasExtra("mode")) {
            getSystemService(AudioManager.class).setMode(intent.getIntExtra("mode", AudioManager.MODE_NORMAL));
        }
        String usage = intent == null ? null : intent.getStringExtra("usage");
        boolean remote = intent != null && intent.getBooleanExtra("remote", false);
        boolean silent = intent != null && intent.getBooleanExtra("silent", false);
        stop();
        if (!silent) play(usage == null ? "media" : usage);
        open(remote);
        Log.i(TAG, "started usage=" + usage + " remote=" + remote + " silent=" + silent);
        return START_NOT_STICKY;
    }

    private void play(String usage) {
        short[] wave = new short[RATE];
        for (int i = 0; i < wave.length; i++) {
            wave[i] = (short) (Math.sin(2 * Math.PI * 440 * i / RATE) * AMPLITUDE * Short.MAX_VALUE);
        }
        track = new AudioTrack.Builder()
                .setAudioAttributes(attributes(usage))
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(wave.length * 2)
                .build();
        track.write(wave, 0, wave.length);
        track.setLoopPoints(0, wave.length, -1);
        track.play();
    }

    private static AudioAttributes attributes(String usage) {
        AudioAttributes.Builder builder = new AudioAttributes.Builder();
        switch (usage) {
            case "alarm":
                return builder.setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            case "ring":
                return builder.setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            case "voice":
                return builder.setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            case "notification":
                return builder.setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            default:
                return builder.setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        }
    }

    private void open(boolean remote) {
        session = new MediaSession(this, "Tone");
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPause() {
                Log.i(TAG, "pause received");
                if (track != null) track.pause();
                session.setPlaybackState(state(PlaybackState.STATE_PAUSED));
            }

            @Override
            public void onPlay() {
                Log.i(TAG, "play received");
                if (track != null) track.play();
                session.setPlaybackState(state(PlaybackState.STATE_PLAYING));
            }
        });
        if (remote) {
            session.setPlaybackToRemote(new VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 20, 10) {
                @Override
                public void onAdjustVolume(int direction) {
                    Log.i(TAG, "remote volume adjust " + direction);
                }
            });
        }
        session.setPlaybackState(state(PlaybackState.STATE_PLAYING));
        session.setActive(true);
    }

    private void stop() {
        if (session != null) session.release();
        if (track != null) track.release();
        session = null;
        track = null;
    }

    private static PlaybackState state(int state) {
        return new PlaybackState.Builder()
                .setState(state, 0, 1f)
                .setActions(PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY)
                .build();
    }

    @Override
    public void onDestroy() {
        getSystemService(AudioManager.class).setMode(AudioManager.MODE_NORMAL);
        stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
