package io.github.bisak.finevolume;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;

/**
 * Finds the app that was opened last, for the moment after a restart of the service when no window
 * has come to the front yet. Needs usage access; without it the answer is empty.
 */
final class Front {
    private static final long[] LOOK_BACK_MS = {5 * 60_000L, 60 * 60_000L, 12 * 60 * 60_000L};

    private Front() {
    }

    static String lastOpened(Context context) {
        try {
            UsageStatsManager usage = context.getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            UsageEvents.Event event = new UsageEvents.Event();
            for (long lookBack : LOOK_BACK_MS) {
                UsageEvents events = usage.queryEvents(now - lookBack, now);
                String last = "";
                while (events != null && events.getNextEvent(event)) {
                    if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) last = event.getPackageName();
                }
                if (!last.isEmpty()) return last;
            }
        } catch (RuntimeException noAccess) {
            return "";
        }
        return "";
    }
}
