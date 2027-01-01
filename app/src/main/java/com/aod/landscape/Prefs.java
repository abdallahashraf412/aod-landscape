package com.aod.landscape;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.text.format.DateFormat;

final class Prefs {
    static final String[] STYLE_NAMES = {"Classic Minimal", "Cyber Blue", "Ember Orange", "Chrome Silver",
            "Sunset Script", "Electric Script", "Neon Lime", "Coral Amber", "Mint Cyan", "Violet Slate", "Analog Combo",
            "Bubble Stack", "Chronograph", "Half Dial", "Vertical Stack", "Neon Ring", "Flip Cards", "Word Clock",
            "Dot Matrix", "Poster",
            "Digital Dial", "Tall Stack", "Left Side"};
    static final int[] PALETTE_COLORS = {Color.parseColor("#90CAF9"), Color.parseColor("#FFFFFF"),
            Color.parseColor("#69F0AE"), Color.parseColor("#FFAB40"), Color.parseColor("#FF8A80"), Color.parseColor("#B0B3B8")};
    static final String[] PALETTE_NAMES = {"Ice Blue", "Pure White", "Emerald", "Amber", "Coral", "Minimal Dim"};

    /** True while the AOD screen is showing (stays true when the screen is turned off over it). */
    static volatile boolean isAodOpen = false;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        Context app = c.getApplicationContext();
        return (app != null ? app : c).getSharedPreferences("aod_landscape_prefs", Context.MODE_PRIVATE);
    }

    private static boolean bool(Context c, String k, boolean d) { return sp(c).getBoolean(k, d); }
    private static void put(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    private static void put(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }

    static boolean isEnabled(Context c) { return bool(c, "enabled", false); }
    static void setEnabled(Context c, boolean v) { put(c, "enabled", v); }
    static boolean isAutoOnScreenOff(Context c) { return bool(c, "auto_screen_off", true); }
    static void setAutoOnScreenOff(Context c, boolean v) { put(c, "auto_screen_off", v); }
    static boolean isTimedShow(Context c) { return bool(c, "timed_show", false); }
    static void setTimedShow(Context c, boolean v) { put(c, "timed_show", v); }
    static int getThemeMode(Context c) { return sp(c).getInt("theme_mode", 0); }
    static void setThemeMode(Context c, int v) { put(c, "theme_mode", v); }
    static String getLanguage(Context c) { return sp(c).getString("language", ""); }
    static void setLanguage(Context c, String v) { sp(c).edit().putString("language", v).apply(); }
    static boolean isChargingOnly(Context c) { return bool(c, "charging_only", false); }
    static void setChargingOnly(Context c, boolean v) { put(c, "charging_only", v); }
    static boolean isDoubleTapToClose(Context c) { return bool(c, "double_tap_close", true); }
    static void setDoubleTapToClose(Context c, boolean v) { put(c, "double_tap_close", v); }
    static boolean isShowSeconds(Context c) { return bool(c, "show_seconds", false); }
    static void setShowSeconds(Context c, boolean v) { put(c, "show_seconds", v); }
    static boolean isShowDate(Context c) { return bool(c, "show_date", true); }
    static void setShowDate(Context c, boolean v) { put(c, "show_date", v); }
    static boolean isShowBattery(Context c) { return bool(c, "show_battery", true); }
    static void setShowBattery(Context c, boolean v) { put(c, "show_battery", v); }
    static boolean isBurnInProtection(Context c) { return bool(c, "burn_in", true); }
    static void setBurnInProtection(Context c, boolean v) { put(c, "burn_in", v); }
    static boolean isCustomColor(Context c) { return bool(c, "custom_color", false); }
    static void setCustomColor(Context c, boolean v) { put(c, "custom_color", v); }

    static boolean is24Hour(Context c) {
        return sp(c).contains("use_24h") ? bool(c, "use_24h", false) : DateFormat.is24HourFormat(c);
    }
    static void set24Hour(Context c, boolean v) { put(c, "use_24h", v); }

    static boolean isAutoBrightness(Context c) { return sp(c).getBoolean("auto_brightness", true); }
    static void setAutoBrightness(Context c, boolean v) { sp(c).edit().putBoolean("auto_brightness", v).apply(); }

    static int getBrightness(Context c) { return Math.max(5, Math.min(100, sp(c).getInt("brightness", 45))); }
    static void setBrightness(Context c, int v) { put(c, "brightness", Math.max(5, Math.min(100, v))); }

    static int getClockStyle(Context c) {
        int v = sp(c).getInt("clock_style", 0);
        return v < 0 || v >= STYLE_NAMES.length ? 0 : v;
    }
    static void setClockStyle(Context c, int v) { put(c, "clock_style", v < 0 || v >= STYLE_NAMES.length ? 0 : v); }

    // Per-element layout: size and colour belong to the style, position also to the orientation.
    private static String element(int style, int element) { return "el_" + style + "_" + element; }
    private static String position(int style, int element, boolean portrait) {
        return element(style, element) + (portrait ? "_p" : "_l");
    }
    static float getElementX(Context c, int style, int element, boolean portrait) {
        return sp(c).getFloat(position(style, element, portrait) + "x", 0f);
    }
    static float getElementY(Context c, int style, int element, boolean portrait) {
        return sp(c).getFloat(position(style, element, portrait) + "y", 0f);
    }
    static void setElementPosition(Context c, int style, int element, boolean portrait, float x, float y) {
        sp(c).edit().putFloat(position(style, element, portrait) + "x", x)
                .putFloat(position(style, element, portrait) + "y", y).apply();
    }
    static float getElementScale(Context c, int style, int element) {
        return sp(c).getFloat(element(style, element) + "s", 1f);
    }
    static void setElementScale(Context c, int style, int element, float v) {
        sp(c).edit().putFloat(element(style, element) + "s", v).apply();
    }
    /** 0 keeps the style's own colour. */
    static int getElementColor(Context c, int style, int element) { return sp(c).getInt(element(style, element) + "c", 0); }
    static void setElementColor(Context c, int style, int element, int v) { put(c, element(style, element) + "c", v); }
    static void resetElement(Context c, int style, int element) {
        SharedPreferences.Editor e = sp(c).edit();
        e.remove(element(style, element) + "s").remove(element(style, element) + "c");
        for (boolean portrait : new boolean[]{true, false}) {
            e.remove(position(style, element, portrait) + "x").remove(position(style, element, portrait) + "y");
        }
        e.apply();
    }

    static int getFont(Context c) { return sp(c).getInt("clock_font", 0); }
    static void setFont(Context c, int v) { put(c, "clock_font", v); }

    static int getColorIndex(Context c) {
        int v = sp(c).getInt("color_index", 0);
        return v < 0 || v >= PALETTE_COLORS.length ? 0 : v;
    }
    static void setColorIndex(Context c, int v) { put(c, "color_index", v < 0 || v >= PALETTE_COLORS.length ? 0 : v); }
    static int getAccentColor(Context c) { return PALETTE_COLORS[getColorIndex(c)]; }

    static int getOrientationMode(Context c) { return sp(c).getInt("orientation_mode", 0); }
    static void setOrientationMode(Context c, int v) { put(c, "orientation_mode", v); }
    static int toScreenOrientation(int mode) {
        if (mode == 1) return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if (mode == 2) return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR;
    }
}
