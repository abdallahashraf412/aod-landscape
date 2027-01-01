package com.aod.landscape;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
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
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private final List<FrameLayout> styleCards = new ArrayList<>();
    private final List<Integer> styleIds = new ArrayList<>();
    private final List<ClockStyleView> thumbs = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean bindingUi, receiversRegistered;

    private TextView tvStatusBadge, tvMasterSubtitle, tvPreviewStyleName, tvBrightnessValue,
            btnAuto, btnLeft, btnRight, tvPermOverlay, tvPermNotif, tvTapHint;
    private ClockStyleView preview;
    private LinearLayout stylePicker, swatchRow;
    private Switch swMaster, swCharging, swDoubleTap, sw24, swSeconds, swDate, swBattery, swBurnIn;
    private SeekBar seekBrightness;
    private View previewCard, rowOverlay, rowNotif, dividerNotif;

    private final Runnable previewTick = new Runnable() {
        @Override
        public void run() {
            preview.tick();
            for (ClockStyleView v : thumbs) v.tick();
            long period = Prefs.isShowSeconds(MainActivity.this) || Prefs.getClockStyle(MainActivity.this) == 10
                    ? 1000 : 60000;
            handler.postDelayed(this, Math.max(200, period - System.currentTimeMillis() % period));
        }
    };

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            syncMasterState();
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updatePreviewBattery(intent);
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(UiContext.wrap(base));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("askedKeepAlive", askedKeepAlive);
        out.putBoolean("askedNotifications", askedNotifications);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            askedKeepAlive = state.getBoolean("askedKeepAlive");
            askedNotifications = state.getBoolean("askedNotifications");
        }
        setContentView(R.layout.activity_main);
        applyGlass(findViewById(android.R.id.content));
        findViewById(R.id.rootScroll).setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        bindViews();
        buildStylePicker();
        buildColorSwatches();
        buildFontPicker();
        setupAppearance();
        setupListeners();
        loadStateToUi();
        findViewById(R.id.tvAppTitle).setOnLongClickListener(v -> {
            String log = EventLog.read(this);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.log_title)
                    .setMessage(log.isEmpty() ? getString(R.string.log_empty) : log)
                    .setPositiveButton(R.string.close, null)
                    .show();
            return true;
        });
        // Only when opened from the launcher, not from the notification or the clock screen.
        if (state == null && Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            View page = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
            page.setVisibility(View.INVISIBLE);
            addContentView(new SplashView(this, () -> page.setVisibility(View.VISIBLE)),
                    new ViewGroup.LayoutParams(-1, -1));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncMasterState();
        updateStyleSelection();
        updatePermissionStatus();
        updateShowUi();
        applyPreview();
        restartPreviewTicker();
        if (receiversRegistered) return;
        IntentFilter s = new IntentFilter(AodService.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stateReceiver, s, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(stateReceiver, s);
        Intent battery = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) updatePreviewBattery(battery);
        receiversRegistered = true;
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(previewTick);
        if (receiversRegistered) {
            unregisterReceiver(stateReceiver);
            unregisterReceiver(batteryReceiver);
            receiversRegistered = false;
        }
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 101) updatePermissionStatus();
    }

    private void bindViews() {
        tvStatusBadge = findViewById(R.id.tvStatusBadge);
        tvMasterSubtitle = findViewById(R.id.tvMasterSubtitle);
        tvTapHint = findViewById(R.id.tvTapHint);
        previewCard = findViewById(R.id.previewCard);
        preview = findViewById(R.id.previewClockView);
        tvPreviewStyleName = findViewById(R.id.tvPreviewStyleName);
        stylePicker = findViewById(R.id.stylePickerContainer);
        swMaster = findViewById(R.id.switchMaster);
        swCharging = findViewById(R.id.switchChargingOnly);
        swDoubleTap = findViewById(R.id.switchDoubleTap);
        sw24 = findViewById(R.id.switch24Hour);
        swSeconds = findViewById(R.id.switchShowSeconds);
        swDate = findViewById(R.id.switchShowDate);
        swBattery = findViewById(R.id.switchShowBattery);
        swBurnIn = findViewById(R.id.switchBurnIn);
        btnAuto = findViewById(R.id.btnOrientAuto);
        btnLeft = findViewById(R.id.btnOrientLeft);
        btnRight = findViewById(R.id.btnOrientRight);
        tvBrightnessValue = findViewById(R.id.tvBrightnessValue);
        seekBrightness = findViewById(R.id.seekBrightness);
        swatchRow = findViewById(R.id.colorSwatchRow);
        rowOverlay = findViewById(R.id.rowPermOverlay);
        rowNotif = findViewById(R.id.rowPermNotif);
        dividerNotif = findViewById(R.id.dividerPermNotif);
        tvPermOverlay = findViewById(R.id.tvPermOverlayStatus);
        tvPermNotif = findViewById(R.id.tvPermNotifStatus);
    }

    private void requestBatteryExemption() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm == null || pm.isIgnoringBatteryOptimizations(getPackageName())) return;
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException ignored) {
        }
    }

    private void requestFullScreenAccess() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT < 34 || nm == null || nm.canUseFullScreenIntent()) return;
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException ignored) {
        }
    }

    /** Ask the user, once per app start, to switch on the service that stops the phone freezing us. */
    private void offerKeepAlive() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (!Prefs.isEnabled(this)) return;
        if (on != null && on.contains("KeepAliveService")) {
            offerNotificationIcons();
            return;
        }
        if (askedKeepAlive) return;
        askedKeepAlive = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.keep_title)
                .setMessage(R.string.keep_body)
                .setPositiveButton(R.string.open_settings, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNeutralButton(R.string.app_info, (d, w) -> startActivity(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton(R.string.not_now, null)
                .show();
    }

    private boolean askedKeepAlive, askedNotifications;

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) offerKeepAlive();
    }

    private void offerNotificationIcons() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (askedNotifications || (on != null && on.contains(getPackageName() + "/"))) return;
        askedNotifications = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.icons_title)
                .setMessage(R.string.icons_body)
                .setPositiveButton(R.string.open_settings, (d, w) ->
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNegativeButton(R.string.not_now, null)
                .show();
    }

    private void setupListeners() {
        previewCard.setOnClickListener(v -> openAodNow());
        findViewById(R.id.btnCustomize).setOnClickListener(v -> startActivity(new Intent(this, EditActivity.class)));
        findViewById(R.id.btnOpenAod).setOnClickListener(v -> openAodNow());
        findViewById(R.id.masterSwitchCard).setOnClickListener(v -> swMaster.toggle());
        swMaster.setOnCheckedChangeListener((b, on) -> {
            if (bindingUi) return;
            Prefs.setEnabled(this, on);
            if (on) {
                requestNotificationPermission();
                AodService.start(this);
                requestBatteryExemption();
                requestFullScreenAccess();
                if (!Settings.canDrawOverlays(this)) {
                    Toast.makeText(this, R.string.overlay_toast,
                            Toast.LENGTH_LONG).show();
                }
            } else {
                AodService.stopAndCloseAod(this);
            }
            syncMasterState();
        });
        findViewById(R.id.btnShowAlways).setOnClickListener(v -> setShowMode(0));
        findViewById(R.id.btnShowTimed).setOnClickListener(v -> setShowMode(1));
        findViewById(R.id.btnShowOff).setOnClickListener(v -> setShowMode(2));
        row(R.id.rowChargingOnly, swCharging, v -> Prefs.setChargingOnly(this, v));
        row(R.id.rowDoubleTap, swDoubleTap, v -> {
            Prefs.setDoubleTapToClose(this, v);
            updateTapHint();
        });
        row(R.id.row24Hour, sw24, v -> {
            Prefs.set24Hour(this, v);
            applyPreview();
        });
        row(R.id.rowShowSeconds, swSeconds, v -> {
            Prefs.setShowSeconds(this, v);
            restartPreviewTicker();
            applyPreview();
        });
        row(R.id.rowShowDate, swDate, v -> {
            Prefs.setShowDate(this, v);
            applyPreview();
        });
        row(R.id.rowShowBattery, swBattery, v -> {
            Prefs.setShowBattery(this, v);
            applyPreview();
        });
        row(R.id.rowBurnIn, swBurnIn, v -> Prefs.setBurnInProtection(this, v));
        btnAuto.setOnClickListener(v -> setOrientationMode(0));
        btnLeft.setOnClickListener(v -> setOrientationMode(1));
        btnRight.setOnClickListener(v -> setOrientationMode(2));
        Switch auto = findViewById(R.id.switchAutoBrightness);
        auto.setChecked(Prefs.isAutoBrightness(this));
        seekBrightness.setEnabled(!auto.isChecked());
        auto.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAutoBrightness(this, checked);
            seekBrightness.setEnabled(!checked);
        });
        seekBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int value = progress + 5;
                tvBrightnessValue.setText(value + "%");
                if (fromUser) Prefs.setBrightness(MainActivity.this, value);
                preview.setAlpha(value / 100f * 0.68f + 0.32f);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        rowOverlay.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()))));
        rowNotif.setOnClickListener(v -> requestOrOpenNotificationSettings());
    }

    private void row(int rowId, Switch sw, Consumer<Boolean> onChange) {
        findViewById(rowId).setOnClickListener(v -> sw.toggle());
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (!bindingUi) onChange.accept(checked);
        });
    }

    private void loadStateToUi() {
        bindingUi = true;
        swMaster.setChecked(Prefs.isEnabled(this));
        swCharging.setChecked(Prefs.isChargingOnly(this));
        swDoubleTap.setChecked(Prefs.isDoubleTapToClose(this));
        sw24.setChecked(Prefs.is24Hour(this));
        swSeconds.setChecked(Prefs.isShowSeconds(this));
        swDate.setChecked(Prefs.isShowDate(this));
        swBattery.setChecked(Prefs.isShowBattery(this));
        swBurnIn.setChecked(Prefs.isBurnInProtection(this));
        int brightness = Prefs.getBrightness(this);
        seekBrightness.setProgress(brightness - 5);
        tvBrightnessValue.setText(brightness + "%");
        bindingUi = false;
        updateTapHint();
        syncMasterState();
        updateOrientationUi();
        updateShowUi();
        applyPreview();
        updatePermissionStatus();
    }

    private void buildFontPicker() {
        LinearLayout row = findViewById(R.id.fontRow);
        row.removeAllViews();
        float d = density();
        int selected = Prefs.getFont(this);
        for (int i = 0; i < FontCache.COUNT; i++) {
            final int index = i;
            TextView t = new TextView(this);
            t.setText(i == 0 ? getString(R.string.font_original) : "12");
            t.setTextSize(i == 0 ? 13f : 24f);
            t.setTypeface(FontCache.pick(this, i, android.graphics.Typeface.DEFAULT));
            t.setGravity(Gravity.CENTER);
            t.setTextColor(0xffffffff);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(14f * d);
            bg.setColor(0xff000000);
            bg.setStroke(Math.round((i == selected ? 2.5f : 1) * d),
                    i == selected ? getColor(R.color.accent_default) : 0x33888899);
            t.setBackground(bg);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(76 * d), Math.round(52 * d));
            p.setMarginEnd(Math.round(8 * d));
            row.addView(t, p);
            t.setOnClickListener(v -> {
                Prefs.setFont(this, index);
                buildFontPicker();
                applyPreview();
            });
        }
    }

    private void applyGlass(View v) {
        if ("glass".equals(v.getTag())) v.setBackground(new GlassDrawable(this, 24));
        else if ("glass_pill".equals(v.getTag())) v.setBackground(new GlassDrawable(this, 20));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyGlass(g.getChildAt(i));
        }
    }

    private void setupAppearance() {
        int[] ids = {R.id.btnThemeSystem, R.id.btnThemeLight, R.id.btnThemeDark};
        for (int i = 0; i < ids.length; i++) {
            final int mode = i;
            TextView b = findViewById(ids[i]);
            styleSegment(b, Prefs.getThemeMode(this) == mode);
            b.setOnClickListener(v -> {
                if (Prefs.getThemeMode(this) == mode) return;
                Prefs.setThemeMode(this, mode);
                recreate();
            });
        }
        boolean arabic = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        TextView language = findViewById(R.id.btnLanguage);
        language.setText(arabic ? "EN" : "ع");
        language.setContentDescription(arabic ? "English" : "العربية");
        language.setOnClickListener(v -> {
            Prefs.setLanguage(this, arabic ? "en" : "ar");
            // Restart the service so its notification changes language too.
            if (Prefs.isEnabled(this)) {
                stopService(new Intent(this, AodService.class));
                AodService.start(this);
            }
            recreate();
        });
    }

    /** 0 always, 1 five seconds, 2 off. */
    private void setShowMode(int mode) {
        Prefs.setAutoOnScreenOff(this, mode != 2);
        Prefs.setTimedShow(this, mode == 1);
        updateShowUi();
        if (mode == 1 && !keepAliveOn()) {
            askedKeepAlive = false;
            offerKeepAlive();
        }
    }

    private void updateShowUi() {
        int mode = !Prefs.isAutoOnScreenOff(this) ? 2 : Prefs.isTimedShow(this) ? 1 : 0;
        styleSegment(findViewById(R.id.btnShowAlways), mode == 0);
        styleSegment(findViewById(R.id.btnShowTimed), mode == 1);
        styleSegment(findViewById(R.id.btnShowOff), mode == 2);
        ((TextView) findViewById(R.id.tvShowHint)).setText(mode == 2 ? R.string.show_hint_off
                : mode == 0 ? R.string.show_hint_always
                : keepAliveOn() ? R.string.show_hint_timed : R.string.show_hint_timed_noacc);
    }

    private boolean keepAliveOn() {
        String on = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(getPackageName() + "/");
    }

    private void updateTapHint() {
        tvTapHint.setText(Prefs.isDoubleTapToClose(this) ? R.string.hint_double : R.string.hint_single);
    }

    private void openAodNow() {
        startActivity(new Intent(this, AodActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void syncMasterState() {
        boolean on = Prefs.isEnabled(this);
        bindingUi = true;
        swMaster.setChecked(on);
        bindingUi = false;
        tvStatusBadge.setText(on ? R.string.badge_on : R.string.badge_off);
        tvStatusBadge.setTextColor(getColor(on ? R.color.status_on_text : R.color.text_secondary));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(12f * density());
        bg.setColor(getColor(on ? R.color.status_active_bg : R.color.segment_track));
        tvStatusBadge.setBackground(bg);
        tvMasterSubtitle.setText(on ? R.string.master_on : R.string.master_off);
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private void buildStylePicker() {
        stylePicker.removeAllViews();
        styleCards.clear();
        styleIds.clear();
        thumbs.clear();
        addHeader(getString(R.string.head_big));
        addRows(new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9});
        addHeader(getString(R.string.head_minimal));
        addRows(new int[]{10, 0});
        addHeader(getString(R.string.head_dial));
        addRows(new int[]{11, 12, 13});
        addHeader(getString(R.string.head_new));
        addRows(new int[]{20, 21, 22, 14, 15, 16, 17, 18, 19});
        updateStyleSelection();
    }

    private void addHeader(String title) {
        float d = density();
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(12f);
        t.setTextColor(getColor(R.color.text_secondary));
        t.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(Math.round(6 * d), Math.round((styleCards.isEmpty() ? 2 : 6) * d), 0, Math.round(8 * d));
        t.setLayoutParams(p);
        stylePicker.addView(t);
    }

    private void addRows(int[] ids) {
        float d = density();
        int gap = Math.round(8 * d), height = Math.round(86 * d);
        for (int i = 0; i < ids.length; i += 2) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = gap;
            line.setLayoutParams(lp);
            for (int j = 0; j < 2; j++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, 1f);
                if (j == 0) p.rightMargin = gap / 2;
                else p.leftMargin = gap / 2;
                if (i + j >= ids.length) {
                    View spacer = new View(this);
                    spacer.setLayoutParams(p);
                    line.addView(spacer);
                    continue;
                }
                int id = ids[i + j];
                FrameLayout card = new FrameLayout(this);
                card.setLayoutParams(p);
                card.setClickable(true);
                card.setFocusable(true);
                ClockStyleView thumb = new ClockStyleView(this);
                thumb.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
                card.addView(thumb);
                TextView name = new TextView(this);
                name.setText(Prefs.STYLE_NAMES[id]);
                name.setTextSize(9f);
                name.setTextColor(Color.argb(145, 220, 225, 235));
                FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-2, -2);
                np.gravity = Gravity.BOTTOM | Gravity.START;
                np.setMargins(Math.round(8 * d), Math.round(5 * d), 0, Math.round(4 * d));
                name.setLayoutParams(np);
                card.addView(name);
                card.setOnClickListener(v -> {
                    Prefs.setClockStyle(this, id);
                    updateStyleSelection();
                    applyPreview();
                    restartPreviewTicker();
                });
                styleCards.add(card);
                styleIds.add(id);
                thumbs.add(thumb);
                line.addView(card);
            }
            stylePicker.addView(line);
        }
    }

    private void updateStyleSelection() {
        float d = density();
        int selected = Prefs.getClockStyle(this);
        for (int i = 0; i < styleCards.size(); i++) {
            boolean on = styleIds.get(i) == selected;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(14f * d);
            bg.setColor(0xff000000);
            bg.setStroke(Math.round((on ? 2.5f : 1) * d), on ? getColor(R.color.accent_default) : 0x33888899);
            styleCards.get(i).setBackground(bg);
        }
    }

    /** First swatch keeps each style's own colours; the rest tint every style. */
    private void buildColorSwatches() {
        swatchRow.removeAllViews();
        float d = density();
        boolean custom = Prefs.isCustomColor(this);
        int selected = custom ? Prefs.getColorIndex(this) : -1;
        for (int i = -1; i < Prefs.PALETTE_COLORS.length; i++) {
            final int index = i;
            int color = i < 0 ? Color.WHITE : Prefs.PALETTE_COLORS[i];
            boolean on = i == selected;
            FrameLayout holder = new FrameLayout(this);
            holder.setLayoutParams(new LinearLayout.LayoutParams(0, Math.round(42 * d), 1f));
            holder.setContentDescription(i < 0 ? "Original style colours" : Prefs.PALETTE_NAMES[i]);
            View ring = new View(this);
            GradientDrawable ringBg = new GradientDrawable();
            ringBg.setShape(GradientDrawable.OVAL);
            ringBg.setColor(on ? Color.argb(30, Color.red(color), Color.green(color), Color.blue(color)) : 0);
            ringBg.setStroke(Math.round((on ? 2.5f : 1f) * d), getColor(on ? R.color.text_primary : R.color.border_subtle));
            ring.setBackground(ringBg);
            holder.addView(ring, new FrameLayout.LayoutParams(Math.round(40 * d), Math.round(40 * d), Gravity.CENTER));
            View dot = new View(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            if (i < 0) {
                dotBg.setGradientType(GradientDrawable.SWEEP_GRADIENT);
                dotBg.setColors(new int[]{0xff38bdf8, 0xff84cc16, 0xffffab40, 0xfffb7185, 0xff9333ea, 0xff38bdf8});
            } else {
                dotBg.setColor(color);
            }
            dot.setBackground(dotBg);
            holder.addView(dot, new FrameLayout.LayoutParams(Math.round(28 * d), Math.round(28 * d), Gravity.CENTER));
            holder.setOnClickListener(v -> {
                Prefs.setCustomColor(this, index >= 0);
                Prefs.setColorIndex(this, Math.max(0, index));
                buildColorSwatches();
                applyPreview();
            });
            swatchRow.addView(holder);
        }
    }

    private void applyPreview() {
        int accent = Prefs.getAccentColor(this);
        int style = Prefs.getClockStyle(this);
        boolean h24 = Prefs.is24Hour(this);
        boolean custom = Prefs.isCustomColor(this);
        preview.setCustomColor(custom);
        preview.configure(style, accent, h24, Prefs.isShowSeconds(this), Prefs.isShowDate(this),
                Prefs.isShowBattery(this), false);
        tvPreviewStyleName.setText(Prefs.STYLE_NAMES[style].toUpperCase());
        for (int i = 0; i < thumbs.size(); i++) {
            thumbs.get(i).setCustomColor(custom);
            thumbs.get(i).configure(styleIds.get(i), accent, h24, false, true, false, true);
        }
        ColorStateList tint = ColorStateList.valueOf(getColor(R.color.accent_default));
        seekBrightness.setProgressTintList(tint);
        seekBrightness.setThumbTintList(tint);
        tvBrightnessValue.setTextColor(getColor(R.color.accent_default));
        preview.setAlpha(Prefs.getBrightness(this) / 100f * 0.68f + 0.32f);
    }

    private void restartPreviewTicker() {
        handler.removeCallbacks(previewTick);
        handler.post(previewTick);
    }

    private void setOrientationMode(int mode) {
        Prefs.setOrientationMode(this, mode);
        updateOrientationUi();
    }

    private void updateOrientationUi() {
        int mode = Prefs.getOrientationMode(this);
        styleSegment(btnAuto, mode == 0);
        styleSegment(btnLeft, mode == 1);
        styleSegment(btnRight, mode == 2);
    }

    private void styleSegment(TextView v, boolean on) {
        if (on) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(9f * density());
            bg.setColor(getColor(R.color.segment_on));
            v.setBackground(bg);
        } else {
            v.setBackground(null);
        }
        v.setTextColor(getColor(on ? R.color.text_primary : R.color.text_secondary));
    }

    private void updatePermissionStatus() {
        badge(tvPermOverlay, Settings.canDrawOverlays(this));
        if (Build.VERSION.SDK_INT >= 33) {
            rowNotif.setVisibility(View.VISIBLE);
            dividerNotif.setVisibility(View.VISIBLE);
            badge(tvPermNotif,
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
        } else {
            rowNotif.setVisibility(View.GONE);
            dividerNotif.setVisibility(View.GONE);
        }
    }

    private void badge(TextView v, boolean granted) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(12f * density());
        v.setText(granted ? R.string.granted : R.string.allow);
        v.setTextColor(getColor(granted ? R.color.status_on_text : R.color.accent_default));
        bg.setColor(getColor(granted ? R.color.status_active_bg : R.color.segment_on));
        if (!granted) bg.setStroke(Math.round(density()), getColor(R.color.border_subtle));
        v.setBackground(bg);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }
    }

    private void requestOrOpenNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && !nm.areNotificationsEnabled()) {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private void updatePreviewBattery(Intent i) {
        int level = i.getIntExtra("level", -1);
        int scale = i.getIntExtra("scale", 100);
        int status = i.getIntExtra("status", -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        int percent = level >= 0 && scale > 0 ? Math.round(level * 100f / scale) : 85;
        preview.setBatteryState(percent, charging);
    }
}
