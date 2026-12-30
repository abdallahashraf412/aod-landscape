package com.aod.landscape;

import android.app.AlarmManager;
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
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

public class AodService extends Service implements SensorEventListener {

    private static final String CHANNEL_SERVICE_ID = "aod_service_channel";
    private static final String CHANNEL_FULLSCREEN_ID = "aod_fullscreen_channel";
    private static final int NOTIF_SERVICE_ID = 1001;
    private static final int NOTIF_FULLSCREEN_ID = 1002;
    private static final long LANDSCAPE_GRACE_WINDOW_MS = 10_000L;
    private static final long RESTART_DELAY_MS = 1_200L;

    public static final String ACTION_START = "com.aod.landscape.ACTION_START_SERVICE";
    public static final String ACTION_STOP = "com.aod.landscape.ACTION_STOP_SERVICE";
    public static final String ACTION_OPEN_NOW = "com.aod.landscape.ACTION_OPEN_NOW";

    private static volatile boolean stoppingIntentionally = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private BroadcastReceiver systemReceiver;
    private boolean receiverRegistered = false;
    private long lastTriggerTime = 0L;

    // One-shot accelerometer landscape check (zero continuous drain)
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private boolean sensorListening = false;
    private int landscapeHitCount = 0;
    private PowerManager.WakeLock checkWakeLock;

    private final Runnable launchAodRunnable = this::checkAndLaunchAod;
    private final Runnable stopSensorRunnable = this::stopOrientationCheck;

    public static void start(Context context) {
        stoppingIntentionally = false;
        Intent intent = new Intent(context, AodService.class);
        intent.setAction(ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Exception ignored) {
            // Gracefully ignore if OS temporarily blocks FGS start
        }
        context.sendBroadcast(new Intent(Prefs.ACTION_STATE_CHANGED).setPackage(context.getPackageName()));
        AodTileService.requestUpdate(context);
    }

    public static void stopAndCloseAod(Context context) {
        stoppingIntentionally = true;
        cancelScheduledRestart(context);

        Intent closeIntent = new Intent(Prefs.ACTION_CLOSE_AOD);
        closeIntent.setPackage(context.getPackageName());
        context.sendBroadcast(closeIntent);

        Intent stopIntent = new Intent(context, AodService.class);
        stopIntent.setAction(ACTION_STOP);
        try {
            context.stopService(stopIntent);
        } catch (Exception ignored) {
        }
        context.sendBroadcast(new Intent(Prefs.ACTION_STATE_CHANGED).setPackage(context.getPackageName()));
        AodTileService.requestUpdate(context);
    }

    private static void scheduleRestart(Context context) {
        if (!Prefs.isEnabled(context) || stoppingIntentionally) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, RestartReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, 301, intent, flags);
        long triggerAt = SystemClock.elapsedRealtime() + RESTART_DELAY_MS;
        try {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi);
        } catch (Exception ignored) {
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi);
        }
    }

    private static void cancelScheduledRestart(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, RestartReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, 301, intent, flags);
        am.cancel(pi);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        stoppingIntentionally = false;
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        createChannels();
        registerSystemReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            stoppingIntentionally = true;
            cancelScheduledRestart(this);
            stopOrientationCheck();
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

        stoppingIntentionally = false;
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

    private void registerSystemReceiver() {
        if (receiverRegistered) return;
        systemReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    onTriggerEvent(450L);
                } else if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                    // Also trigger if phone is placed on charger stand while landscape
                    onTriggerEvent(600L);
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    cancelFullscreenNotification();
                    stopOrientationCheck();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(systemReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void onTriggerEvent(long delayMs) {
        if (!Prefs.isEnabled(this) || !Prefs.isAutoOnScreenOff(this)) {
            return;
        }
        if (Prefs.isChargingOnly(this) && !isCurrentlyCharging()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastTriggerTime < 1500L) {
            return;
        }
        lastTriggerTime = now;

        handler.removeCallbacks(launchAodRunnable);
        handler.postDelayed(launchAodRunnable, delayMs);
    }

    private void checkAndLaunchAod() {
        if (!Prefs.isEnabled(this)) return;
        if (Prefs.isChargingOnly(this) && !isCurrentlyCharging()) return;

        if (!Prefs.isLandscapeOnly(this)) {
            launchAodOverLockScreen();
            return;
        }

        // Landscape-only mode: sample accelerometer briefly (up to 10s dock grace window)
        startOrientationCheck();
    }

    private void startOrientationCheck() {
        if (sensorManager == null || accelerometer == null) {
            // Device lacks accelerometer; fall back to opening normally
            launchAodOverLockScreen();
            return;
        }
        stopOrientationCheck();
        landscapeHitCount = 0;

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            checkWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aodlandscape:orientcheck");
            checkWakeLock.setReferenceCounted(false);
            checkWakeLock.acquire(LANDSCAPE_GRACE_WINDOW_MS + 1000L);
        }

        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        sensorListening = true;
        handler.postDelayed(stopSensorRunnable, LANDSCAPE_GRACE_WINDOW_MS);
    }

    private void stopOrientationCheck() {
        handler.removeCallbacks(stopSensorRunnable);
        if (sensorListening && sensorManager != null) {
            try {
                sensorManager.unregisterListener(this);
            } catch (Exception ignored) {
            }
            sensorListening = false;
        }
        if (checkWakeLock != null && checkWakeLock.isHeld()) {
            try {
                checkWakeLock.release();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        if (!Prefs.isEnabled(this)) {
            stopOrientationCheck();
            return;
        }

        float ax = Math.abs(event.values[0]);
        float ay = Math.abs(event.values[1]);
        // Clearly tilted horizontally (not portrait and not lying flat)
        boolean isLandscape = ax > 4.2f && ax > ay * 1.15f;

        if (isLandscape) {
            landscapeHitCount++;
            if (landscapeHitCount >= 2) {
                stopOrientationCheck();
                launchAodOverLockScreen();
            }
        } else {
            landscapeHitCount = 0;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void launchAodOverLockScreen() {
        if (!Prefs.isEnabled(this)) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isInteractive() && Prefs.isAodOpen) {
            return;
        }

        if (Settings.canDrawOverlays(this)) {
            openAodActivityDirect();
        } else {
            showFullscreenTriggerNotification();
        }
    }

    private void openAodActivityDirect() {
        Intent aodIntent = new Intent(this, AodActivity.class);
        aodIntent.putExtra("from_service", true);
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

        String subtitle = Prefs.isLandscapeOnly(this)
                ? "Running in background · Landscape only"
                : getString(R.string.notif_text);

        return new Notification.Builder(this, CHANNEL_SERVICE_ID)
                .setSmallIcon(R.drawable.ic_tile_aod)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(subtitle)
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
    public void onTaskRemoved(Intent rootIntent) {
        // Keep running in the background even when the user swipes the app away from Recents
        scheduleRestart(this);
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        stopOrientationCheck();
        handler.removeCallbacksAndMessages(null);
        cancelFullscreenNotification();
        if (receiverRegistered && systemReceiver != null) {
            try {
                unregisterReceiver(systemReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        if (Prefs.isEnabled(this) && !stoppingIntentionally) {
            scheduleRestart(this);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
