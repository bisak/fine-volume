package io.github.bisak.finevolume;

import android.media.AudioAttributes;

import java.util.Locale;

final class Rules {
    static final int HOLD_RISE_SHARE = 4;

    private static final long[] PAUSES_MS = {15_000, 60_000, 300_000};
    private static final String[] SHORTCUT_WINDOWS = {"screenshot", "globalaction", "shutdown", "powermenu"};

    private Rules() {
    }

    static int target(int level, int direction, int step, int ceiling) {
        int moved = level + Integer.signum(direction) * step;
        return Math.max(0, Math.min(moved, Math.max(level, ceiling)));
    }

    static int holdCeiling(int start, int max) {
        return Math.min(max, start + Math.max(1, max / HOLD_RISE_SHARE));
    }

    static boolean refused(int before, int target, int now) {
        return target != before && now == before;
    }

    /**
     * An undo answers a signal that can be wrong, such as a picture that another app saved. It may
     * always lower the volume, but it may raise it only by what one press of the phone itself moves.
     */
    static boolean undoIsSafe(int before, int now, int phoneStep) {
        return before - now <= phoneStep;
    }

    static long pauseMs(int refusals) {
        return PAUSES_MS[Math.max(0, Math.min(refusals, PAUSES_MS.length) - 1)];
    }

    static boolean belongsToOtherSound(int usage) {
        return usage == AudioAttributes.USAGE_ALARM
                || usage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                || usage == AudioAttributes.USAGE_VOICE_COMMUNICATION
                || usage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
                || usage == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY;
    }

    static boolean shortcutWindow(CharSequence packageName, CharSequence className) {
        String name = (packageName + " " + className).toLowerCase(Locale.ROOT);
        for (String part : SHORTCUT_WINDOWS) {
            if (name.contains(part)) return true;
        }
        return false;
    }
}
