package io.github.bisak.finevolume;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.util.Log;

final class Shield {
    private static final String TAG = "FineVolume";
    private static final String CHANNEL = "running";
    private static final int ID = 1;

    private Shield() {
    }

    static boolean raise(Service service) {
        try {
            NotificationManager manager = service.getSystemService(NotificationManager.class);
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, service.getString(R.string.shield_channel), NotificationManager.IMPORTANCE_MIN);
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
            PendingIntent open = PendingIntent.getActivity(
                    service, 0, new Intent(service, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            Notification notice = new Notification.Builder(service, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle(service.getString(R.string.shield_title))
                    .setContentIntent(open)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                service.startForeground(ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                service.startForeground(ID, notice);
            }
            return true;
        } catch (RuntimeException refused) {
            Log.i(TAG, "the phone did not let the service run in the foreground: " + refused);
            return false;
        }
    }

    static void lower(Service service) {
        try {
            service.stopForeground(Service.STOP_FOREGROUND_REMOVE);
        } catch (RuntimeException ignored) {
            Log.i(TAG, "foreground state was already gone");
        }
    }
}
