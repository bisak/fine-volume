package io.github.bisak.finevolume;

import android.service.notification.NotificationListenerService;

/**
 * Android shows the media sessions of other apps only to an app with notification access.
 * Fine Volume reads no notifications: this service disconnects as soon as Android connects it.
 */
public class SessionAccess extends NotificationListenerService {
    @Override
    public void onListenerConnected() {
        requestUnbind();
    }
}
