package com.aod.landscape;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_NOTIF_PERMISSION = 101;

    private TextView tvStatusBadge;
    private TextView tvMasterSubtitle;

    // Live preview views
    private View previewCard;
    private View previewContent;
    private TextView previewDate;
    private TextView previewTime;
    private TextView previewAmPm;
    private TextView previewSeconds;
    private View previewAccentBar;
    private LinearLayout previewBatteryRow;
    private BatteryView previewBatteryIcon;
    private TextView previewBatteryText;

    // Switches
    private Switch switchMaster;
    private Switch switchAutoScreenOff;
    private Switch switchChargingOnly;
    private Switch switchDoubleTap;
    private Switch switch24Hour;
    private Switch switchShowSeconds;
    private Switch switchShowDate;
    private Switch switchShowBattery;
    private Switch switchBurnIn;

    // Orientation buttons
    private TextView btnOrientAuto;
    private TextView btnOrientLeft;
    private TextView btnOrientRight;

    // Brightness & color
    private TextView tvBrightnessValue;
    private SeekBar seekBrightness;
    private LinearLayout colorSwatchRow;

    // Permissions
    private View rowPermOverlay;
    private View rowPermNotif;
    private View dividerPermNotif;
    private TextView tvPermOverlayStatus;
    private TextView tvPermNotifStatus;

    private boolean bindingUi = false;
    private boolean receiversRegistered = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable previewTick = new Runnable() {
        @Override
        public void run() {
            updatePreviewClock();
            long delay = Prefs.isShowSeconds(MainActivity.this)
                    ? (1000L - (System.currentTimeMillis() % 1000L))
                    : (60_000L - (System.currentTimeMillis() % 60_000L));
            handler.postDelayed(this, Math.max(200L, delay));
        }
    };

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Prefs.ACTION_STATE_CHANGED.equals(intent.getAction())) {
                syncMasterState();
            }
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                updatePreviewBattery(intent);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View rootScroll = findViewById(R.id.rootScroll);
        rootScroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            int left;
            int right;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout()
                );
                top = bars.top;
                bottom = bars.bottom;
                left = bars.left;
                right = bars.right;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft();
                right = insets.getSystemWindowInsetRight();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });

        bindViews();
        buildColorSwatches();
        setupListeners();
        loadStateToUi();
    }

    private void bindViews() {
        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvMasterSubtitle = findViewById(R.id.tvMasterSubtitle);

        previewCard = findViewById(R.id.previewCard);
        previewContent = findViewById(R.id.previewContent);
        previewDate = findViewById(R.id.previewDate);
        previewTime = findViewById(R.id.previewTime);
        previewAmPm = findViewById(R.id.previewAmPm);
        previewSeconds = findViewById(R.id.previewSeconds);
        previewAccentBar = findViewById(R.id.previewAccentBar);
        previewBatteryRow = findViewById(R.id.previewBatteryRow);
        previewBatteryIcon = findViewById(R.id.previewBatteryIcon);
        previewBatteryText = findViewById(R.id.previewBatteryText);

        switchMaster = findViewById(R.id.switchMaster);
        switchAutoScreenOff = findViewById(R.id.switchAutoScreenOff);
        switchChargingOnly = findViewById(R.id.switchChargingOnly);
        switchDoubleTap = findViewById(R.id.switchDoubleTap);
        switch24Hour = findViewById(R.id.switch24Hour);
        switchShowSeconds = findViewById(R.id.switchShowSeconds);
        switchShowDate = findViewById(R.id.switchShowDate);
        switchShowBattery = findViewById(R.id.switchShowBattery);
        switchBurnIn = findViewById(R.id.switchBurnIn);

        btnOrientAuto = findViewById(R.id.btnOrientAuto);
        btnOrientLeft = findViewById(R.id.btnOrientLeft);
        btnOrientRight = findViewById(R.id.btnOrientRight);

        tvBrightnessValue = findViewById(R.id.tvBrightnessValue);
        seekBrightness = findViewById(R.id.seekBrightness);
        colorSwatchRow = findViewById(R.id.colorSwatchRow);

        rowPermOverlay = findViewById(R.id.rowPermOverlay);
        rowPermNotif = findViewById(R.id.rowPermNotif);
        dividerPermNotif = findViewById(R.id.dividerPermNotif);
        tvPermOverlayStatus = findViewById(R.id.tvPermOverlayStatus);
        tvPermNotifStatus = findViewById(R.id.tvPermNotifStatus);
    }

    private void buildColorSwatches() {
        colorSwatchRow.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int outerSize = Math.round(42 * d);
        int innerSize = Math.round(28 * d);
        int marginEnd = Math.round(12 * d);

        int selectedIdx = Prefs.getColorIndex(this);
        for (int i = 0; i < Prefs.PALETTE_COLORS.length; i++) {
            final int index = i;
            int color = Prefs.PALETTE_COLORS[i];

            FrameLayout ring = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(outerSize, outerSize);
            if (i < Prefs.PALETTE_COLORS.length - 1) {
                lp.setMarginEnd(marginEnd);
            }
            ring.setLayoutParams(lp);
            ring.setContentDescription(Prefs.PALETTE_NAMES[i]);

            GradientDrawable ringBg = new GradientDrawable();
            ringBg.setShape(GradientDrawable.OVAL);
            if (i == selectedIdx) {
                ringBg.setStroke(Math.round(2.5f * d), color);
                ringBg.setColor(Color.argb(30, Color.red(color), Color.green(color), Color.blue(color)));
            } else {
                ringBg.setStroke(Math.round(1 * d), Color.parseColor("#2A2A34"));
                ringBg.setColor(Color.TRANSPARENT);
            }
            ring.setBackground(ringBg);

            View dot = new View(this);
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(innerSize, innerSize);
            dotLp.gravity = Gravity.CENTER;
            dot.setLayoutParams(dotLp);

            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(color);
            dot.setBackground(dotBg);

            ring.addView(dot);
            ring.setOnClickListener(v -> {
                Prefs.setColorIndex(this, index);
                buildColorSwatches();
                applyAccentAndPreview();
            });
            colorSwatchRow.addView(ring);
        }
    }

    private void setupListeners() {
        previewCard.setOnClickListener(v -> openAodNow());
        findViewById(R.id.btnOpenAod).setOnClickListener(v -> openAodNow());

        findViewById(R.id.masterSwitchCard).setOnClickListener(v -> switchMaster.toggle());
        switchMaster.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (bindingUi) return;
            Prefs.setEnabled(this, isChecked);
            if (isChecked) {
                maybeRequestNotificationPermission();
                AodService.start(this);
            } else {
                AodService.stopAndCloseAod(this);
            }
            syncMasterState();
        });

        bindRowToggle(R.id.rowAutoScreenOff, switchAutoScreenOff, v -> Prefs.setAutoOnScreenOff(this, v));
        bindRowToggle(R.id.rowChargingOnly, switchChargingOnly, v -> Prefs.setChargingOnly(this, v));
        bindRowToggle(R.id.rowDoubleTap, switchDoubleTap, v -> Prefs.setDoubleTapToClose(this, v));
        bindRowToggle(R.id.row24Hour, switch24Hour, v -> {
            Prefs.set24Hour(this, v);
            updatePreviewClock();
        });
        bindRowToggle(R.id.rowShowSeconds, switchShowSeconds, v -> {
            Prefs.setShowSeconds(this, v);
            restartPreviewTicker();
            applyAccentAndPreview();
        });
        bindRowToggle(R.id.rowShowDate, switchShowDate, v -> {
            Prefs.setShowDate(this, v);
            applyAccentAndPreview();
        });
        bindRowToggle(R.id.rowShowBattery, switchShowBattery, v -> {
            Prefs.setShowBattery(this, v);
            applyAccentAndPreview();
        });
        bindRowToggle(R.id.rowBurnIn, switchBurnIn, v -> Prefs.setBurnInProtection(this, v));

        btnOrientAuto.setOnClickListener(v -> setOrientation(Prefs.ORIENT_AUTO));
        btnOrientLeft.setOnClickListener(v -> setOrientation(Prefs.ORIENT_LEFT));
        btnOrientRight.setOnClickListener(v -> setOrientation(Prefs.ORIENT_RIGHT));

        seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int val = progress + 5;
                tvBrightnessValue.setText(val + "%");
                if (fromUser) {
                    Prefs.setBrightness(MainActivity.this, val);
                }
                // Reflect brightness gently on preview alpha (0.35..1.0)
                previewContent.setAlpha(0.32f + 0.68f * (val / 100f));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        rowPermOverlay.setOnClickListener(v -> openOverlaySettings());
        rowPermNotif.setOnClickListener(v -> requestOrOpenNotifSettings());
    }

    private interface BoolConsumer {
        void accept(boolean value);
    }

    private void bindRowToggle(int rowId, Switch sw, BoolConsumer setter) {
        findViewById(rowId).setOnClickListener(v -> sw.toggle());
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (bindingUi) return;
            setter.accept(isChecked);
        });
    }

    private void setOrientation(int mode) {
        Prefs.setOrientationMode(this, mode);
        updateOrientationUi();
    }

    private void updateOrientationUi() {
        int mode = Prefs.getOrientationMode(this);
        styleSegment(btnOrientAuto, mode == Prefs.ORIENT_AUTO);
        styleSegment(btnOrientLeft, mode == Prefs.ORIENT_LEFT);
        styleSegment(btnOrientRight, mode == Prefs.ORIENT_RIGHT);
    }

    private void styleSegment(TextView tv, boolean active) {
        if (active) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(9f * getResources().getDisplayMetrics().density);
            bg.setColor(Color.parseColor("#2E2E3A"));
            tv.setBackground(bg);
            tv.setTextColor(Color.parseColor("#F5F5F7"));
        } else {
            tv.setBackground(null);
            tv.setTextColor(Color.parseColor("#8A8A98"));
        }
    }

    private void loadStateToUi() {
        bindingUi = true;
        switchMaster.setChecked(Prefs.isEnabled(this));
        switchAutoScreenOff.setChecked(Prefs.isAutoOnScreenOff(this));
        switchChargingOnly.setChecked(Prefs.isChargingOnly(this));
        switchDoubleTap.setChecked(Prefs.isDoubleTapToClose(this));
        switch24Hour.setChecked(Prefs.is24Hour(this));
        switchShowSeconds.setChecked(Prefs.isShowSeconds(this));
        switchShowDate.setChecked(Prefs.isShowDate(this));
        switchShowBattery.setChecked(Prefs.isShowBattery(this));
        switchBurnIn.setChecked(Prefs.isBurnInProtection(this));

        int brightness = Prefs.getBrightness(this);
        seekBrightness.setProgress(brightness - 5);
        tvBrightnessValue.setText(brightness + "%");
        bindingUi = false;

        syncMasterState();
        updateOrientationUi();
        applyAccentAndPreview();
        updatePermissionStatus();
    }

    private void syncMasterState() {
        boolean enabled = Prefs.isEnabled(this);
        bindingUi = true;
        switchMaster.setChecked(enabled);
        bindingUi = false;

        if (enabled) {
            tvStatusBadge.setText("● ACTIVE");
            tvStatusBadge.setTextColor(Color.parseColor("#69F0AE"));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12f * getResources().getDisplayMetrics().density);
            bg.setColor(Color.parseColor("#2269F0AE"));
            tvStatusBadge.setBackground(bg);
            tvMasterSubtitle.setText("Active — lock phone or tap button below to open");
        } else {
            tvStatusBadge.setText("○ OFF");
            tvStatusBadge.setTextColor(Color.parseColor("#9A9AA6"));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12f * getResources().getDisplayMetrics().density);
            bg.setColor(Color.parseColor("#1E1E24"));
            tvStatusBadge.setBackground(bg);
            tvMasterSubtitle.setText("Switch on to arm landscape AOD when locked");
        }
    }

    private void applyAccentAndPreview() {
        int accent = Prefs.getAccentColor(this);
        previewTime.setTextColor(accent);
        previewAccentBar.setBackgroundColor(accent);
        previewBatteryIcon.setAccentColor(accent);

        ColorStateList accentList = ColorStateList.valueOf(accent);
        seekBrightness.setProgressTintList(accentList);
        seekBrightness.setThumbTintList(accentList);
        tvBrightnessValue.setTextColor(accent);

        boolean showDate = Prefs.isShowDate(this);
        boolean showBattery = Prefs.isShowBattery(this);
        boolean showSeconds = Prefs.isShowSeconds(this);

        previewDate.setVisibility(showDate ? View.VISIBLE : View.GONE);
        previewBatteryRow.setVisibility(showBattery ? View.VISIBLE : View.GONE);
        previewAccentBar.setVisibility((showDate || showBattery) ? View.VISIBLE : View.GONE);
        previewSeconds.setVisibility(showSeconds ? View.VISIBLE : View.GONE);

        int b = Prefs.getBrightness(this);
        previewContent.setAlpha(0.32f + 0.68f * (b / 100f));
        updatePreviewClock();
    }

    private void updatePreviewClock() {
        Date now = new Date();
        boolean use24 = Prefs.is24Hour(this);
        SimpleDateFormat timeFmt = new SimpleDateFormat(use24 ? "HH:mm" : "h:mm", Locale.getDefault());
        previewTime.setText(timeFmt.format(now));

        if (use24) {
            previewAmPm.setVisibility(View.GONE);
        } else {
            previewAmPm.setVisibility(View.VISIBLE);
            previewAmPm.setText(new SimpleDateFormat("a", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault()));
        }
        if (Prefs.isShowSeconds(this)) {
            previewSeconds.setText(new SimpleDateFormat("ss", Locale.getDefault()).format(now));
        }
        if (Prefs.isShowDate(this)) {
            previewDate.setText(new SimpleDateFormat("EEEE · MMM d", Locale.getDefault()).format(now).toUpperCase(Locale.getDefault()));
        }
    }

    private void updatePreviewBattery(Intent intent) {
        if (intent == null) return;
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        int percent = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : 85;
        previewBatteryIcon.setBatteryState(percent, charging);
        previewBatteryText.setText(charging ? percent + "% · Charging" : percent + "%");
    }

    private void updatePermissionStatus() {
        boolean overlayGranted = Settings.canDrawOverlays(this);
        stylePermBadge(tvPermOverlayStatus, overlayGranted);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            rowPermNotif.setVisibility(View.VISIBLE);
            dividerPermNotif.setVisibility(View.VISIBLE);
            boolean notifGranted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
            stylePermBadge(tvPermNotifStatus, notifGranted);
        } else {
            rowPermNotif.setVisibility(View.GONE);
            dividerPermNotif.setVisibility(View.GONE);
        }
    }

    private void stylePermBadge(TextView badge, boolean granted) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(12f * getResources().getDisplayMetrics().density);
        if (granted) {
            badge.setText("Granted");
            badge.setTextColor(Color.parseColor("#69F0AE"));
            bg.setColor(Color.parseColor("#2269F0AE"));
        } else {
            badge.setText("Allow");
            badge.setTextColor(Color.parseColor("#90CAF9"));
            bg.setColor(Color.parseColor("#1C1C24"));
            bg.setStroke(Math.round(getResources().getDisplayMetrics().density), Color.parseColor("#383846"));
        }
        badge.setBackground(bg);
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
        );
        try {
            startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private void maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF_PERMISSION);
            }
        }
    }

    private void requestOrOpenNotifSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF_PERMISSION);
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && !nm.areNotificationsEnabled()) {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            try {
                startActivity(intent);
            } catch (Exception ignored) {
            }
        }
    }

    private void openAodNow() {
        Intent intent = new Intent(this, AodActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void restartPreviewTicker() {
        handler.removeCallbacks(previewTick);
        handler.post(previewTick);
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncMasterState();
        updatePermissionStatus();
        applyAccentAndPreview();
        restartPreviewTicker();

        if (!receiversRegistered) {
            IntentFilter stateFilter = new IntentFilter(Prefs.ACTION_STATE_CHANGED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(stateReceiver, stateFilter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(stateReceiver, stateFilter);
            }
            IntentFilter batteryFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent sticky = registerReceiver(batteryReceiver, batteryFilter);
            if (sticky != null) {
                updatePreviewBattery(sticky);
            }
            receiversRegistered = true;
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(previewTick);
        if (receiversRegistered) {
            try {
                unregisterReceiver(stateReceiver);
            } catch (Exception ignored) {
            }
            try {
                unregisterReceiver(batteryReceiver);
            } catch (Exception ignored) {
            }
            receiversRegistered = false;
        }
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF_PERMISSION) {
            updatePermissionStatus();
        }
    }
}
