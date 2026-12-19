package io.github.bisak.finevolume;

import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

/**
 * Moves the media volume and checks afterwards that the phone accepted the change. If it did not,
 * the press is handed to the phone and Fine Volume stays out of the way for a while, so that a
 * volume button never does nothing.
 */
final class Stepper {
    private static final String TAG = "FineVolume";
    private static final long TRUST_MS = 300;
    private static final long CHECK_MS = 250;

    private static volatile long pausedUntil;

    private final Volume volume;
    private final Handler main;
    private final Runnable onRefused;
    private final Runnable check = this::check;

    private int target = -1;
    private long setAt;
    private int pressStart;
    private int checkFrom = -1;
    private int direction;
    private int refusals;

    Stepper(Volume volume, Handler main, Runnable onRefused) {
        this.volume = volume;
        this.main = main;
        this.onRefused = onRefused;
    }

    static long pausedForMs() {
        return Math.max(0, pausedUntil - SystemClock.uptimeMillis());
    }

    boolean ready() {
        return pausedForMs() == 0;
    }

    int level() {
        return target >= 0 && SystemClock.uptimeMillis() - setAt < TRUST_MS ? target : volume.get();
    }

    boolean made(int level) {
        return level == target;
    }

    int beginPress() {
        pressStart = level();
        return pressStart;
    }

    int step(int towards, int ceiling) {
        direction = Integer.signum(towards);
        return moveTo(Rules.target(level(), direction, volume.step(), ceiling));
    }

    void undoPress() {
        if (target < 0) return;
        if (SystemClock.uptimeMillis() - setAt >= TRUST_MS && volume.get() != target) return;
        if (!Rules.undoIsSafe(pressStart, target, volume.systemStep())) return;
        direction = 0;
        moveTo(pressStart);
    }

    private int moveTo(int next) {
        int now = volume.get();
        if (checkFrom < 0) checkFrom = now;
        if (next != now) {
            try {
                volume.set(next);
            } catch (RuntimeException e) {
                Log.w(TAG, "the phone rejected a volume change", e);
            }
        }
        target = next;
        setAt = SystemClock.uptimeMillis();
        main.removeCallbacks(check);
        main.postDelayed(check, CHECK_MS);
        return next;
    }

    private void check() {
        int before = checkFrom;
        checkFrom = -1;
        if (!Rules.refused(before, target, volume.get())) {
            refusals = 0;
            return;
        }
        refusals++;
        long pause = Rules.pauseMs(refusals);
        pausedUntil = SystemClock.uptimeMillis() + pause;
        Log.w(TAG, "the phone did not accept level " + target + "; the phone handles the buttons for " + pause / 1000 + " s");
        target = -1;
        onRefused.run();
        if (direction != 0) volume.phoneStep(direction);
    }
}
