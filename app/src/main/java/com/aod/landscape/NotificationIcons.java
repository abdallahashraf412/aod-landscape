package com.aod.landscape;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Tells the clock which apps have notifications waiting. Only app names are used, never content. */
public class NotificationIcons extends NotificationListenerService {
    private static NotificationIcons connected;
    static Runnable onChange;

    @Override
    public void onListenerConnected() {
        connected = this;
        changed();
    }

    @Override
    public void onListenerDisconnected() {
        connected = null;
        changed();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        changed();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n) {
        changed();
    }

    private static void changed() {
        if (onChange != null) onChange.run();
    }

    static List<String> waitingApps() {
        Set<String> apps = new LinkedHashSet<>();
        if (connected != null) {
            try {
                for (StatusBarNotification n : connected.getActiveNotifications()) {
                    boolean ongoing = (n.getNotification().flags & Notification.FLAG_ONGOING_EVENT) != 0;
                    if (!ongoing && !n.getPackageName().equals(connected.getPackageName())) {
                        apps.add(n.getPackageName());
                    }
                }
            } catch (RuntimeException ignored) {
                // The system can drop the connection while we ask.
            }
        }
        return new ArrayList<>(apps);
    }
}
