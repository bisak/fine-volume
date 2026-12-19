package io.github.bisak.finevolume;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Collection;
import java.util.List;

public class KeyService extends AccessibilityService {
    private static final String TAG = "FineVolume";
    private static final String SYSTEM_UI = "com.android.systemui";
    private static final long SETTLE_MS = 250;
    private static final long SILENCE_MS = 5000;
    private static final long HOLD_DELAY_MS = 400;
    private static final long HOLD_REPEAT_MS = 50;
    private static final long HOLD_LIMIT_MS = 10000;
    private static final long SHORTCUT_MS = 3000;

    private static volatile boolean connected;
    private static volatile boolean shielded;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable settle = this::onPlayersSettled;
    private final Runnable release = this::releaseIfSilent;
    private final Runnable repeat = this::repeatHeld;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            onScreenChanged();
        }
    };
    private final BroadcastReceiver dialogs = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String reason = intent.getStringExtra("reason");
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "system dialogs closed, reason " + reason);
            if (reason != null && Rules.shortcutWindow(reason, "")) undoShortcutPress();
        }
    };
    private final ContentObserver images = new ContentObserver(main) {
        @Override
        public void onChange(boolean selfChange, Collection<Uri> uris, int flags) {
            if ((flags & ContentResolver.NOTIFY_INSERT) == 0) return;
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "picture saved");
            if (lastPressed == KeyEvent.KEYCODE_VOLUME_DOWN) undoShortcutPress();
        }
    };
    private final Runnable forgetPress = () -> watchShortcuts(false);
    private final SharedPreferences.OnSharedPreferenceChangeListener watcher = (p, key) -> onScreenChanged();
    private final AudioManager.OnModeChangedListener calls = mode -> refresh();
    private final AudioManager.AudioPlaybackCallback players = new AudioManager.AudioPlaybackCallback() {
        @Override
        public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
            main.removeCallbacks(settle);
            main.postDelayed(settle, SETTLE_MS);
        }
    };

    private SharedPreferences prefs;
    private PowerManager power;
    private KeyguardManager keyguard;
    private AudioManager audio;
    private Volume volume;
    private Stepper stepper;
    private Sessions sessions;
    private SleepKeys sleep;
    private boolean watchingSound;
    private boolean watchingShortcuts;
    private String front = "";
    private long frontSince;
    private long screenOffAt;
    private int held;
    private int ceiling;
    private boolean upIsOurs;
    private boolean downIsOurs;
    private long pressedAt;
    private long shortcutUntil;
    private int lastPressed;

    static boolean connected() {
        return connected;
    }

    static boolean shielded() {
        return shielded;
    }

    @Override
    protected void onServiceConnected() {
        prefs = Prefs.of(this);
        power = getSystemService(PowerManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        audio = getSystemService(AudioManager.class);
        volume = new Volume(this);
        stepper = new Stepper(volume, main, this::onRefused);
        sleep = new SleepKeys(this, volume, stepper, main);
        sessions = new Sessions(this);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED);
        prefs.registerOnSharedPreferenceChangeListener(watcher);
        front = Front.lastOpened(this);
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "started, front " + front);
        connected = true;
        shielded = Shield.raise(this);
        onScreenChanged();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (connected) {
            connected = false;
            main.removeCallbacksAndMessages(null);
            unregisterReceiver(screen);
            prefs.unregisterOnSharedPreferenceChangeListener(watcher);
            watchSound(false);
            watchShortcuts(false);
            sleep.disarm();
            Shield.lower(this);
            shielded = false;
        }
        return super.onUnbind(intent);
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        try {
            boolean taken = event.getAction() == KeyEvent.ACTION_DOWN
                    ? onDown(code, event.getRepeatCount() > 0)
                    : onUp(code);
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, "key " + code + " action " + event.getAction() + " taken " + taken + " front " + front);
            }
            return taken;
        } catch (RuntimeException e) {
            Log.w(TAG, "volume button left to the phone", e);
            letGo();
            upIsOurs = false;
            downIsOurs = false;
            return false;
        }
    }

    private boolean onDown(int code, boolean repeated) {
        if (repeated) return ours(code);
        if (held != 0 && held != code) {
            letGo();
            stepper.undoPress();
            setOurs(code, true);
            return true;
        }
        letGo();
        if (!takesKeys()) {
            setOurs(code, false);
            return false;
        }
        held = code;
        setOurs(code, true);
        lastPressed = code;
        pressedAt = SystemClock.uptimeMillis();
        watchShortcuts(true);
        ceiling = Rules.holdCeiling(stepper.beginPress(), volume.max());
        stepHeld();
        main.postDelayed(repeat, HOLD_DELAY_MS);
        return true;
    }

    private boolean onUp(int code) {
        if (held == code) letGo();
        boolean ours = ours(code);
        setOurs(code, false);
        if (ours && watchingShortcuts) watchShortcuts(true);
        return ours;
    }

    private boolean ours(int code) {
        return code == KeyEvent.KEYCODE_VOLUME_UP ? upIsOurs : downIsOurs;
    }

    private void setOurs(int code, boolean ours) {
        if (code == KeyEvent.KEYCODE_VOLUME_UP) upIsOurs = ours;
        else downIsOurs = ours;
    }

    private void stepHeld() {
        stepper.step(held == KeyEvent.KEYCODE_VOLUME_UP ? 1 : -1, ceiling);
        volume.showPanel();
    }

    private void repeatHeld() {
        if (held == 0) return;
        if (!power.isInteractive() || !volume.calm() || SystemClock.uptimeMillis() - pressedAt > HOLD_LIMIT_MS) {
            letGo();
            return;
        }
        stepHeld();
        main.postDelayed(repeat, HOLD_REPEAT_MS);
    }

    private void letGo() {
        held = 0;
        main.removeCallbacks(repeat);
    }

    private void onRefused() {
        letGo();
        sleep.disarm();
        main.postDelayed(this::refresh, Stepper.pausedForMs() + SETTLE_MS);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence source = event.getPackageName();
        if (source == null) return;
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "window " + source + " " + event.getClassName());
        if (Rules.shortcutWindow(source, String.valueOf(event.getClassName()))) undoShortcutPress();
        if (!SYSTEM_UI.contentEquals(source)) {
            front = source.toString();
            frontSince = SystemClock.uptimeMillis();
        }
    }

    private void undoShortcutPress() {
        if (SystemClock.uptimeMillis() >= shortcutUntil) return;
        Log.i(TAG, "button shortcut seen, press undone");
        shortcutUntil = 0;
        watchShortcuts(false);
        letGo();
        stepper.undoPress();
    }

    @SuppressWarnings("deprecation")
    private void watchShortcuts(boolean watch) {
        main.removeCallbacks(forgetPress);
        if (watch) {
            shortcutUntil = SystemClock.uptimeMillis() + SHORTCUT_MS;
            main.postDelayed(forgetPress, SHORTCUT_MS);
        }
        if (watch == watchingShortcuts) return;
        watchingShortcuts = watch;
        if (watch) {
            registerReceiver(dialogs, new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS), Context.RECEIVER_NOT_EXPORTED);
            try {
                getContentResolver().registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, images);
            } catch (RuntimeException noPictures) {
                Log.w(TAG, "cannot watch for screenshots", noPictures);
            }
        } else {
            unregisterReceiver(dialogs);
            getContentResolver().unregisterContentObserver(images);
        }
    }

    private boolean frontKeepsItsButtons() {
        if (!Skips.of(this, prefs).contains(front)) return false;
        return frontSince > screenOffAt || !keyguard.isKeyguardLocked();
    }

    @Override
    public void onInterrupt() {
    }

    private boolean wanted() {
        return Prefs.enabled(prefs) && volume.finer();
    }

    private boolean takesKeys() {
        return wanted() && stepper.ready() && !frontKeepsItsButtons()
                && volume.keysMeanMedia() && !sessions.buttonsBelongToCast();
    }

    private void onScreenChanged() {
        boolean screenOff = !power.isInteractive();
        if (screenOff) {
            letGo();
            upIsOurs = false;
            downIsOurs = false;
            screenOffAt = SystemClock.uptimeMillis();
        }
        watchSound(screenOff && wanted() && Prefs.screenOff(prefs) && volume.allowedInBackground());
        refresh();
    }

    private void watchSound(boolean watch) {
        if (watch == watchingSound) return;
        watchingSound = watch;
        if (watch) {
            audio.addOnModeChangedListener(getMainExecutor(), calls);
            audio.registerAudioPlaybackCallback(players, main);
        } else {
            main.removeCallbacks(settle);
            audio.removeOnModeChangedListener(calls);
            audio.unregisterAudioPlaybackCallback(players);
        }
    }

    private void onPlayersSettled() {
        refresh();
        sleep.raise();
    }

    private void refresh() {
        main.removeCallbacks(release);
        boolean asleep = watchingSound && !power.isInteractive() && stepper.ready() && volume.keysMeanMedia();
        try {
            if (!asleep) {
                sleep.disarm();
            } else if (volume.playing()) {
                sleep.arm();
            } else if (sleep.armed()) {
                main.postDelayed(release, SILENCE_MS);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "screen-off buttons left to the phone", e);
        }
    }

    private void releaseIfSilent() {
        if (!volume.playing()) sleep.disarm();
    }
}
