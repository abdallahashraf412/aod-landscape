package com.aod.landscape;

import android.app.Activity;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.app.KeyguardManager;
import android.content.pm.PackageManager;
import android.widget.ImageView;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Random;
import android.content.res.Configuration;
import android.view.ViewGroup;

public class AodActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private View aodRoot, clockContainer, dimOverlay;
    private ClockStyleView clock;
    private TextView tvHint;
    private LinearLayout controlBar;
    private Switch switchOpen;
    private SeekBar seekBrightness;
    private GestureDetector gestures;
    private Proximity proximity;
    private int autoLevel = -1;

    /** Room light to screen level: dim in a dark room, brighter in daylight. */
    private final SensorEventListener light = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent e) {
            double lux = Math.max(0f, e.values[0]);
            int level = (int) Math.round(Math.max(5, Math.min(80, 5 + 22 * Math.log10(1 + lux))));
            // Ignore small changes so the screen does not flicker.
            if (autoLevel >= 0 && Math.abs(level - autoLevel) < 4) return;
            autoLevel = level;
            applyBrightness(level, false);
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };
    static boolean visible;
    private boolean controlsVisible, receiversRegistered, ignoringSwitch, covered;

    private final Runnable hideControls = this::hideControls;

    static final String EXTRA_FROM_LOCK = "from_lock";
    private boolean timedOut;

    /** Five-second mode: lock the screen, or go black if the accessibility service is off. */
    private final Runnable timeUp = () -> {
        EventLog.add(this, "five seconds up");
        if (KeepAliveService.turnScreenOff()) return;
        timedOut = true;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        aodRoot.setKeepScreenOn(false);
        clockContainer.setVisibility(View.INVISIBLE);
        applyBrightness(5, false);
    };

    private void startTimeLimit() {
        handler.removeCallbacks(timeUp);
        if (timedOut) {
            timedOut = false;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            aodRoot.setKeepScreenOn(true);
            clockContainer.setVisibility(View.VISIBLE);
            applyPreferences();
        }
        if (Prefs.isTimedShow(this) && getIntent().getBooleanExtra(EXTRA_FROM_LOCK, false)) {
            handler.postDelayed(timeUp, 5000);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            clock.tick();
            if (needsSecondTick()) {
                handler.postDelayed(this, Math.max(150, 1000 - System.currentTimeMillis() % 1000));
            }
        }
    };

    private final Runnable burnIn = new Runnable() {
        @Override
        public void run() {
            if (Prefs.isBurnInProtection(AodActivity.this)) shiftClock();
            handler.postDelayed(this, 60000);
        }
    };

    /** Covered for a moment: go black and let the normal screen timeout turn the display off. */
    private final Runnable blank = () -> setCovered(true);

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(a)) updateBattery(intent);
            else if (Intent.ACTION_POWER_DISCONNECTED.equals(a)) {
                if (Prefs.isChargingOnly(AodActivity.this)) closeAod();
            } else clock.tick();
        }
    };

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            closeAod();
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EventLog.add(this, "clock created");
        configureWindow();
        useLowRefreshRate();
        setRequestedOrientation(Prefs.toScreenOrientation(Prefs.getOrientationMode(this)));
        setContentView(R.layout.activity_aod);
        aodRoot = findViewById(R.id.aodRoot);
        clockContainer = findViewById(R.id.clockContainer);
        clock = findViewById(R.id.aodClockView);
        dimOverlay = findViewById(R.id.dimOverlay);
        tvHint = findViewById(R.id.tvHint);
        controlBar = findViewById(R.id.controlBar);
        switchOpen = findViewById(R.id.switchAodOpen);
        seekBrightness = findViewById(R.id.seekAodBrightness);
        proximity = new Proximity(this);
        setupInteractions();
        applyPreferences();
        fitControlBar(getResources().getConfiguration());
        hideSystemBars();
        // Registered for the whole lifetime so it also arrives while the screen is off.
        IntentFilter close = new IntentFilter(AodService.ACTION_CLOSE_AOD);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(closeReceiver, close, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(closeReceiver, close);
        Prefs.isAodOpen = true;
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        clock.post(() -> NotificationPlacement.apply(findViewById(R.id.notificationRow), clock));
        fitControlBar(config);
    }

    /** The full control bar is wider than a phone held upright, so trim it in portrait. */
    private void fitControlBar(Configuration config) {
        boolean portrait = config.orientation == Configuration.ORIENTATION_PORTRAIT;
        findViewById(R.id.tvBarLabel).setVisibility(portrait ? View.GONE : View.VISIBLE);
        ViewGroup.LayoutParams p = seekBrightness.getLayoutParams();
        p.width = Math.round((portrait ? 70 : 110) * getResources().getDisplayMetrics().density);
        seekBrightness.setLayoutParams(p);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        EventLog.add(this, "clock visible");
        Prefs.isAodOpen = true;
        setCovered(false);
        applyPreferences();
        hideSystemBars();
        registerSystemReceiver();
        if (Prefs.isAutoBrightness(this)) {
            SensorManager sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
            Sensor sensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_LIGHT);
            if (sensor != null) sensors.registerListener(light, sensor, SensorManager.SENSOR_DELAY_NORMAL, handler);
        } else {
            autoLevel = -1;
        }
        NotificationIcons.onChange = () -> handler.post(this::showNotificationIcons);
        showNotificationIcons();
        restartTicker();
        startTimeLimit();
        handler.removeCallbacks(burnIn);
        handler.postDelayed(burnIn, 60000);
        proximity.start(near -> {
            handler.removeCallbacks(blank);
            if (near) handler.postDelayed(blank, 1500);
            else setCovered(false);
        }, handler);
    }

    @Override
    protected void onPause() {
        super.onPause();
        NotificationIcons.onChange = null;
        SensorManager sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensors != null) sensors.unregisterListener(light);
        proximity.stop();
        handler.removeCallbacks(blank);
        handler.removeCallbacks(timeUp);
        handler.removeCallbacks(tick);
        handler.removeCallbacks(burnIn);
        handler.removeCallbacks(hideControls);
        if (receiversRegistered) unregisterReceiver(systemReceiver);
        receiversRegistered = false;
    }

    @Override
    protected void onStop() {
        super.onStop();
        visible = false;
        EventLog.add(this, "clock hidden");
        // Left for another app (screen still on). If the screen went off, the service decides.
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isInteractive()) Prefs.isAodOpen = false;
    }

    @Override
    protected void onDestroy() {
        Prefs.isAodOpen = false;
        handler.removeCallbacksAndMessages(null);
        unregisterReceiver(closeReceiver);
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @Override
    public void onBackPressed() {
        closeAod();
    }

    private void closeAod() {
        Prefs.isAodOpen = false;
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    private void setCovered(boolean value) {
        if (covered == value) return;
        covered = value;
        aodRoot.setKeepScreenOn(!value);
        if (value) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        clockContainer.setVisibility(value ? View.INVISIBLE : View.VISIBLE);
        if (value) hideControls();
    }

    private void configureWindow() {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
    }

    /** A still clock needs no high refresh rate: ask for the panel's slowest one. */
    private void useLowRefreshRate() {
        android.view.Display display = getWindowManager().getDefaultDisplay();
        android.view.Display.Mode current = display.getMode(), best = current;
        for (android.view.Display.Mode mode : display.getSupportedModes()) {
            if (mode.getPhysicalWidth() == current.getPhysicalWidth()
                    && mode.getPhysicalHeight() == current.getPhysicalHeight()
                    && mode.getRefreshRate() < best.getRefreshRate()) {
                best = mode;
            }
        }
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.preferredDisplayModeId = best.getModeId();
        getWindow().setAttributes(p);
    }

    private void hideSystemBars() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    private void setupInteractions() {
        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!Prefs.isDoubleTapToClose(AodActivity.this)) return false;
                closeAod();
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                askToUnlock();
                return true;
            }
        });
        aodRoot.setOnTouchListener((v, e) -> {
            // A touch on the blacked-out screen brings the clock back for another five seconds.
            if (timedOut && e.getAction() == MotionEvent.ACTION_DOWN) startTimeLimit();
            else if (!covered) gestures.onTouchEvent(e);
            return true;
        });
        switchOpen.setOnCheckedChangeListener((b, checked) -> {
            if (!ignoringSwitch && !checked) closeAod();
        });
        seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                Prefs.setBrightness(AodActivity.this, progress + 5);
                applyBrightness(progress + 5, false);
                resetHideTimer();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                handler.removeCallbacks(hideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                resetHideTimer();
            }
        });
        ((ImageButton) findViewById(R.id.btnStyle)).setOnClickListener(v -> {
            int next = (Prefs.getClockStyle(this) + 1) % Prefs.STYLE_NAMES.length;
            Prefs.setClockStyle(this, next);
            applyPreferences();
            restartTicker();
            Toast.makeText(this, Prefs.STYLE_NAMES[next], Toast.LENGTH_SHORT).show();
            resetHideTimer();
        });
        ((ImageButton) findViewById(R.id.btnRotate)).setOnClickListener(v -> {
            int mode = (Prefs.getOrientationMode(this) + 1) % 3;
            Prefs.setOrientationMode(this, mode);
            setRequestedOrientation(Prefs.toScreenOrientation(mode));
            Toast.makeText(this, new String[]{"Auto", "Portrait", "Landscape"}[mode], Toast.LENGTH_SHORT).show();
            resetHideTimer();
        });
        ((ImageButton) findViewById(R.id.btnSettings)).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            closeAod();
        });
        ((ImageButton) findViewById(R.id.btnCloseAod)).setOnClickListener(v -> closeAod());
    }

    /** One tap brings up the system unlock screen, where the fingerprint sensor is active. */
    private void askToUnlock() {
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (keyguard == null || !keyguard.isKeyguardLocked()) return;
        keyguard.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override
            public void onDismissSucceeded() {
                closeAod();
            }
        });
    }

    private void showNotificationIcons() {
        LinearLayout row = findViewById(R.id.notificationRow);
        row.removeAllViews();
        // After layout, so the screen size is known (also after rotating).
        clock.post(() -> NotificationPlacement.apply(row, clock));
        float d = getResources().getDisplayMetrics().density;
        for (String app : NotificationIcons.waitingApps()) {
            if (row.getChildCount() == 7) break;
            try {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(getPackageManager().getApplicationIcon(app));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(30 * d), Math.round(30 * d));
                p.setMargins(Math.round(7 * d), 0, Math.round(7 * d), 0);
                row.addView(icon, p);
            } catch (PackageManager.NameNotFoundException ignored) {
                // Removed since it posted.
            }
        }
    }

    private void applyPreferences() {
        int accent = Prefs.getAccentColor(this);
        clock.setCustomColor(Prefs.isCustomColor(this));
        clock.configure(Prefs.getClockStyle(this), accent, Prefs.is24Hour(this), Prefs.isShowSeconds(this),
                Prefs.isShowDate(this), Prefs.isShowBattery(this), false);
        ColorStateList tint = ColorStateList.valueOf(accent);
        seekBrightness.setProgressTintList(tint);
        seekBrightness.setThumbTintList(tint);
        int brightness = Prefs.getBrightness(this);
        seekBrightness.setProgress(brightness - 5);
        tvHint.setText(Prefs.isDoubleTapToClose(this)
                ? "Flip switch off to close AOD · Double-tap screen anytime"
                : "Flip switch off to close AOD");
        applyBrightness(Prefs.isAutoBrightness(this) && autoLevel >= 0 ? autoLevel : brightness, controlsVisible);
        ignoringSwitch = true;
        switchOpen.setChecked(true);
        ignoringSwitch = false;
    }

    private void applyBrightness(int percent, boolean boosted) {
        int shown = boosted ? Math.max(percent, 35) : percent;
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = Math.max(0.02f, Math.min(1f, shown / 100f));
        getWindow().setAttributes(p);
        dimOverlay.setAlpha(!boosted && percent < 30 ? (30 - percent) / 30f * 0.55f : 0f);
    }

    private void showControls() {
        controlsVisible = true;
        applyBrightness(Prefs.getBrightness(this), true);
        controlBar.setVisibility(View.VISIBLE);
        controlBar.animate().alpha(1f).setDuration(180).start();
        tvHint.setVisibility(View.VISIBLE);
        tvHint.animate().alpha(1f).setDuration(180).start();
        resetHideTimer();
    }

    private void hideControls() {
        controlsVisible = false;
        handler.removeCallbacks(hideControls);
        controlBar.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (!controlsVisible) controlBar.setVisibility(View.GONE);
        }).start();
        tvHint.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (!controlsVisible) tvHint.setVisibility(View.GONE);
        }).start();
        applyBrightness(Prefs.getBrightness(this), false);
    }

    private void resetHideTimer() {
        handler.removeCallbacks(hideControls);
        handler.postDelayed(hideControls, 4500);
    }

    private boolean needsSecondTick() {
        return Prefs.isShowSeconds(this);
    }

    private void restartTicker() {
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private void shiftClock() {
        float d = getResources().getDisplayMetrics().density;
        clockContainer.animate()
                .translationX((random.nextFloat() * 2f - 1f) * 20f * d)
                .translationY((random.nextFloat() * 2f - 1f) * 14f * d)
                .setDuration(1400)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void registerSystemReceiver() {
        if (receiversRegistered) return;
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        Intent battery = registerReceiver(systemReceiver, f);
        if (battery != null && Intent.ACTION_BATTERY_CHANGED.equals(battery.getAction())) updateBattery(battery);
        receiversRegistered = true;
    }

    private void updateBattery(Intent i) {
        int level = i.getIntExtra("level", -1);
        int scale = i.getIntExtra("scale", 100);
        int status = i.getIntExtra("status", -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        int percent = level >= 0 && scale > 0 ? Math.round(level * 100f / scale) : 0;
        clock.setBatteryState(percent, charging);
    }
}
