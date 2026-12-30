package com.aod.landscape;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

public class AodService extends Service {

    private static final String CHANNEL_SERVICE_ID = "aod_service_channel";
    private static final String CHANNEL_FULLSCREEN_ID = "aod_fullscreen_channel";
    private static final int NOTIF_SERVICE_ID = 1001;
    private static final int NOTIF_FULLSCREEN_ID = 1002;

    public static final String ACTION_START = "com.aod.landscape.ACTION_START_SERVICE";
    public static final String ACTION_STOP = "com.aod.landscape.ACTION_STOP_SERVICE";
    public static final String ACTION_OPEN_NOW = "com.aod.landscape.ACTION_OPEN_NOW";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private BroadcastReceiver screenReceiver;
    private boolean receiverRegistered = false;
    private long lastScreenOffTime = 0L;

    private final Runnable launchAodRunnable = this::launchAodOverLockScreen;

    public static void start(Context context) {
        Intent intent = new Intent(context, AodService.class);
        intent.setAction(ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Exception ignored) {
            // Gracefully ignore if OS blocks background FGS start
        }
        context.sendBroadcast(new Intent(Prefs.ACTION_STATE_CHANGED).setPackage(context.getPackageName()));
        AodTileService.requestUpdate(context);
    }

    public static void stopAndCloseAod(Context context) {
        // Close AOD screen immediately if it is currently showing
        Intent closeIntent = new Intent(Prefs.ACTION_CLOSE_AOD);
        closeIntent.setPackage(context.getPackageName());
        context.sendBroadcast(closeIntent);

        // Stop background service
        Intent stopIntent = new Intent(context, AodService.class);
        stopIntent.setAction(ACTION_STOP);
        try {
            context.stopService(stopIntent);
        } catch (Exception ignored) {
        }
        context.sendBroadcast(new Intent(Prefs.ACTION_STATE_CHANGED).setPackage(context.getPackageName()));
        AodTileService.requestUpdate(context);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannels();
        registerScreenReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            Prefs.setEnabled(this, false);
            sendBroadcast(new Intent(Prefs.ACTION_CLOSE_AOD).setPackage(getPackageName()));
            sendBroadcast(new Intent(Prefs.ACTION_STATE_CHANGED).setPackage(getPackageName()));
            AodTileService.requestUpdate(this);
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_OPEN_NOW.equals(action)) {
            promoteToForeground();
            openAodActivityDirect();
            return START_STICKY;
        }

        if (!Prefs.isEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        promoteToForeground();
        return START_STICKY;
    }

    private void promoteToForeground() {
        Notification notification = buildServiceNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIF_SERVICE_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIF_SERVICE_ID, notification);
        }
    }

    private void registerScreenReceiver() {
        if (receiverRegistered) return;
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    onScreenOff();
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    // Cancel fullscreen trigger notification if user woke screen normally
                    cancelFullscreenNotification();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(screenReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void onScreenOff() {
        if (!Prefs.isEnabled(this) || !Prefs.isAutoOnScreenOff(this)) {
            return;
        }
        if (Prefs.isChargingOnly(this) && !isCurrentlyCharging()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastScreenOffTime < 1500L) {
            return;
        }
        lastScreenOffTime = now;

        // Slight delay so the lock animation finishes cleanly before showing landscape AOD
        handler.removeCallbacks(launchAodRunnable);
        handler.postDelayed(launchAodRunnable, 450L);
    }

    private void launchAodOverLockScreen() {
        if (!Prefs.isEnabled(this)) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isInteractive() && Prefs.isAodOpen) {
            return;
        }

        if (Settings.canDrawOverlays(this)) {
            openAodActivityDirect();
        } else {
            // Fallback using full-screen intent notification for Android 10+
            showFullscreenTriggerNotification();
        }
    }

    private void openAodActivityDirect() {
        Intent aodIntent = new Intent(this, AodActivity.class);
        aodIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION
        );
        try {
            startActivity(aodIntent);
        } catch (Exception ignored) {
            showFullscreenTriggerNotification();
        }
    }

    private void showFullscreenTriggerNotification() {
        Intent aodIntent = new Intent(this, AodActivity.class);
        aodIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent fullScreenPi = PendingIntent.getActivity(this, 200, aodIntent, piFlags);

        Notification notif = new Notification.Builder(this, CHANNEL_FULLSCREEN_ID)
                .setSmallIcon(R.drawable.ic_tile_aod)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Tap to open landscape AOD")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setFullScreenIntent(fullScreenPi, true)
                .setContentIntent(fullScreenPi)
                .build();

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIF_FULLSCREEN_ID, notif);
        }
    }

    private void cancelFullscreenNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIF_FULLSCREEN_ID);
        }
    }

    private boolean isCurrentlyCharging() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent status = registerReceiver(null, filter);
        if (status == null) return false;
        int plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        return plugged != 0;
    }

    private Notification buildServiceNotification() {
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        Intent mainIntent = new Intent(this, MainActivity.class);
        PendingIntent contentPi = PendingIntent.getActivity(this, 10, mainIntent, piFlags);

        Intent openIntent = new Intent(this, AodActivity.class);
        openIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );
        PendingIntent openPi = PendingIntent.getActivity(this, 11, openIntent, piFlags);

        Intent stopIntent = new Intent(this, AodService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 12, stopIntent, piFlags);

        Notification.Action openAction = new Notification.Action.Builder(
                null, getString(R.string.action_open_aod), openPi).build();
        Notification.Action stopAction = new Notification.Action.Builder(
                null, getString(R.string.action_turn_off), stopPi).build();

        return new Notification.Builder(this, CHANNEL_SERVICE_ID)
                .setSmallIcon(R.drawable.ic_tile_aod)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(contentPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .addAction(openAction)
                .addAction(stopAction)
                .build();
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_SERVICE_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        serviceChannel.setDescription(getString(R.string.notif_channel_desc));
        serviceChannel.setShowBadge(false);
        serviceChannel.enableLights(false);
        serviceChannel.enableVibration(false);
        nm.createNotificationChannel(serviceChannel);

        NotificationChannel fsChannel = new NotificationChannel(
                CHANNEL_FULLSCREEN_ID,
                getString(R.string.notif_fullscreen_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        fsChannel.setDescription(getString(R.string.notif_fullscreen_channel_desc));
        fsChannel.setSound(null, null);
        fsChannel.enableVibration(false);
        fsChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(fsChannel);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        cancelFullscreenNotification();
        if (receiverRegistered && screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
