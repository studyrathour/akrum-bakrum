package org.a18pc.shell;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Streams live notifications and active MediaSession controls to the desktop bars,
 * Notifications popup, and Control Center media card.
 */
public final class PcNotificationListenerService extends NotificationListenerService {
    public static final String ACTION_NOTIFICATIONS_UPDATED = "org.a18pc.shell.ACTION_NOTIFICATIONS_UPDATED";
    private static PcNotificationListenerService sInstance;

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        sInstance = this;
        broadcastUpdate();
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (sInstance == this) sInstance = null;
        broadcastUpdate();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        broadcastUpdate();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        broadcastUpdate();
    }

    private void broadcastUpdate() {
        Intent i = new Intent(ACTION_NOTIFICATIONS_UPDATED);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    public static boolean isConnected() {
        return sInstance != null;
    }

    public static List<StatusBarNotification> getActive() {
        PcNotificationListenerService svc = sInstance;
        if (svc == null) return Collections.emptyList();
        try {
            StatusBarNotification[] arr = svc.getActiveNotifications();
            if (arr == null) return Collections.emptyList();
            List<StatusBarNotification> out = new ArrayList<>();
            for (StatusBarNotification s : arr) {
                if (!svc.getPackageName().equals(s.getPackageName())) {
                    out.add(s);
                }
            }
            return out;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    public static void dismiss(String key) {
        PcNotificationListenerService svc = sInstance;
        if (svc == null || key == null) return;
        try { svc.cancelNotification(key); } catch (Throwable ignored) {}
    }

    public static void clearAll() {
        PcNotificationListenerService svc = sInstance;
        if (svc == null) return;
        try { svc.cancelAllNotifications(); } catch (Throwable ignored) {}
    }

    public static MediaController getActiveMediaController() {
        PcNotificationListenerService svc = sInstance;
        if (svc == null) return null;
        try {
            MediaSessionManager msm = (MediaSessionManager) svc.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return null;
            List<MediaController> list = msm.getActiveSessions(
                    new ComponentName(svc, PcNotificationListenerService.class));
            return (list != null && !list.isEmpty()) ? list.get(0) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
