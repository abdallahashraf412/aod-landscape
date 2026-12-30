package com.aod.landscape;

import android.app.Activity;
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
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class AodActivity extends Activity {

    private static final long CONTROL_HIDE_DELAY_MS = 4500L;
    private static final long BURN_IN_SHIFT_INTERVAL_MS = 60_000L;

    private View aodRoot;
    private View clockContainer;
    private View dimOverlay;
    private View accentBar;
    private TextView tvDate;
    private TextView tvTime;
    private TextView tvAmPm;
    private TextView tvSeconds;
    private LinearLayout batteryRow;
    private BatteryView batteryView;
    private TextView tvBattery;

    private TextView tvHint;
    private LinearLayout controlBar;
    private Switch switchAodOpen;
    private SeekBar seekAodBrightness;
    private ImageButton btnRotate;
    private ImageButton btnSettings;
    private ImageButton btnCloseAod;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private GestureDetector gestureDetector;

    private boolean controlsVisible = false;
    private boolean receiversRegistered = false;
    private boolean ignoringSwitchEvent = false;

    private final Runnable hideControlsRunnable = this::hideControls;
    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            updateClock();
            if (Prefs.isShowSeconds(AodActivity.this)) {
                long delay = 1000L - (System.currentTimeMillis() % 1000L);
                handler.postDelayed(this, delay);
            }
        }
    };
    private final Runnable burnInRunnable = new Runnable() {
        @Override
        public void run() {
            if (Prefs.isBurnInProtection(AodActivity.this)) {
                shiftClockPosition();
            }
            handler.postDelayed(this, BURN_IN_SHIFT_INTERVAL_MS);
        }
    };

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_TIME_TICK.equals(action)
                    || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                updateClock();
            } else if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                updateBattery(intent);
            }
        }
    };

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Prefs.ACTION_CLOSE_AOD.equals(intent.getAction())) {
                closeAod();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        configureLockscreenAndWindow();
        setRequestedOrientation(Prefs.toScreenOrientation(Prefs.getOrientationMode(this)));
        setContentView(R.layout.activity_aod);

        bindViews();
        setupInteractions();
        applyPreferences();
        hideSystemBars();
        Prefs.isAodOpen = true;
    }

    private void configureLockscreenAndWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            );
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }

    private void bindViews() {
        aodRoot = findViewById(R.id.aodRoot);
        clockContainer = findViewById(R.id.clockContainer);
        dimOverlay = findViewById(R.id.dimOverlay);
        accentBar = findViewById(R.id.accentBar);
        tvDate = findViewById(R.id.tvDate);
        tvTime = findViewById(R.id.tvTime);
        tvAmPm = findViewById(R.id.tvAmPm);
        tvSeconds = findViewById(R.id.tvSeconds);
        batteryRow = findViewById(R.id.batteryRow);
        batteryView = findViewById(R.id.batteryView);
        tvBattery = findViewById(R.id.tvBattery);

        tvHint = findViewById(R.id.tvHint);
        controlBar = findViewById(R.id.controlBar);
        switchAodOpen = findViewById(R.id.switchAodOpen);
        seekAodBrightness = findViewById(R.id.seekAodBrightness);
        btnRotate = findViewById(R.id.btnRotate);
        btnSettings = findViewById(R.id.btnSettings);
        btnCloseAod = findViewById(R.id.btnCloseAod);
    }

    private void setupInteractions() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                toggleControls();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (Prefs.isDoubleTapToClose(AodActivity.this)) {
                    closeAod();
                    return true;
                }
                return false;
            }
        });

        aodRoot.setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            return true;
        });

        switchAodOpen.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (ignoringSwitchEvent) return;
            if (!isChecked) {
                // Closing AOD via the switch
                closeAod();
            }
        });

        seekAodBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int brightness = progress + 5;
                Prefs.setBrightness(AodActivity.this, brightness);
                applyBrightness(brightness, false);
                resetHideTimer();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                handler.removeCallbacks(hideControlsRunnable);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                resetHideTimer();
            }
        });

        btnRotate.setOnClickListener(v -> {
            int next = (Prefs.getOrientationMode(this) + 1) % 3;
            Prefs.setOrientationMode(this, next);
            setRequestedOrientation(Prefs.toScreenOrientation(next));
            resetHideTimer();
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            closeAod();
        });

        btnCloseAod.setOnClickListener(v -> closeAod());
    }

    private void applyPreferences() {
        int accent = Prefs.getAccentColor(this);
        tvTime.setTextColor(accent);
        accentBar.setBackgroundColor(accent);
        batteryView.setAccentColor(accent);

        ColorStateList accentList = ColorStateList.valueOf(accent);
        seekAodBrightness.setProgressTintList(accentList);
        seekAodBrightness.setThumbTintList(accentList);

        boolean showDate = Prefs.isShowDate(this);
        tvDate.setVisibility(showDate ? View.VISIBLE : View.GONE);

        boolean showBattery = Prefs.isShowBattery(this);
        batteryRow.setVisibility(showBattery ? View.VISIBLE : View.GONE);
        accentBar.setVisibility((showDate || showBattery) ? View.VISIBLE : View.GONE);

        boolean showSeconds = Prefs.isShowSeconds(this);
        tvSeconds.setVisibility(showSeconds ? View.VISIBLE : View.GONE);

        int brightness = Prefs.getBrightness(this);
        seekAodBrightness.setProgress(brightness - 5);
        applyBrightness(brightness, controlsVisible);

        ignoringSwitchEvent = true;
        switchAodOpen.setChecked(true);
        ignoringSwitchEvent = false;

        updateClock();
    }

    private void applyBrightness(int percent, boolean liftForControls) {
        int effective = liftForControls ? Math.max(percent, 35) : percent;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        // Map 5..100 -> 0.02..1.0
        float hw = Math.max(0.02f, Math.min(1.0f, effective / 100f));
        lp.screenBrightness = hw;
        getWindow().setAttributes(lp);

        // Add subtle software dim veil below 30% for ultra-dark OLED bedside comfort
        if (!liftForControls && percent < 30) {
            float veil = (30 - percent) / 30f * 0.55f;
            dimOverlay.setAlpha(veil);
        } else {
            dimOverlay.setAlpha(0f);
        }
    }

    private void updateClock() {
        Date now = new Date();
        boolean use24 = Prefs.is24Hour(this);
        String timePattern = use24 ? "HH:mm" : "h:mm";
        SimpleDateFormat timeFmt = new SimpleDateFormat(timePattern, Locale.getDefault());
        tvTime.setText(timeFmt.format(now));

        if (use24) {
            tvAmPm.setVisibility(View.GONE);
        } else {
            tvAmPm.setVisibility(View.VISIBLE);
            SimpleDateFormat amPmFmt = new SimpleDateFormat("a", Locale.getDefault());
            tvAmPm.setText(amPmFmt.format(now).toUpperCase(Locale.getDefault()));
        }

        if (Prefs.isShowSeconds(this)) {
            SimpleDateFormat secFmt = new SimpleDateFormat("ss", Locale.getDefault());
            tvSeconds.setText(secFmt.format(now));
        }

        if (Prefs.isShowDate(this)) {
            SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE · MMMM d", Locale.getDefault());
            tvDate.setText(dateFmt.format(now).toUpperCase(Locale.getDefault()));
        }
    }

    private void updateBattery(Intent batteryIntent) {
        if (batteryIntent == null) return;
        int rawLevel = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        int percent = (rawLevel >= 0 && scale > 0) ? Math.round(rawLevel * 100f / scale) : 0;

        batteryView.setBatteryState(percent, charging);
        tvBattery.setText(charging ? percent + "% · Charging" : percent + "%");
    }

    private void shiftClockPosition() {
        float density = getResources().getDisplayMetrics().density;
        float maxX = 24f * density;
        float maxY = 16f * density;
        float targetX = (random.nextFloat() * 2f - 1f) * maxX;
        float targetY = (random.nextFloat() * 2f - 1f) * maxY;
        clockContainer.animate()
                .translationX(targetX)
                .translationY(targetY)
                .setDuration(1400)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void toggleControls() {
        if (controlsVisible) {
            hideControls();
        } else {
            showControls();
        }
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
        handler.removeCallbacks(hideControlsRunnable);

        controlBar.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (!controlsVisible) controlBar.setVisibility(View.GONE);
        }).start();

        tvHint.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (!controlsVisible) tvHint.setVisibility(View.GONE);
        }).start();

        applyBrightness(Prefs.getBrightness(this), false);
    }

    private void resetHideTimer() {
        handler.removeCallbacks(hideControlsRunnable);
        handler.postDelayed(hideControlsRunnable, CONTROL_HIDE_DELAY_MS);
    }

    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
        }
    }

    private void closeAod() {
        Prefs.isAodOpen = false;
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Prefs.isAodOpen = true;
        applyPreferences();
        hideSystemBars();
        registerReceivers();

        handler.removeCallbacks(tickRunnable);
        if (Prefs.isShowSeconds(this)) {
            handler.post(tickRunnable);
        }
        handler.removeCallbacks(burnInRunnable);
        handler.postDelayed(burnInRunnable, BURN_IN_SHIFT_INTERVAL_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(burnInRunnable);
        handler.removeCallbacks(hideControlsRunnable);
        unregisterReceivers();
    }

    @Override
    protected void onDestroy() {
        Prefs.isAodOpen = false;
        handler.removeCallbacksAndMessages(null);
        unregisterReceivers();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    @Override
    public void onBackPressed() {
        closeAod();
    }

    private void registerReceivers() {
        if (receiversRegistered) return;
        IntentFilter sysFilter = new IntentFilter();
        sysFilter.addAction(Intent.ACTION_TIME_TICK);
        sysFilter.addAction(Intent.ACTION_TIME_CHANGED);
        sysFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        sysFilter.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent stickyBattery = registerReceiver(systemReceiver, sysFilter);
        if (stickyBattery != null) {
            updateBattery(stickyBattery);
        }

        IntentFilter closeFilter = new IntentFilter(Prefs.ACTION_CLOSE_AOD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(closeReceiver, closeFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(closeReceiver, closeFilter);
        }
        receiversRegistered = true;
    }

    private void unregisterReceivers() {
        if (!receiversRegistered) return;
        try {
            unregisterReceiver(systemReceiver);
        } catch (Exception ignored) {
        }
        try {
            unregisterReceiver(closeReceiver);
        } catch (Exception ignored) {
        }
        receiversRegistered = false;
    }
}
