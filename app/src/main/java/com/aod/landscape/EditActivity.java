package com.aod.landscape;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Drag the selected part of the clock anywhere; pick its size and colour in the panel. */
public class EditActivity extends Activity {
    private static final int[] COLORS = {0, 0xffffffff, 0xff9ca3af, 0xff90caf9, 0xff3b82f6, 0xff22d3ee,
            0xff69f0ae, 0xffa3e635, 0xffffeb3b, 0xffffab40, 0xffff5252, 0xfff472b6, 0xffa78bfa};
    private static final int[] NAMES = {R.string.el_time, R.string.el_date, R.string.el_battery,
            R.string.el_dial, R.string.el_greeting, R.string.el_notifications};

    private ClockStyleView clock;
    private LinearLayout icons, panel, chips, swatches;
    private View colorScroll;
    private TextView sizeValue;
    private SeekBar size;
    private int style, selected;
    private float downX, downY, startX, startY;
    private Guides guides;

    /** Centre lines and thirds while dragging; the line an element snaps to lights up. */
    private static final class Guides extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint();
        float snapX = -1, snapY = -1;

        Guides(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            paint.setStrokeWidth(d);
            paint.setColor(0x22ffffff);
            for (int i = 1; i < 3; i++) {
                c.drawLine(w * i / 3, 0, w * i / 3, h, paint);
                c.drawLine(0, h * i / 3, w, h * i / 3, paint);
            }
            paint.setColor(0x66ffffff);
            c.drawLine(w / 2, 0, w / 2, h, paint);
            c.drawLine(0, h / 2, w, h / 2, paint);
            paint.setStrokeWidth(2 * d);
            paint.setColor(0xff22d3ee);
            if (snapX >= 0) c.drawLine(snapX, 0, snapX, h, paint);
            if (snapY >= 0) c.drawLine(0, snapY, w, snapY, paint);
        }
    }

    /** Centre of an element before the user's offset, in screen pixels. */
    private float[] base(int element) {
        if (element != ClockStyleView.NOTIFICATIONS) return clock.centre(element);
        return new float[]{icons.getLeft() + icons.getWidth() / 2f, icons.getTop() + icons.getHeight() / 2f};
    }

    /** The nearest guide within reach: the screen's middle or another element's centre; else -1. */
    private float snap(float value, int axis, boolean portrait) {
        float extent = axis == 0 ? clock.getWidth() : clock.getHeight();
        float best = -1, reach = dp(10);
        if (Math.abs(value - extent / 2) < reach) {
            best = extent / 2;
            reach = Math.abs(value - best);
        }
        for (int element : ClockStyleView.elements(style)) {
            float[] b = element == selected ? null : base(element);
            if (b == null) continue;
            float offset = axis == 0 ? Prefs.getElementX(this, style, element, portrait)
                    : Prefs.getElementY(this, style, element, portrait);
            float other = b[axis] + offset * extent;
            if (Math.abs(value - other) < reach) {
                best = other;
                reach = Math.abs(value - other);
            }
        }
        return best;
    }

    /** Put every element on the vertical middle line, keeping its height. */
    private void centreAll() {
        boolean portrait = clock.getHeight() > clock.getWidth();
        for (int element : ClockStyleView.elements(style)) {
            float[] b = base(element);
            if (b == null) continue;
            Prefs.setElementPosition(this, style, element, portrait, (clock.getWidth() / 2f - b[0]) / clock.getWidth(),
                    Prefs.getElementY(this, style, element, portrait));
        }
        redraw();
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(UiContext.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        setRequestedOrientation(Prefs.toScreenOrientation(Prefs.getOrientationMode(this)));
        style = Prefs.getClockStyle(this);
        selected = state != null ? state.getInt("selected") : ClockStyleView.elements(style)[0];
        build();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("selected", selected);
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        refresh();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) return;
        // Same full screen as the real clock, so positions match.
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        refresh();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        clock = new ClockStyleView(this);
        clock.setCustomColor(Prefs.isCustomColor(this));
        clock.configure(style, Prefs.getAccentColor(this), Prefs.is24Hour(this), Prefs.isShowSeconds(this),
                Prefs.isShowDate(this), Prefs.isShowBattery(this), false);
        root.addView(clock, new FrameLayout.LayoutParams(-1, -1));

        icons = new LinearLayout(this);
        for (int i = 0; i < 3; i++) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.mipmap.ic_launcher);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(30), dp(30));
            p.setMargins(dp(7), 0, dp(7), 0);
            icons.addView(icon, p);
        }
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ip.bottomMargin = dp(48);
        root.addView(icons, ip);

        guides = new Guides(this);
        guides.setVisibility(View.INVISIBLE);
        root.addView(guides, new FrameLayout.LayoutParams(-1, -1));

        // Catches drags on the whole screen.
        View touch = new View(this);
        touch.setOnTouchListener((v, e) -> drag(e));
        root.addView(touch, new FrameLayout.LayoutParams(-1, -1));

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(getResources().getConfiguration().getLayoutDirection());
        panel.setPadding(dp(14), dp(10), dp(14), dp(10));
        panel.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xe01c1c24);
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), 0x55ffffff);
        panel.setBackground(bg);

        chips = new LinearLayout(this);
        panel.addView(scroll(chips));

        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.addView(text(getString(R.string.edit_size)));
        size = new SeekBar(this);
        size.setMax(200);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                sizeValue.setText((progress + 50) + "%");
                if (!fromUser) return;
                Prefs.setElementScale(EditActivity.this, style, selected, (progress + 50) / 100f);
                redraw();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        sizeRow.addView(size, new LinearLayout.LayoutParams(0, dp(40), 1f));
        sizeValue = text("100%");
        sizeRow.addView(sizeValue);
        panel.addView(sizeRow);

        swatches = new LinearLayout(this);
        colorScroll = scroll(swatches);
        panel.addView(colorScroll);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        buttons.addView(button(R.string.edit_reset, false, v -> {
            Prefs.resetElement(this, style, selected);
            refresh();
        }));
        buttons.addView(button(R.string.edit_centre, false, v -> centreAll()));
        buttons.addView(button(R.string.edit_done, true, v -> finish()));
        panel.addView(buttons);

        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(360), -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pp.setMargins(dp(10), 0, dp(10), dp(10));
        root.addView(panel, pp);
        setContentView(root);
        refresh();
    }

    private View scroll(LinearLayout content) {
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.addView(content);
        return s;
    }

    private TextView text(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(Color.WHITE);
        t.setTextSize(12f);
        return t;
    }

    private TextView button(int label, boolean strong, View.OnClickListener onClick) {
        TextView t = text(getString(label));
        t.setTextSize(13f);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(strong ? 0xff3b82f6 : 0x33ffffff);
        t.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(dp(4), dp(4), dp(4), 0);
        t.setLayoutParams(p);
        t.setOnClickListener(onClick);
        return t;
    }

    private boolean drag(MotionEvent e) {
        boolean portrait = clock.getHeight() > clock.getWidth();
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            startX = Prefs.getElementX(this, style, selected, portrait);
            startY = Prefs.getElementY(this, style, selected, portrait);
            // Get the panel out of the way while moving.
            panel.setAlpha(0.15f);
            guides.snapX = guides.snapY = -1;
            guides.setVisibility(View.VISIBLE);
            guides.invalidate();
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            float x = startX + (e.getX() - downX) / Math.max(1, clock.getWidth());
            float y = startY + (e.getY() - downY) / Math.max(1, clock.getHeight());
            float[] b = base(selected);
            if (b != null) {
                float sx = snap(b[0] + x * clock.getWidth(), 0, portrait);
                float sy = snap(b[1] + y * clock.getHeight(), 1, portrait);
                if (sx >= 0) x = (sx - b[0]) / clock.getWidth();
                if (sy >= 0) y = (sy - b[1]) / clock.getHeight();
                guides.snapX = sx;
                guides.snapY = sy;
                guides.invalidate();
            }
            Prefs.setElementPosition(this, style, selected, portrait,
                    Math.max(-0.7f, Math.min(0.7f, x)), Math.max(-0.9f, Math.min(0.9f, y)));
            redraw();
        } else {
            panel.setAlpha(1f);
            guides.setVisibility(View.INVISIBLE);
        }
        return true;
    }

    private void redraw() {
        clock.invalidate();
        NotificationPlacement.apply(icons, clock);
    }

    /** Rebuild the chips, slider and swatches for the selected element. */
    private void refresh() {
        chips.removeAllViews();
        for (int element : ClockStyleView.elements(style)) {
            chips.addView(button(NAMES[element], element == selected, v -> {
                selected = element;
                refresh();
            }));
        }
        int progress = Math.round(Prefs.getElementScale(this, style, selected) * 100) - 50;
        size.setProgress(progress);
        sizeValue.setText((progress + 50) + "%");
        colorScroll.setVisibility(selected == ClockStyleView.NOTIFICATIONS ? View.GONE : View.VISIBLE);
        swatches.removeAllViews();
        int current = Prefs.getElementColor(this, style, selected);
        for (int color : COLORS) {
            View dot = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            if (color == 0) {
                bg.setGradientType(GradientDrawable.SWEEP_GRADIENT);
                bg.setColors(new int[]{0xff38bdf8, 0xff84cc16, 0xffffab40, 0xfffb7185, 0xff9333ea, 0xff38bdf8});
            } else {
                bg.setColor(color);
            }
            if (color == current) bg.setStroke(dp(3), color == 0xffffffff ? 0xff3b82f6 : Color.WHITE);
            dot.setBackground(bg);
            dot.setOnClickListener(v -> {
                Prefs.setElementColor(this, style, selected, color);
                refresh();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(30), dp(30));
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            swatches.addView(dot, p);
        }
        clock.post(this::redraw);
    }
}
