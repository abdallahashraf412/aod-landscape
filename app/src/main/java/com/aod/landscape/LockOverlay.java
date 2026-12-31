package com.aod.landscape;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * Experimental: draws the clock over the lock screen without replacing it, leaving a hole over
 * the fingerprint sensor so the system's own fingerprint unlock keeps working. Touches pass through.
 */
final class LockOverlay {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AccessibilityService service;
    private Panel panel;

    LockOverlay(AccessibilityService service) {
        this.service = service;
    }

    boolean isShowing() {
        return panel != null;
    }

    @SuppressWarnings("deprecation")
    void show() {
        if (panel != null) return;
        Panel next = new Panel(service);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        p.screenBrightness = Math.max(0.02f, Prefs.getBrightness(service) / 100f);
        try {
            ((WindowManager) service.getSystemService(Context.WINDOW_SERVICE)).addView(next, p);
        } catch (RuntimeException e) {
            EventLog.add(service, "overlay failed: " + e.getClass().getSimpleName());
            return;
        }
        panel = next;
        PowerManager pm = (PowerManager) service.getSystemService(Context.POWER_SERVICE);
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "aod:overlay").acquire(3000);
        handler.post(tick);
        EventLog.add(service, "lock overlay shown");
    }

    void hide() {
        if (panel == null) return;
        handler.removeCallbacks(tick);
        ((WindowManager) service.getSystemService(Context.WINDOW_SERVICE)).removeView(panel);
        panel = null;
        EventLog.add(service, "lock overlay hidden");
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (panel == null) return;
            panel.clock.tick();
            handler.postDelayed(this, 1000);
        }
    };

    private static final class Panel extends FrameLayout {
        final ClockStyleView clock;
        private final Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);

        Panel(Context c) {
            super(c);
            setWillNotDraw(false);
            clock = new ClockStyleView(c);
            clock.setCustomColor(Prefs.isCustomColor(c));
            clock.configure(Prefs.getClockStyle(c), Prefs.getAccentColor(c), Prefs.is24Hour(c),
                    Prefs.isShowSeconds(c), Prefs.isShowDate(c), Prefs.isShowBattery(c), false);
            android.os.BatteryManager battery = (android.os.BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            clock.setBatteryState(battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY),
                    battery.isCharging());
            addView(clock, new LayoutParams(-1, -1));
            hole.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            int layer = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
            canvas.drawColor(Color.BLACK);
            super.dispatchDraw(canvas);
            canvas.drawCircle(getWidth() * 0.5f, getHeight() * 0.86f, getWidth() * 0.11f, hole);
            canvas.restoreToCount(layer);
        }
    }
}
