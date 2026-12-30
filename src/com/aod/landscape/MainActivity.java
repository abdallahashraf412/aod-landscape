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
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_NOTIF_PERMISSION = 101;

    private TextView tvStatusBadge;
    private TextView tvMasterSubtitle;

    // Live hero preview
    private View previewCard;
    private ClockStyleView previewClockView;
    private TextView tvPreviewStyleName;

    // Style picker grid
    private LinearLayout stylePickerContainer;
    private final List<FrameLayout> styleCards = new ArrayList<>();
    private final List<Integer> styleCardIds = new ArrayList<>();
    private final List<ClockStyleView> styleThumbViews = new ArrayList<>();

    // Switches
    private Switch switchMaster;
    private Switch switchAutoScreenOff;
    private Switch switchLandscapeOnly;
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
    private View rowPermBattery;
    private View dividerPermNotif;
    private TextView tvPermOverlayStatus;
    private TextView tvPermNotifStatus;
    private TextView tvPermBatteryStatus;

    private boolean bindingUi = false;
    private boolean receiversRegistered = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable previewTick = new Runnable() {
        @Override
        public void run() {
            previewClockView.tick();
            for (ClockStyleView thumb : styleThumbViews) {
                thumb.tick();
            }
            boolean fastTick = Prefs.isShowSeconds(MainActivity.this)
                    || Prefs.getClockStyle(MainActivity.this) == Prefs.STYLE_ANALOG_COMBO;
            long delay = fastTick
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
                        WindowInsets.Type.systemBars()
                                | WindowInsets.Type.displayCutout()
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
        buildStylePicker();
        buildColorSwatches();
        setupListeners();
        loadStateToUi();
    }

    private void bindViews() {
        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvMasterSubtitle = findViewById(R.id.tvMasterSubtitle);

        previewCard = findViewById(R.id.previewCard);
        previewClockView = findViewById(R.id.previewClockView);
        tvPreviewStyleName = findViewById(R.id.tvPreviewStyleName);

        stylePickerContainer = findViewById(R.id.stylePickerContainer);

        switchMaster = findViewById(R.id.switchMaster);
        switchAutoScreenOff = findViewById(R.id.switchAutoScreenOff);
        switchLandscapeOnly = findViewById(R.id.switchLandscapeOnly);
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
        rowPermBattery = findViewById(R.id.rowPermBattery);
        dividerPermNotif = findViewById(R.id.dividerPermNotif);
        tvPermOverlayStatus = findViewById(R.id.tvPermOverlayStatus);
        tvPermNotifStatus = findViewById(R.id.tvPermNotifStatus);
        tvPermBatteryStatus = findViewById(R.id.tvPermBatteryStatus);
    }

    private void buildStylePicker() {
        stylePickerContainer.removeAllViews();
        styleCards.clear();
        styleCardIds.clear();
        styleThumbViews.clear();

        addStyleGroupHeader("Big Clock Styles");
        int[] bigStyles = new int[] {
            Prefs.STYLE_CYBER_BLUE,
            Prefs.STYLE_EMBER_ORANGE,
            Prefs.STYLE_CHROME_SILVER,
            Prefs.STYLE_SUNSET_SCRIPT,
            Prefs.STYLE_ELECTRIC_SCRIPT,
            Prefs.STYLE_NEON_LIME_SCRIPT,
            Prefs.STYLE_BLOCKS_CORAL,
            Prefs.STYLE_BLOCKS_MINT,
            Prefs.STYLE_BLOCKS_VIOLET
        };
        addStyleGridRows(bigStyles);

        addStyleGroupHeader("Combination & Minimal");
        int[] comboStyles = new int[] {
            Prefs.STYLE_ANALOG_COMBO,
            Prefs.STYLE_CLASSIC
        };
        addStyleGridRows(comboStyles);

        updateStyleCardSelection();
    }

    private void addStyleGroupHeader(String title) {
        float d = getResources().getDisplayMetrics().density;
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextSize(12f);
        header.setTextColor(Color.parseColor("#9A9AA6"));
        header.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(Math.round(6 * d), Math.round(styleCards.isEmpty() ? 2 * d : 12 * d), 0, Math.round(8 * d));
        header.setLayoutParams(lp);
        stylePickerContainer.addView(header);
    }

    private void addStyleGridRows(int[] styles) {
        float d = getResources().getDisplayMetrics().density;
        int gap = Math.round(8 * d);
        int cardH = Math.round(86 * d);
        int accent = Prefs.getAccentColor(this);
        boolean use24 = Prefs.is24Hour(this);

        for (int i = 0; i < styles.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rowLp.bottomMargin = gap;
            row.setLayoutParams(rowLp);

            for (int col = 0; col < 2; col++) {
                int idx = i + col;
                if (idx >= styles.length) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, cardH, 1f);
                    spLp.leftMargin = gap / 2;
                    spacer.setLayoutParams(spLp);
                    row.addView(spacer);
                    continue;
                }

                final int styleId = styles[idx];
                FrameLayout card = new FrameLayout(this);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0, cardH, 1f);
                if (col == 0) cardLp.rightMargin = gap / 2;
                else cardLp.leftMargin = gap / 2;
                card.setLayoutParams(cardLp);
                card.setClickable(true);
                card.setFocusable(true);

                ClockStyleView thumb = new ClockStyleView(this);
                FrameLayout.LayoutParams thumbLp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                );
                thumb.setLayoutParams(thumbLp);
                thumb.configure(styleId, accent, use24, false, true, false, true);
                card.addView(thumb);

                TextView label = new TextView(this);
                label.setText(Prefs.STYLE_NAMES[styleId]);
                label.setTextSize(9f);
                label.setTextColor(Color.argb(145, 220, 225, 235));
                FrameLayout.LayoutParams labelLp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                );
                labelLp.gravity = Gravity.TOP | Gravity.START;
                labelLp.setMargins(Math.round(8 * d), Math.round(5 * d), 0, 0);
                label.setLayoutParams(labelLp);
                card.addView(label);

                card.setOnClickListener(v -> {
                    Prefs.setClockStyle(this, styleId);
                    updateStyleCardSelection();
                    applyAccentAndPreview();
                    restartPreviewTicker();
                });

                styleCards.add(card);
                styleCardIds.add(styleId);
                styleThumbViews.add(thumb);
                row.addView(card);
            }

            stylePickerContainer.addView(row);
        }
    }

    private void updateStyleCardSelection() {
        float d = getResources().getDisplayMetrics().density;
        int selected = Prefs.getClockStyle(this);
        for (int i = 0; i < styleCards.size(); i++) {
            boolean active = (styleCardIds.get(i) == selected);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(14f * d);
            bg.setColor(Color.BLACK);
            if (active) {
                bg.setStroke(Math.round(2f * d), Color.parseColor("#60A5FA"));
            } else {
                bg.setStroke(Math.round(1f * d), Color.parseColor("#24242E"));
            }
            styleCards.get(i).setBackground(bg);
        }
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
        bindRowToggle(R.id.rowLandscapeOnly, switchLandscapeOnly, v -> {
            Prefs.setLandscapeOnly(this, v);
            if (Prefs.isEnabled(this)) {
                // Refresh ongoing notification text cleanly
                AodService.start(this);
            }
        });
        bindRowToggle(R.id.rowChargingOnly, switchChargingOnly, v -> Prefs.setChargingOnly(this, v));
        bindRowToggle(R.id.rowDoubleTap, switchDoubleTap, v -> Prefs.setDoubleTapToClose(this, v));
        bindRowToggle(R.id.row24Hour, switch24Hour, v -> {
            Prefs.set24Hour(this, v);
            applyAccentAndPreview();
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
                previewClockView.setAlpha(0.32f + 0.68f * (val / 100f));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        rowPermOverlay.setOnClickListener(v -> openOverlaySettings());
        rowPermNotif.setOnClickListener(v -> requestOrOpenNotifSettings());
        rowPermBattery.setOnClickListener(v -> requestBatteryExemption());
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
        int style = Prefs.getClockStyle(this);
        boolean use24 = Prefs.is24Hour(this);
        boolean showSec = Prefs.isShowSeconds(this);
        boolean showDate = Prefs.isShowDate(this);
        boolean showBat = Prefs.isShowBattery(this);

        previewClockView.configure(style, accent, use24, showSec, showDate, showBat, false);
        tvPreviewStyleName.setText(Prefs.STYLE_NAMES[style].toUpperCase());

        for (int i = 0; i < styleThumbViews.size(); i++) {
            int sid = styleCardIds.get(i);
            styleThumbViews.get(i).configure(sid, accent, use24, false, true, false, true);
        }

        ColorStateList accentList = ColorStateList.valueOf(accent);
        seekBrightness.setProgressTintList(accentList);
        seekBrightness.setThumbTintList(accentList);
        tvBrightnessValue.setTextColor(accent);

        int b = Prefs.getBrightness(this);
        previewClockView.setAlpha(0.32f + 0.68f * (b / 100f));
    }

    private void updatePreviewBattery(Intent intent) {
        if (intent == null) return;
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        int percent = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : 85;
        previewClockView.setBatteryState(percent, charging);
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

        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean batteryExempt = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        stylePermBadge(tvPermBatteryStatus, batteryExempt);
    }

    private void requestBatteryExemption() {
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
            }
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception ignored) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored2) {
            }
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
        updateStyleCardSelection();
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
