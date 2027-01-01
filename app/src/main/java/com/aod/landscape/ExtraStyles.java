package com.aod.landscape;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Clock faces 14-19. Each one is sized from the shorter side, so it fits upright and sideways. */
final class ExtraStyles {
    /** Lets the caller move, resize and recolour one element at a time. */
    interface Layers {
        void begin(Canvas c, int element, float px, float py);
        void end(Canvas c);
    }

    private static final int GREY = 0xff9ca3af;
    private static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight",
            "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
            "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty"};
    /** 5x7 dot digits, one row per number, top to bottom. */
    private static final int[][] DOTS = {
            {14, 17, 19, 21, 25, 17, 14}, {4, 12, 4, 4, 4, 4, 14}, {14, 17, 1, 2, 4, 8, 31},
            {31, 2, 4, 2, 1, 17, 14}, {2, 6, 10, 18, 31, 2, 2}, {31, 16, 30, 1, 1, 17, 14},
            {6, 8, 16, 30, 17, 17, 14}, {31, 1, 2, 4, 8, 8, 8}, {14, 17, 17, 14, 17, 17, 14},
            {14, 17, 17, 15, 1, 2, 12}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Canvas c;
    private Layers layers;
    private float w, h;
    private boolean custom, showDate, showBattery, seconds;
    private Typeface picked;
    private int accent, battery;

    void draw(Canvas canvas, Layers layers, int style, float w, float h, Calendar cal, Date now, int hour,
              boolean custom, int accent, boolean showDate, boolean showBattery, int battery, boolean seconds, Typeface picked) {
        this.c = canvas;
        this.layers = layers;
        this.w = w;
        this.h = h;
        this.custom = custom;
        this.accent = accent;
        this.showDate = showDate;
        this.showBattery = showBattery;
        this.battery = battery;
        this.seconds = seconds;
        this.picked = picked;
        int min = cal.get(Calendar.MINUTE);
        String hh = String.format(Locale.US, "%02d", hour);
        String mm = String.format(Locale.US, "%02d", min);
        String date = new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now)
                .toUpperCase(Locale.getDefault());
        switch (style) {
            case 14:
                stacked(hh, mm, date);
                break;
            case 15:
                ring(hh + ":" + mm, cal.get(Calendar.SECOND), min, date);
                break;
            case 16:
                flip(hh, mm, date);
                break;
            case 17:
                words(cal.get(Calendar.HOUR), min, date);
                break;
            case 18:
                dots(hh + mm, date);
                break;
            case 20:
                digitalDial(hh + ":" + mm, date);
                break;
            case 21:
                tallStack(hh, mm, date);
                break;
            case 22:
                leftSide(hh + ":" + mm, date);
                break;
            default:
                poster(hh + ":" + mm, new SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
                        .toUpperCase(Locale.getDefault()), date);
                break;
        }
    }

    private Typeface face(Typeface original) {
        return picked == null ? original : picked;
    }

    private float widthOf(String s, float size, Typeface face) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint.measureText(s);
    }

    /** Battery icon with the level beside it, centred on x. */
    private void cell(float x, float y, float size) {
        if (!showBattery) return;
        String s = battery + "%";
        Typeface f = FontCache.condensed();
        float icon = size * 1.4f, gap = size * 0.35f, left = x - (icon + gap + widthOf(s, size, f)) / 2;
        layers.begin(c, ClockStyleView.BATTERY, x, y - size * 0.35f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x44ffffff);
        rect.set(left, y - size * 0.72f, left + icon, y);
        c.drawRoundRect(rect, size * 0.14f, size * 0.14f, paint);
        paint.setColor(0xffe5e7eb);
        rect.right = left + icon * battery / 100f;
        c.drawRoundRect(rect, size * 0.14f, size * 0.14f, paint);
        text(s, left + icon + gap + widthOf(s, size, f) / 2, y, size, GREY, f);
        layers.end(c);
    }

    private void digitalDial(String time, String date) {
        float u = Math.min(w, h * 1.5f), cx = w / 2, cy = h / 2;
        layers.begin(c, ClockStyleView.TIME, cx, cy - u * 0.06f);
        fitted(time, cx, cy + u * 0.02f, u * 0.27f, u * 0.8f, tone(0xffffffff), face(FontCache.condensed()));
        layers.end(c);
        date(date, cx, cy + u * 0.11f, u * 0.052f);
        cell(cx, cy + u * 0.19f, u * 0.048f);
    }

    private void tallStack(String hh, String mm, String date) {
        float u = Math.min(w, h / 1.3f), cx = w / 2, cy = h / 2;
        Typeface f = face(FontCache.condensed());
        layers.begin(c, ClockStyleView.TIME, cx, cy - u * 0.08f);
        fitted(hh, cx, cy - u * 0.10f, u * 0.40f, u * 0.8f, tone(0xffffffff), f);
        fitted(mm, cx, cy + u * 0.26f, u * 0.40f, u * 0.8f, tone(0xffffffff), f);
        layers.end(c);
        date(date, cx, cy + u * 0.40f, u * 0.055f);
        cell(cx, cy + u * 0.50f, u * 0.05f);
    }

    private void leftSide(String time, String date) {
        float u = Math.min(w, h * 1.5f), cy = h / 2, left = w * 0.08f, size = u * 0.23f;
        Typeface f = face(FontCache.condensed());
        float width = widthOf(time, size, f);
        if (width > w * 0.84f) {
            size *= w * 0.84f / width;
            width = w * 0.84f;
        }
        layers.begin(c, ClockStyleView.TIME, left + width / 2, cy - u * 0.06f);
        text(time, left + width / 2, cy, size, tone(0xffffffff), f);
        layers.end(c);
        float small = u * 0.05f;
        date(date, left + widthOf(date, small, FontCache.condensed()) / 2, cy + u * 0.09f, small);
        cell(left + (small * 1.75f + widthOf(battery + "%", small, FontCache.condensed())) / 2, cy + u * 0.17f, small);
    }

    private int tone(int original) {
        return custom ? accent : original;
    }

    private void text(String s, float x, float y, float size, int color, Typeface face) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(face);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size);
        paint.setColor(color);
        c.drawText(s, x, y, paint);
    }

    /** Text shrunk if needed so it is never wider than max. */
    private void fitted(String s, float x, float y, float size, float max, int color, Typeface face) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        float width = paint.measureText(s);
        text(s, x, y, width > max ? size * max / width : size, color, face);
    }

    private void date(String s, float x, float y, float size) {
        if (!showDate) return;
        layers.begin(c, ClockStyleView.DATE, x, y - size * 0.35f);
        text(s, x, y, size, GREY, FontCache.condensed());
        layers.end(c);
    }

    private void percent(float x, float y, float size) {
        if (!showBattery) return;
        layers.begin(c, ClockStyleView.BATTERY, x, y - size * 0.35f);
        text(battery + "%", x, y, size, GREY, FontCache.condensed());
        layers.end(c);
    }

    private void bar(float x, float y, float width, float height, int color) {
        if (!showBattery) return;
        layers.begin(c, ClockStyleView.BATTERY, x, y);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33ffffff);
        rect.set(x - width / 2, y - height / 2, x + width / 2, y + height / 2);
        c.drawRoundRect(rect, height / 2, height / 2, paint);
        paint.setColor(color);
        rect.right = rect.left + Math.max(height, width * battery / 100f);
        c.drawRoundRect(rect, height / 2, height / 2, paint);
        layers.end(c);
    }

    private void stacked(String hh, String mm, String date) {
        float u = Math.min(w, h / 1.35f), cx = w / 2, cy = h / 2;
        layers.begin(c, ClockStyleView.TIME, cx, cy);
        fitted(hh, cx, cy - u * 0.05f, u * 0.52f, u * 0.9f, tone(0xffffffff), face(FontCache.classicThin()));
        fitted(mm, cx, cy + u * 0.40f, u * 0.52f, u * 0.9f, tone(0xff60a5fa), face(FontCache.classicThin()));
        layers.end(c);
        date(date, cx, cy - u * 0.52f, u * 0.06f);
        percent(cx, cy + u * 0.56f, u * 0.05f);
    }

    private void ring(String time, int sec, int min, String date) {
        float u = Math.min(w, h), cx = w / 2, cy = h / 2, r = u * 0.40f;
        layers.begin(c, ClockStyleView.DIAL, cx, cy);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(u * 0.022f);
        paint.setColor(0x26ffffff);
        c.drawCircle(cx, cy, r, paint);
        paint.setColor(tone(0xff22d3ee));
        rect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(rect, -90, Math.max(1, min * 6), false, paint);
        double a = Math.toRadians(sec * 6 - 90);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffffffff);
        if (seconds) c.drawCircle(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, u * 0.018f, paint);
        layers.end(c);
        layers.begin(c, ClockStyleView.TIME, cx, cy);
        fitted(time, cx, cy + u * 0.065f, u * 0.19f, r * 1.6f, 0xffffffff, face(FontCache.condensed()));
        layers.end(c);
        date(date, cx, cy - u * 0.11f, u * 0.048f);
        percent(cx, cy + u * 0.18f, u * 0.048f);
    }

    private void flip(String hh, String mm, String date) {
        float u = Math.min(w, h * 1.5f), cx = w / 2, cy = h / 2;
        float cw = u * 0.36f, ch = u * 0.40f, gap = u * 0.04f;
        layers.begin(c, ClockStyleView.TIME, cx, cy);
        card(hh, cx - gap / 2 - cw / 2, cy, cw, ch);
        card(mm, cx + gap / 2 + cw / 2, cy, cw, ch);
        layers.end(c);
        date(date, cx, cy - ch / 2 - u * 0.06f, u * 0.045f);
        bar(cx, cy + ch / 2 + u * 0.07f, u * 0.24f, u * 0.016f, tone(0xffffab40));
    }

    private void card(String s, float x, float y, float cw, float ch) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff1c1c22);
        rect.set(x - cw / 2, y - ch / 2, x + cw / 2, y + ch / 2);
        c.drawRoundRect(rect, cw * 0.1f, cw * 0.1f, paint);
        fitted(s, x, y + ch * 0.25f, ch * 0.68f, cw * 0.82f, tone(0xfff5f5f7), face(FontCache.condensed()));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, ch * 0.014f));
        paint.setColor(0xff000000);
        c.drawLine(x - cw / 2, y, x + cw / 2, y, paint);
    }

    private void words(int hour, int min, String date) {
        float u = Math.min(w, h / 1.1f), cx = w / 2, cy = h / 2;
        String first = ONES[hour == 0 ? 12 : hour];
        String second = min == 0 ? "o'clock" : min < 20 ? (min < 10 ? "oh " : "") + ONES[min] : TENS[min / 10];
        String third = min >= 20 && min % 10 != 0 ? ONES[min % 10] : "";
        float size = u * 0.17f, top = third.isEmpty() ? cy - u * 0.04f : cy - u * 0.12f;
        Typeface bold = face(Typeface.create("sans-serif", Typeface.BOLD));
        layers.begin(c, ClockStyleView.TIME, cx, cy);
        fitted(first, cx, top, size, w * 0.9f, tone(0xffff8a80), bold);
        fitted(second, cx, top + size * 1.05f, size, w * 0.9f, 0xfff5f5f7, face(FontCache.classicThin()));
        if (!third.isEmpty()) fitted(third, cx, top + size * 2.1f, size, w * 0.9f, 0xfff5f5f7, face(FontCache.classicThin()));
        layers.end(c);
        date(date, cx, cy - u * 0.36f, u * 0.045f);
        percent(cx, cy + u * 0.42f, u * 0.045f);
    }

    private void dots(String digits, String date) {
        float u = Math.min(w, h * 1.7f), cx = w / 2, cy = h / 2;
        // Four digits of five columns, one column between digits, and three for the colon.
        float pitch = u * 0.9f / 25f, x = cx - pitch * 12.5f, y = cy - pitch * 3.5f;
        layers.begin(c, ClockStyleView.TIME, cx, cy);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) {
            int[] rows = DOTS[digits.charAt(i) - '0'];
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    boolean on = (rows[row] & (16 >> col)) != 0;
                    paint.setColor(on ? tone(0xff69f0ae) : 0x14ffffff);
                    c.drawCircle(x + (col + 0.5f) * pitch, y + (row + 0.5f) * pitch, pitch * 0.38f, paint);
                }
            }
            x += pitch * 6;
            if (i == 1) {
                paint.setColor(tone(0xff69f0ae));
                c.drawCircle(x + pitch * 0.5f, y + pitch * 2.5f, pitch * 0.38f, paint);
                c.drawCircle(x + pitch * 0.5f, y + pitch * 4.5f, pitch * 0.38f, paint);
                x += pitch * 2;
            }
        }
        layers.end(c);
        date(date, cx, y - u * 0.06f, u * 0.045f);
        percent(cx, y + pitch * 7 + u * 0.09f, u * 0.045f);
    }

    private void poster(String time, String weekday, String date) {
        float u = Math.min(w, h * 1.5f), cx = w / 2, cy = h / 2;
        layers.begin(c, ClockStyleView.DATE, cx, cy - u * 0.12f);
        if (showDate) {
            fitted(weekday, cx, cy - u * 0.07f, u * 0.17f, u * 0.88f, tone(0xffa78bfa), FontCache.condensed());
        }
        layers.end(c);
        layers.begin(c, ClockStyleView.TIME, cx, cy + u * 0.06f);
        fitted(time, cx, cy + u * 0.15f, u * 0.24f, u * 0.88f, 0xffffffff,
                face(Typeface.create("sans-serif-black", Typeface.NORMAL)));
        layers.end(c);
        date(new SimpleDateFormat("d MMMM", Locale.getDefault()).format(new Date()), cx, cy + u * 0.24f, u * 0.045f);
        bar(cx, cy + u * 0.30f, u * 0.40f, u * 0.012f, tone(0xffa78bfa));
    }
}
