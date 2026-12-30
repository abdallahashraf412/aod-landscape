package com.aod.landscape;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.text.format.DateFormat;

public final class Prefs {

    private static final String PREF_NAME = "aod_landscape_prefs";

    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_AUTO_SCREEN_OFF = "auto_screen_off";
    private static final String KEY_LANDSCAPE_ONLY = "landscape_only";
    private static final String KEY_CHARGING_ONLY = "charging_only";
    private static final String KEY_DOUBLE_TAP_CLOSE = "double_tap_close";
    private static final String KEY_USE_24H = "use_24h";
    private static final String KEY_SHOW_SECONDS = "show_seconds";
    private static final String KEY_SHOW_DATE = "show_date";
    private static final String KEY_SHOW_BATTERY = "show_battery";
    private static final String KEY_BURN_IN = "burn_in";
    private static final String KEY_BRIGHTNESS = "brightness";
    private static final String KEY_COLOR_INDEX = "color_index";
    private static final String KEY_ORIENTATION_MODE = "orientation_mode";
    private static final String KEY_CLOCK_STYLE = "clock_style";

    public static final int ORIENT_AUTO = 0;
    public static final int ORIENT_LEFT = 1;
    public static final int ORIENT_RIGHT = 2;

    public static final int STYLE_CLASSIC = 0;
    public static final int STYLE_CYBER_BLUE = 1;
    public static final int STYLE_EMBER_ORANGE = 2;
    public static final int STYLE_CHROME_SILVER = 3;
    public static final int STYLE_SUNSET_SCRIPT = 4;
    public static final int STYLE_ELECTRIC_SCRIPT = 5;
    public static final int STYLE_NEON_LIME_SCRIPT = 6;
    public static final int STYLE_BLOCKS_CORAL = 7;
    public static final int STYLE_BLOCKS_MINT = 8;
    public static final int STYLE_BLOCKS_VIOLET = 9;
    public static final int STYLE_ANALOG_COMBO = 10;
    public static final int STYLE_COUNT = 11;

    public static final String[] STYLE_NAMES = new String[] {
        "Classic Minimal",
        "Cyber Blue",
        "Ember Orange",
        "Chrome Silver",
        "Sunset Script",
        "Electric Script",
        "Neon Lime",
        "Coral Amber",
        "Mint Cyan",
        "Violet Slate",
        "Analog Combo"
    };

    public static final String ACTION_CLOSE_AOD = "com.aod.landscape.ACTION_CLOSE_AOD";
    public static final String ACTION_STATE_CHANGED = "com.aod.landscape.ACTION_STATE_CHANGED";

    public static final int[] PALETTE_COLORS = new int[] {
        Color.parseColor("#90CAF9"), // Ice Blue (default)
        Color.parseColor("#FFFFFF"), // Pure White
        Color.parseColor("#69F0AE"), // Soft Emerald
        Color.parseColor("#FFAB40"), // Warm Amber
        Color.parseColor("#FF8A80"), // Rose Coral
        Color.parseColor("#B0B3B8")  // Minimal Dim
    };

    public static final String[] PALETTE_NAMES = new String[] {
        "Ice Blue", "Pure White", "Emerald", "Amber", "Coral", "Minimal Dim"
    };

    public static volatile boolean isAodOpen = false;

    private Prefs() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_ENABLED, value).apply();
    }

    public static boolean isAutoOnScreenOff(Context ctx) {
        return sp(ctx).getBoolean(KEY_AUTO_SCREEN_OFF, true);
    }

    public static void setAutoOnScreenOff(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_AUTO_SCREEN_OFF, value).apply();
    }

    public static boolean isLandscapeOnly(Context ctx) {
        return sp(ctx).getBoolean(KEY_LANDSCAPE_ONLY, false);
    }

    public static void setLandscapeOnly(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_LANDSCAPE_ONLY, value).apply();
    }

    public static boolean isChargingOnly(Context ctx) {
        return sp(ctx).getBoolean(KEY_CHARGING_ONLY, false);
    }

    public static void setChargingOnly(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_CHARGING_ONLY, value).apply();
    }

    public static boolean isDoubleTapToClose(Context ctx) {
        return sp(ctx).getBoolean(KEY_DOUBLE_TAP_CLOSE, true);
    }

    public static void setDoubleTapToClose(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_DOUBLE_TAP_CLOSE, value).apply();
    }

    public static boolean is24Hour(Context ctx) {
        SharedPreferences prefs = sp(ctx);
        if (!prefs.contains(KEY_USE_24H)) {
            return DateFormat.is24HourFormat(ctx);
        }
        return prefs.getBoolean(KEY_USE_24H, false);
    }

    public static void set24Hour(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_USE_24H, value).apply();
    }

    public static boolean isShowSeconds(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_SECONDS, false);
    }

    public static void setShowSeconds(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_SHOW_SECONDS, value).apply();
    }

    public static boolean isShowDate(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_DATE, true);
    }

    public static void setShowDate(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_SHOW_DATE, value).apply();
    }

    public static boolean isShowBattery(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_BATTERY, true);
    }

    public static void setShowBattery(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_SHOW_BATTERY, value).apply();
    }

    public static boolean isBurnInProtection(Context ctx) {
        return sp(ctx).getBoolean(KEY_BURN_IN, true);
    }

    public static void setBurnInProtection(Context ctx, boolean value) {
        sp(ctx).edit().putBoolean(KEY_BURN_IN, value).apply();
    }

    public static int getBrightness(Context ctx) {
        int val = sp(ctx).getInt(KEY_BRIGHTNESS, 45);
        return Math.max(5, Math.min(100, val));
    }

    public static void setBrightness(Context ctx, int value) {
        int clamped = Math.max(5, Math.min(100, value));
        sp(ctx).edit().putInt(KEY_BRIGHTNESS, clamped).apply();
    }

    public static int getColorIndex(Context ctx) {
        int idx = sp(ctx).getInt(KEY_COLOR_INDEX, 0);
        if (idx < 0 || idx >= PALETTE_COLORS.length) return 0;
        return idx;
    }

    public static void setColorIndex(Context ctx, int index) {
        if (index < 0 || index >= PALETTE_COLORS.length) index = 0;
        sp(ctx).edit().putInt(KEY_COLOR_INDEX, index).apply();
    }

    public static int getAccentColor(Context ctx) {
        return PALETTE_COLORS[getColorIndex(ctx)];
    }

    public static int getOrientationMode(Context ctx) {
        return sp(ctx).getInt(KEY_ORIENTATION_MODE, ORIENT_AUTO);
    }

    public static void setOrientationMode(Context ctx, int mode) {
        sp(ctx).edit().putInt(KEY_ORIENTATION_MODE, mode).apply();
    }

    public static int getClockStyle(Context ctx) {
        int style = sp(ctx).getInt(KEY_CLOCK_STYLE, STYLE_CLASSIC);
        if (style < 0 || style >= STYLE_COUNT) return STYLE_CLASSIC;
        return style;
    }

    public static void setClockStyle(Context ctx, int style) {
        if (style < 0 || style >= STYLE_COUNT) style = STYLE_CLASSIC;
        sp(ctx).edit().putInt(KEY_CLOCK_STYLE, style).apply();
    }

    public static int toScreenOrientation(int mode) {
        switch (mode) {
            case ORIENT_LEFT:
                return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
            case ORIENT_RIGHT:
                return ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE;
            case ORIENT_AUTO:
            default:
                return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
        }
    }
}
