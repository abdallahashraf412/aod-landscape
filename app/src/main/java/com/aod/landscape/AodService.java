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
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

public class AodService extends Service {
    static final String ACTION_START = "com.aod.landscape.ACTION_START_SERVICE";
    static final String ACTION_STOP = "com.aod.landscape.ACTION_STOP_SERVICE";
    static final String ACTION_CLOSE_AOD = "com.aod.landscape.ACTION_CLOSE_AOD";
    static final String ACTION_STATE_CHANGED = "com.aod.landscape.ACTION_STATE_CHANGED";
    private static final String CHANNEL_SERVICE = "aod_service_channel";
    private static final String CHANNEL_FULLSCREEN = "aod_fullscreen_channel";
    private static final int ID_SERVICE = 1001;
    private static final int ID_TRIGGER = 1002;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Proximity proximity;
    private boolean receiverRegistered;
    private long lastScreenOffTime;

    private final Runnable checkLaunched = () -> {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        EventLog.add(this, "after launch: screen on=" + screenOn + ", clock open=" + Prefs.isAodOpen);
        if (Prefs.isAodOpen && screenOn) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean fullScreen = Build.VERSION.SDK_INT < 34 || (nm != null && nm.canUseFullScreenIntent());
        EventLog.add(this, "clock did not open, using notification (full screen=" + fullScreen + ")");
        showTriggerNotification();
    };
    private final Runnable launchWhenClear = this::checkPocketThenLaunch;
    /** Used when the proximity sensor gives no reading in time. */
    private final Runnable sensorTimeout = () -> {
        proximity.stop();
        launchAod();
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                onScreenOff();
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                cancelPendingLaunch();
                if (Prefs.isAodOpen) cancelTriggerNotification();
            } else if (Intent.ACTION_USER_PRESENT.equals(intent.getAction())) {
                onUnlocked();
            }
        }
    };

    static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, AodService.class).setAction(ACTION_START));
        } catch (RuntimeException ignored) {
            // The system refused a background start; opening the app starts it again.
        }
        broadcast(c, ACTION_STATE_CHANGED);
        AodTileService.requestUpdate(c);
    }

    static void stopAndCloseAod(Context c) {
        broadcast(c, ACTION_CLOSE_AOD);
        c.stopService(new Intent(c, AodService.class));
        broadcast(c, ACTION_STATE_CHANGED);
        AodTileService.requestUpdate(c);
    }

    private static void broadcast(Context c, String action) {
        c.sendBroadcast(new Intent(action).setPackage(c.getPackageName()));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        EventLog.add(this, "service started");
        proximity = new Proximity(this);
        createChannels();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(screenReceiver, f);
        receiverRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            Prefs.setEnabled(this, false);
            broadcast(this, ACTION_CLOSE_AOD);
            broadcast(this, ACTION_STATE_CHANGED);
            AodTileService.requestUpdate(this);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Prefs.isEnabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID_SERVICE, buildServiceNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_SERVICE, buildServiceNotification());
        }
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        EventLog.add(this, "app removed from recents");
        scheduleRestart();
        super.onTaskRemoved(rootIntent);
    }

    /** Ask for a restart shortly after the app is swiped away or the service is destroyed. */
    private void scheduleRestart() {
        if (!Prefs.isEnabled(this)) return;
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(this, 301, new Intent(this, RestartReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 1200, pi);
    }

    @Override
    public void onDestroy() {
        EventLog.add(this, "service destroyed");
        handler.removeCallbacks(checkLaunched);
        scheduleRestart();
        cancelPendingLaunch();
        cancelTriggerNotification();
        if (receiverRegistered) unregisterReceiver(screenReceiver);
        receiverRegistered = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void onScreenOff() {
        EventLog.add(this, "screen off (clock open=" + Prefs.isAodOpen + ")");
        cancelPendingLaunch();
        // The user pressed power while the clock was showing: let the screen stay off.
        if (Prefs.isAodOpen) {
            Prefs.isAodOpen = false;
            broadcast(this, ACTION_CLOSE_AOD);
            return;
        }
        if (!Prefs.isEnabled(this) || !Prefs.isAutoOnScreenOff(this)) return;
        if (Prefs.isChargingOnly(this) && !isCharging()) return;
        long now = System.currentTimeMillis();
        if (now - lastScreenOffTime < 1500) return;
        lastScreenOffTime = now;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aod:launch").acquire(3000);
        handler.postDelayed(launchWhenClear, 450);
    }

    /** Close the clock on unlock, so the next screen-off starts a fresh one. */
    private void onUnlocked() {
        cancelPendingLaunch();
        cancelTriggerNotification();
        Prefs.isAodOpen = false;
        lastScreenOffTime = 0;
        broadcast(this, ACTION_CLOSE_AOD);
    }

    private void cancelPendingLaunch() {
        handler.removeCallbacks(launchWhenClear);
        handler.removeCallbacks(sensorTimeout);
        proximity.stop();
    }

    private void checkPocketThenLaunch() {
        boolean listening = proximity.start(covered -> {
            handler.removeCallbacks(sensorTimeout);
            proximity.stop();
            if (!covered) launchAod();
            else EventLog.add(this, "skipped: proximity sensor covered");
        }, handler);
        if (listening) handler.postDelayed(sensorTimeout, 600);
        else launchAod();
    }

    private boolean isCharging() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return battery != null && battery.getIntExtra("plugged", 0) != 0;
    }

    private void launchAod() {
        if (!Prefs.isEnabled(this)) return;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isInteractive() && Prefs.isAodOpen) return;
        EventLog.add(this, "launching (overlay=" + Settings.canDrawOverlays(this) + ")");
        if (!Settings.canDrawOverlays(this)) {
            showTriggerNotification();
            return;
        }
        wakeScreen();
        try {
            startActivity(new Intent(this, AodActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
        } catch (RuntimeException e) {
            EventLog.add(this, "launch error: " + e.getClass().getSimpleName());
        }
        // Some phones drop a background launch without an error, so check and try another way.
        handler.removeCallbacks(checkLaunched);
        handler.postDelayed(checkLaunched, 1200);
    }

    /** Turn the display on ourselves; some phones ignore the activity's own request. */
    @SuppressWarnings("deprecation")
    private void wakeScreen() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm == null) return;
        try {
            pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "aod:wake").acquire(3000);
        } catch (RuntimeException e) {
            EventLog.add(this, "could not wake screen: " + e.getClass().getSimpleName());
        }
    }

    private void createChannels() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel s = new NotificationChannel(CHANNEL_SERVICE,
                getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW);
        s.setDescription(getString(R.string.notif_channel_desc));
        s.setShowBadge(false);
        s.enableLights(false);
        s.enableVibration(false);
        nm.createNotificationChannel(s);
        NotificationChannel f = new NotificationChannel(CHANNEL_FULLSCREEN,
                getString(R.string.notif_fullscreen_channel_name), NotificationManager.IMPORTANCE_HIGH);
        f.setDescription(getString(R.string.notif_fullscreen_channel_desc));
        f.setSound(null, null);
        f.enableVibration(false);
        f.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(f);
    }

    private PendingIntent aodPendingIntent(int request) {
        Intent i = new Intent(this, AodActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, request, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildServiceNotification() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent main = PendingIntent.getActivity(this, 10, new Intent(this, MainActivity.class), flags);
        PendingIntent stop = PendingIntent.getService(this, 12, new Intent(this, AodService.class).setAction(ACTION_STOP), flags);
        Notification.Action open = new Notification.Action.Builder(null, getString(R.string.action_open_aod), aodPendingIntent(11)).build();
        Notification.Action off = new Notification.Action.Builder(null, getString(R.string.action_turn_off), stop).build();
        return new Notification.Builder(this, CHANNEL_SERVICE)
                .setSmallIcon(R.drawable.ic_tile_aod)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(main)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .addAction(open)
                .addAction(off)
                .build();
    }

    private void showTriggerNotification() {
        PendingIntent pi = aodPendingIntent(200);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.notify(ID_TRIGGER, new Notification.Builder(this, CHANNEL_FULLSCREEN)
                .setSmallIcon(R.drawable.ic_tile_aod)
                .setContentTitle(getString(R.string.app_name))
                .setContentText("Tap to open TD AOD")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .build());
    }

    private void cancelTriggerNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID_TRIGGER);
    }
}
