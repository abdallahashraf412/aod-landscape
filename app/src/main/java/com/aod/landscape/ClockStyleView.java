package com.aod.landscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Draws all eleven clock faces. Styles: 0 classic, 1-3 wide, 4-6 script, 7-9 blocks, 10 analog. */
public class ClockStyleView extends View implements ExtraStyles.Layers {
    private final ExtraStyles extra = new ExtraStyles();

    private static final int WHITE_RGB = 255;

    /** Parts of a clock face that can be moved, resized and recoloured one by one. */
    static final int TIME = 0, DATE = 1, BATTERY = 2, DIAL = 3, GREETING = 4, NOTIFICATIONS = 5;

    static int[] elements(int style) {
        switch (style) {
            case 10: return new int[]{TIME, DATE, DIAL, GREETING, NOTIFICATIONS};
            case 11: return new int[]{TIME, DATE, NOTIFICATIONS};
            case 12: return new int[]{DIAL, BATTERY, DATE, NOTIFICATIONS};
            case 13: return new int[]{TIME, DIAL, DATE, NOTIFICATIONS};
            case 15: return new int[]{TIME, DATE, BATTERY, DIAL, NOTIFICATIONS};
            default: return new int[]{TIME, DATE, BATTERY, NOTIFICATIONS};
        }
    }

    private int layerCount;
    /** Where each element's centre was last drawn, before the user's offset; NaN if not drawn. */
    private final float[] centreX = new float[6], centreY = new float[6];
    private float boxTop;

    float[] centre(int element) {
        return Float.isNaN(centreX[element]) ? null : new float[]{centreX[element], centreY[element]};
    }

    private Typeface face(Typeface original) {
        return FontCache.pick(getContext(), Prefs.getFont(getContext()), original);
    }
    private boolean tinted;

    private int style;
    private int accentColor = Color.parseColor("#90CAF9");
    private boolean customColor, use24Hour, showSeconds, thumbnail, batteryCharging;
    private boolean showDate = true, showBattery = true;
    private int batteryPercent = 85;

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shapePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path digitPath = new Path();
    private final Rect bounds = new Rect();
    private final RectF rect = new RectF();
    private final Calendar cal = Calendar.getInstance();
    private final Date now = new Date();
    private final SimpleDateFormat dateFull = new SimpleDateFormat("EEEE · MMMM d", Locale.getDefault());
    private final SimpleDateFormat dateShort = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private final SimpleDateFormat amPm = new SimpleDateFormat("a", Locale.getDefault());

    public ClockStyleView(Context context) {
        this(context, null);
    }

    public ClockStyleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextAlign(Paint.Align.CENTER);
        holePaint.setColor(Color.BLACK);
        holePaint.setStyle(Paint.Style.FILL);
    }

    void configure(int style, int accent, boolean use24, boolean seconds, boolean date, boolean battery, boolean thumb) {
        this.style = style;
        accentColor = accent;
        use24Hour = use24;
        showSeconds = seconds;
        showDate = date;
        showBattery = battery;
        thumbnail = thumb;
        invalidate();
    }

    /** When set, the accent colour replaces each style's own colours. */
    void setCustomColor(boolean custom) {
        customColor = custom;
        invalidate();
    }

    void setBatteryState(int percent, boolean charging) {
        batteryPercent = Math.max(0, Math.min(100, percent));
        batteryCharging = charging;
        invalidate();
    }

    void tick() {
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        // Styles are laid out for a wide box: when upright, draw in a centred one.
        c.save();
        boxTop = 0f;
        java.util.Arrays.fill(centreX, Float.NaN);
        if (!thumbnail && h > w && style < 11) {
            float box = w * 0.7f;
            boxTop = (h - box) * 0.5f;
            c.translate(0f, boxTop);
            h = box;
        }
        long t = System.currentTimeMillis();
        cal.setTimeInMillis(t);
        now.setTime(t);
        int hourOfDay = cal.get(Calendar.HOUR_OF_DAY);
        int hour12 = cal.get(Calendar.HOUR) == 0 ? 12 : cal.get(Calendar.HOUR);
        int hour = use24Hour ? hourOfDay : hour12;
        int min = cal.get(Calendar.MINUTE);
        int sec = cal.get(Calendar.SECOND);

        switch (style) {
            case 1:
                drawWide(c, w, h, hour, min, sec, colors(0xffe0f7ff, 0xff38bdf8, 0xff1d4ed8, 0xff60a5fa), glow(0x5538bdf8));
                break;
            case 2:
                drawWide(c, w, h, hour, min, sec, colors(0xffffe5c2, 0xffff7a33, 0xff9a1b10, 0xffff9f43), glow(0x55ff6b2b));
                break;
            case 3:
                drawWide(c, w, h, hour, min, sec, colors(0xffffffff, 0xffdde3ea, 0xff5c6672, 0xfff4f6f8), glow(0x33ffffff));
                break;
            case 4:
                drawScript(c, w, h, hour, min, sec, colors(0xfffed7aa, 0xfffb7185, 0xff9333ea, 0xfffb923c), glow(0x44fb7185));
                break;
            case 5:
                drawScript(c, w, h, hour, min, sec, colors(0xff2563eb, 0xff38bdf8, 0xffe0f2fe, 0xff60a5fa), glow(0x4438bdf8));
                break;
            case 6:
                drawScript(c, w, h, hour, min, sec, colors(0xffd9f99d, 0xff84cc16, 0xff16a34a, 0xffbef264), glow(0x4484cc16));
                break;
            case 7:
                drawBlocks(c, w, h, hour, min, sec, pairs(new int[][]{{0xffff9b85, 0xffe53935},
                        {0xff9aa5b1, 0xff2d3748}, {0xfffcd34d, 0xffd97706}, {0xff94a3b8, 0xff475569}}));
                break;
            case 8:
                drawBlocks(c, w, h, hour, min, sec, pairs(new int[][]{{0xff6ee7b7, 0xff0f766e},
                        {0xff9aa5b1, 0xff2d3748}, {0xff38bdf8, 0xff0369a1}, {0xff94a3b8, 0xff334155}}));
                break;
            case 9:
                drawBlocks(c, w, h, hour, min, sec, pairs(new int[][]{{0xffa78bfa, 0xff4338ca},
                        {0xffcbd5e1, 0xff334155}, {0xff818cf8, 0xff4f46e5}, {0xff94a3b8, 0xff334155}}));
                break;
            case 10:
                drawAnalog(c, w, h, hourOfDay, hour, min, sec);
                break;
            case 11:
                drawBubble(c, w, h, hour, min);
                break;
            case 12:
                drawChrono(c, w, h, hour, min, sec);
                break;
            case 13:
                drawHalfDial(c, w, h, hour, min, sec);
                break;
            case 14:
            case 15:
            case 16:
            case 17:
            case 18:
            case 19:
            case 20:
            case 21:
            case 22:
                extra.draw(c, this, style, w, h, cal, now, hour, customColor, accentColor,
                        showDate, !thumbnail && showBattery, batteryPercent, showSeconds || thumbnail,
                        Prefs.getFont(getContext()) == 0 ? null : face(null));
                break;
            default:
                drawClassic(c, w, h, hour, min, sec);
                break;
        }
        c.restore();
    }

    // ---- per-element placement ----

    /** Apply the user's offset, size and colour to what is drawn until end(); (px, py) is the element's centre. */
    @Override
    public void begin(Canvas c, int element, float px, float py) {
        layerCount = c.getSaveCount();
        c.save();
        if (thumbnail) return;
        centreX[element] = px;
        centreY[element] = py + boxTop;
        Context context = getContext();
        boolean portrait = getHeight() > getWidth();
        c.translate(Prefs.getElementX(context, style, element, portrait) * getWidth(),
                Prefs.getElementY(context, style, element, portrait) * getHeight());
        float scale = Prefs.getElementScale(context, style, element);
        c.scale(scale, scale, px, py);
        int color = Prefs.getElementColor(context, style, element);
        if (color == 0) return;
        Paint tint = new Paint();
        tint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        c.saveLayer(null, tint);
        tinted = true;
    }

    @Override
    public void end(Canvas c) {
        c.restoreToCount(layerCount);
        tinted = false;
    }

    /** Black cut-outs must become real holes when the element is recoloured. */
    private void punch(Paint p, boolean on) {
        p.setXfermode(on && tinted ? new PorterDuffXfermode(PorterDuff.Mode.CLEAR) : null);
    }

    // ---- colour helpers ----

    private static int mix(int color, int target, float f) {
        return Color.rgb(Math.round(Color.red(color) + (Color.red(target) - Color.red(color)) * f),
                Math.round(Color.green(color) + (Color.green(target) - Color.green(color)) * f),
                Math.round(Color.blue(color) + (Color.blue(target) - Color.blue(color)) * f));
    }

    private int[] colors(int... original) {
        if (!customColor) return original;
        return new int[]{mix(accentColor, Color.WHITE, 0.8f), accentColor,
                mix(accentColor, Color.BLACK, 0.45f), mix(accentColor, Color.WHITE, 0.2f)};
    }

    private int glow(int original) {
        return customColor ? (accentColor & 0x00ffffff) | (original & 0xff000000) : original;
    }

    private int[][] pairs(int[][] original) {
        if (!customColor) return original;
        return new int[][]{
                {mix(accentColor, Color.WHITE, 0.35f), mix(accentColor, Color.BLACK, 0.15f)},
                {0xff9aa5b1, 0xff2d3748},
                {mix(accentColor, Color.WHITE, 0.15f), mix(accentColor, Color.BLACK, 0.35f)},
                {0xff94a3b8, 0xff334155}};
    }

    // ---- shared pieces ----

    private float fitTextSize(Paint p, String s, float maxW, float maxH) {
        p.setTextSize(100f);
        float width = p.measureText(s);
        p.getTextBounds(s, 0, s.length(), bounds);
        float height = Math.max(1f, bounds.height());
        return Math.min(maxW / Math.max(1f, width), maxH / height) * 100f;
    }

    private void drawCenteredText(Canvas c, String s, float x, float y, Paint p) {
        p.getTextBounds(s, 0, s.length(), bounds);
        c.drawText(s, x, y + bounds.height() * 0.48f, p);
    }

    private void drawDateLine(Canvas c, float x, float y, float size, int color) {
        subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(size);
        subPaint.setLetterSpacing(0.18f);
        subPaint.setColor(color);
        String s = (thumbnail ? dateShort : dateFull).format(now).toUpperCase(Locale.getDefault());
        c.drawText(s, x, y, subPaint);
        subPaint.setLetterSpacing(0f);
    }

    private void drawFooter(Canvas c, float w, float h, float y, int accent) {
        if (thumbnail) {
            subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(Math.max(7f, 0.08f * h));
            subPaint.setColor(Color.argb(170, 220, 225, 235));
            c.drawText(dateShort.format(now).toUpperCase(Locale.getDefault()), 0.5f * w - 0.06f * h, y + 0.03f * h, subPaint);
            shapePaint.setShader(null);
            shapePaint.setStyle(Paint.Style.FILL);
            shapePaint.setColor(Color.parseColor("#FFCA28"));
            c.drawCircle(0.64f * w, y, Math.max(2f, 0.025f * h), shapePaint);
            return;
        }
        if (!showDate && !showBattery) return;
        float size = Math.max(12f, 0.042f * h);
        if (showDate) {
            begin(c, DATE, 0.5f * w, y - 0.35f * size);
            drawDateLine(c, 0.5f * w, y, size, Color.argb(185, WHITE_RGB, WHITE_RGB, WHITE_RGB));
            end(c);
        }
        if (showBattery) {
            float batteryY = showDate ? y + 0.08f * h : y;
            begin(c, BATTERY, 0.5f * w, batteryY);
            drawBattery(c, 0.5f * w, batteryY, 0.95f * size, accent, true);
            end(c);
        }
    }

    private void drawBattery(Canvas c, float cx, float cy, float size, int accent, boolean withText) {
        String s = batteryPercent + (batteryCharging ? "% · Charging" : "%");
        subPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextSize(size);
        subPaint.setFontFeatureSettings("tnum");
        float iconW = 1.8f * size, iconH = 0.9f * size, gap = 0.45f * size;
        float total = (withText ? subPaint.measureText(s) + gap : 0f) + iconW;
        float x = cx - total * 0.5f;
        float stroke = Math.max(1.2f, 0.11f * iconH);
        linePaint.setColor(Color.argb(180, 255, 255, 255));
        linePaint.setStrokeWidth(stroke);
        linePaint.setStyle(Paint.Style.STROKE);
        float end = x + iconW;
        float right = end - iconW * 0.12f;
        float top = cy - iconH * 0.5f, bottom = cy + iconH * 0.5f;
        rect.set(x, top, right, bottom);
        c.drawRoundRect(rect, iconH * 0.2f, iconH * 0.2f, linePaint);
        linePaint.setStyle(Paint.Style.FILL);
        rect.set(right + 0.6f * stroke, cy - 0.22f * iconH, end, cy + 0.22f * iconH);
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(Color.argb(180, 255, 255, 255));
        c.drawRoundRect(rect, 2f, 2f, shapePaint);
        shapePaint.setColor(batteryCharging ? Color.parseColor("#69F0AE")
                : batteryPercent <= 20 ? Color.parseColor("#FF5252") : accent);
        float inset = 1.3f * stroke;
        float left = x + inset;
        float fill = Math.max(0f, right - inset - left) * (batteryPercent / 100f);
        if (fill > 0.5f) {
            rect.set(left, top + inset, left + fill, bottom - inset);
            c.drawRoundRect(rect, iconH * 0.1f, iconH * 0.1f, shapePaint);
        }
        if (withText) {
            subPaint.setColor(Color.argb(200, 255, 255, 255));
            subPaint.getTextBounds(s, 0, s.length(), bounds);
            c.drawText(s, end + gap, cy + bounds.height() * 0.45f, subPaint);
        }
    }

    // ---- style 0 ----

    private void drawClassic(Canvas c, float w, float h, int hour, int min, int sec) {
        String time = String.format(Locale.US, use24Hour ? "%02d:%02d" : "%d:%02d", hour, min);
        textPaint.setTypeface(face(FontCache.classicThin()));
        textPaint.setTextSkewX(0f);
        textPaint.setShader(null);
        textPaint.setLetterSpacing(-0.03f);
        textPaint.setFontFeatureSettings("tnum");
        float size = fitTextSize(textPaint, time, (thumbnail ? 0.72f : 0.66f) * w, 0.42f * h);
        textPaint.setTextSize(size);
        textPaint.setColor(accentColor);
        textPaint.getTextBounds(time, 0, time.length(), bounds);
        float timeW = textPaint.measureText(time);
        float baseline = bounds.height() * 0.46f + h * 0.5f;
        String marker = use24Hour ? "" : amPm.format(now).toUpperCase(Locale.getDefault());
        String seconds = showSeconds ? String.format(Locale.US, "%02d", sec) : "";
        subPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setFontFeatureSettings("tnum");
        float markerSize = 0.16f * size, secondsSize = 0.28f * size;
        float extra = marker.isEmpty() && seconds.isEmpty() ? 0f : 0.24f * size;
        float x = (w - (timeW + extra)) * 0.5f;
        float timeH = bounds.height();
        begin(c, TIME, w * 0.5f, baseline - timeH * 0.5f);
        c.drawText(time, x, baseline, textPaint);
        float sideX = x + timeW + 0.06f * size;
        if (!marker.isEmpty()) {
            subPaint.setTextSize(markerSize);
            subPaint.setColor(Color.argb(175, 255, 255, 255));
            c.drawText(marker, sideX, baseline - (seconds.isEmpty() ? 0.06f * size : 0.98f * secondsSize), subPaint);
        }
        if (!seconds.isEmpty()) {
            subPaint.setTextSize(secondsSize);
            subPaint.setColor(Color.argb(175, 255, 255, 255));
            c.drawText(seconds, sideX, baseline, subPaint);
        }
        end(c);
        if (showDate) {
            float dateY = baseline - timeH - 0.075f * h;
            begin(c, DATE, w * 0.5f, dateY - 0.015f * h);
            drawDateLine(c, w * 0.5f, dateY, (thumbnail ? 0.075f : 0.042f) * h, Color.argb(200, 255, 255, 255));
            end(c);
        }
        float lineY = baseline + 0.08f * h;
        begin(c, BATTERY, w * 0.5f, lineY + 0.04f * h);
        if (showDate || showBattery) {
            linePaint.setColor(Color.argb(140, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            linePaint.setStrokeWidth(Math.max(1.5f, 0.006f * h));
            float half = (thumbnail ? 0.06f : 0.04f) * w;
            c.drawLine(w * 0.5f - half, lineY, w * 0.5f + half, lineY, linePaint);
        }
        if (showBattery) {
            drawBattery(c, w * 0.5f, lineY + (thumbnail ? 0.12f : 0.085f) * h,
                    (thumbnail ? 0.085f : 0.045f) * h, accentColor, true);
        }
        end(c);
    }

    // ---- styles 1-6 ----

    private String digits(int hour, int min, int sec) {
        String s = String.format(Locale.US, "%02d:%02d", hour, min);
        if (showSeconds && !thumbnail) s += String.format(Locale.US, ":%02d", sec);
        return s;
    }

    private void drawWide(Canvas c, float w, float h, int hour, int min, int sec, int[] colors, int glow) {
        String time = digits(hour, min, sec);
        textPaint.setTypeface(face(FontCache.michroma(getContext())));
        textPaint.setTextSkewX(0f);
        textPaint.setLetterSpacing(0.06f);
        textPaint.setFontFeatureSettings("tnum");
        float size = fitTextSize(textPaint, time, (thumbnail ? 0.8f : 0.82f) * w, (thumbnail ? 0.36f : 0.38f) * h);
        textPaint.setTextSize(size);
        textPaint.getTextBounds(time, 0, time.length(), bounds);
        float timeW = textPaint.measureText(time);
        float x = (w - timeW) * 0.5f;
        float baseline = (thumbnail ? 0.45f : 0.47f) * h + bounds.height() * 0.48f;
        float top = baseline - bounds.height();
        begin(c, TIME, w * 0.5f, (top + baseline) * 0.5f);
        if (!thumbnail) drawGlow(c, time, x, baseline, glow, 75, size * 0.06f);
        textPaint.setShader(new LinearGradient(x, top, x + timeW * 0.25f, baseline, colors,
                new float[]{0f, 0.44f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(time, x, baseline, textPaint);
        textPaint.setShader(null);
        end(c);
        drawFooter(c, w, h, baseline + (thumbnail ? 0.22f : 0.14f) * h, colors[1]);
    }

    private void drawScript(Canvas c, float w, float h, int hour, int min, int sec, int[] colors, int glow) {
        String time = digits(hour, min, sec);
        textPaint.setTypeface(face(FontCache.kaushan(getContext())));
        textPaint.setTextSkewX(-0.08f);
        textPaint.setLetterSpacing(0.02f);
        textPaint.setFontFeatureSettings("tnum");
        float size = fitTextSize(textPaint, time, (thumbnail ? 0.72f : 0.76f) * w, (thumbnail ? 0.48f : 0.52f) * h);
        textPaint.setTextSize(size);
        textPaint.getTextBounds(time, 0, time.length(), bounds);
        float timeW = textPaint.measureText(time);
        float x = (w - timeW) * 0.5f;
        float baseline = (thumbnail ? 0.45f : 0.47f) * h + bounds.height() * 0.42f;
        float top = baseline - bounds.height();
        begin(c, TIME, w * 0.5f, (top + baseline) * 0.5f);
        if (!thumbnail) drawGlow(c, time, x, baseline, glow, 60, size * 0.045f);
        textPaint.setShader(new LinearGradient(x, top, x + timeW, baseline, colors,
                new float[]{0f, 0.35f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(time, x, baseline, textPaint);
        textPaint.setShader(null);
        textPaint.setTextSkewX(0f);
        end(c);
        drawFooter(c, w, h, baseline + (thumbnail ? 0.22f : 0.14f) * h, colors[1]);
    }

    private void drawGlow(Canvas c, String s, float x, float y, int color, int alpha, float width) {
        glowPaint.set(textPaint);
        glowPaint.setShader(null);
        glowPaint.setColor(color);
        glowPaint.setAlpha(alpha);
        glowPaint.setStrokeWidth(Math.max(2f, width));
        glowPaint.setStyle(Paint.Style.STROKE);
        c.drawText(s, x, y, glowPaint);
    }

    // ---- styles 7-9 ----

    private static float digitWidth(int d) {
        return d == 0 ? 62f : d == 1 ? 46f : 74f;
    }

    private void drawBlocks(Canvas c, float w, float h, int hour, int min, int sec, int[][] colors) {
        int[] d = {hour / 10, hour % 10, min / 10, min % 10};
        float height = (thumbnail ? 0.42f : 0.44f) * h;
        float u = height / 100f;
        float[] widths = new float[4];
        float gap = 12f * u, middle = 16f * u, sum = 0f;
        for (int i = 0; i < 4; i++) {
            widths[i] = digitWidth(d[i]) * u;
            sum += widths[i];
        }
        float total = sum + gap + middle + gap;
        if (total > 0.72f * w) {
            float k = 0.72f * w / total;
            u *= k;
            height *= k;
            gap *= k;
            middle *= k;
            sum = 0f;
            for (int i = 0; i < 4; i++) {
                widths[i] *= k;
                sum += widths[i];
            }
            total = sum + gap + middle + gap;
        }
        float x = (w - total) * 0.5f;
        float y = (thumbnail ? 0.44f : 0.46f) * h - 0.5f * height;
        begin(c, TIME, w * 0.5f, y + height * 0.5f);
        for (int i = 0; i < 4; i++) {
            int[] pair = colors[i % colors.length];
            shapePaint.setStyle(Paint.Style.FILL);
            shapePaint.setShader(new LinearGradient(x, y, x + widths[i] * 0.35f, y + height,
                    new int[]{pair[0], pair[1]}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            drawBlockDigit(c, d[i], x, y, u, shapePaint);
            shapePaint.setShader(null);
            x += widths[i] + (i == 1 ? middle : gap);
        }
        float footerY = y + height + (thumbnail ? 0.2f : 0.13f) * h;
        if (showSeconds && !thumbnail) {
            subPaint.setTypeface(FontCache.condensed());
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(0.065f * h);
            subPaint.setColor(colors[0][0]);
            c.drawText(String.format(Locale.US, "%02d", sec), 0.5f * w, y + height + 0.08f * h, subPaint);
            footerY += 0.04f * h;
        }
        end(c);
        drawFooter(c, w, h, footerY, colors[0][0]);
    }

    // Digit outlines are defined on a 100-unit-high grid; these map it onto the canvas.
    private float ox, oy, unit;

    private float px(float v) { return ox + v * unit; }
    private float py(float v) { return oy + v * unit; }
    private void move(float x, float y) { digitPath.moveTo(px(x), py(y)); }
    private void line(float x, float y) { digitPath.lineTo(px(x), py(y)); }
    private void curve(float x1, float y1, float x2, float y2, float x3, float y3) {
        digitPath.cubicTo(px(x1), py(y1), px(x2), py(y2), px(x3), py(y3));
    }
    private void round(Canvas c, float l, float t, float r, float b, float radius, Paint p) {
        rect.set(px(l), py(t), px(r), py(b));
        c.drawRoundRect(rect, radius * unit, radius * unit, p);
    }
    private void hole(Canvas c, float x, float y, float r) {
        punch(holePaint, true);
        c.drawCircle(px(x), py(y), r * unit, holePaint);
        punch(holePaint, false);
    }
    private void fillPath(Canvas c, Paint p) {
        digitPath.close();
        c.drawPath(digitPath, p);
    }

    private void drawBlockDigit(Canvas c, int digit, float x, float y, float u, Paint p) {
        ox = x;
        oy = y;
        unit = u;
        digitPath.reset();
        switch (digit) {
            case 0: {
                round(c, 2, 2, 60, 98, 29, p);
                int old = holePaint.getColor();
                holePaint.setColor(Color.argb(65, 0, 0, 0));
                round(c, 2, 2, 60, 52, 29, holePaint);
                holePaint.setColor(old);
                break;
            }
            case 1:
                round(c, 3, 2, 43, 98, 9, p);
                break;
            case 2:
                move(4, 34);
                curve(4, 10, 20, 2, 38, 2);
                curve(58, 2, 71, 14, 71, 33);
                curve(71, 50, 61, 62, 42, 72);
                line(71, 72);
                line(71, 98);
                line(3, 98);
                line(3, 80);
                curve(24, 58, 39, 44, 39, 34);
                curve(39, 28, 35, 26, 30, 28);
                line(4, 40);
                fillPath(c, p);
                break;
            case 3:
                move(4, 2);
                line(44, 2);
                curve(64, 2, 72, 14, 72, 29);
                curve(72, 41, 65, 48, 56, 50);
                curve(66, 52, 73, 60, 73, 73);
                curve(73, 88, 62, 98, 42, 98);
                line(4, 98);
                line(4, 69);
                line(38, 69);
                line(38, 61);
                line(18, 61);
                line(18, 39);
                line(38, 39);
                line(38, 31);
                line(4, 31);
                fillPath(c, p);
                break;
            case 4:
                move(3, 2);
                line(29, 2);
                line(29, 42);
                line(43, 42);
                line(43, 2);
                line(71, 2);
                line(71, 98);
                line(43, 98);
                line(43, 70);
                line(3, 70);
                fillPath(c, p);
                break;
            case 5:
                move(4, 2);
                line(70, 2);
                line(70, 29);
                line(31, 29);
                line(31, 39);
                line(46, 39);
                curve(64, 39, 73, 51, 73, 69);
                curve(73, 87, 62, 98, 42, 98);
                line(4, 98);
                line(4, 69);
                line(40, 69);
                line(40, 62);
                line(4, 62);
                fillPath(c, p);
                break;
            case 6:
                move(3, 62);
                line(3, 36);
                curve(3, 12, 19, 2, 42, 2);
                line(64, 2);
                line(64, 28);
                line(39, 28);
                curve(33, 28, 30, 32, 30, 38);
                line(45, 38);
                curve(64, 38, 73, 50, 73, 68);
                curve(73, 87, 60, 98, 38, 98);
                curve(15, 98, 3, 84, 3, 62);
                fillPath(c, p);
                hole(c, 39, 69, 11);
                break;
            case 7:
                move(3, 2);
                line(71, 2);
                line(71, 28);
                line(43, 98);
                line(11, 98);
                line(38, 30);
                line(3, 30);
                fillPath(c, p);
                break;
            case 8:
                round(c, 6, 2, 68, 52, 24, p);
                round(c, 3, 46, 71, 98, 25, p);
                hole(c, 37, 27, 9.5f);
                hole(c, 37, 72, 11);
                break;
            default:
                move(71, 38);
                line(71, 11);
                curve(71, 88, 55, 98, 32, 98);
                line(10, 98);
                line(10, 72);
                line(35, 72);
                curve(41, 72, 44, 68, 44, 62);
                line(29, 62);
                curve(10, 62, 2, 50, 2, 32);
                curve(2, 13, 15, 2, 37, 2);
                curve(60, 2, 71, 16, 71, 38);
                fillPath(c, p);
                hole(c, 36, 31, 11);
                break;
        }
    }

    // ---- style 10 ----

    private static String greeting(int hour) {
        if (hour >= 5 && hour < 12) return "Good morning";
        if (hour >= 12 && hour < 17) return "Good afternoon";
        if (hour >= 17 && hour < 21) return "Good evening";
        return "Good night";
    }

    private void drawAnalog(Canvas c, float w, float h, int hourOfDay, int hour, int min, int sec) {
        float r = Math.min((thumbnail ? 0.36f : 0.34f) * h, 0.19f * w);
        float gap = (thumbnail ? 0.38f : 0.42f) * r;
        String time = String.format(Locale.US, "%02d:%02d", hour, min);
        if (showSeconds || thumbnail) time += String.format(Locale.US, ":%02d", sec);
        textPaint.setTypeface(face(FontCache.oswald(getContext())));
        textPaint.setTextSkewX(0f);
        textPaint.setShader(null);
        textPaint.setLetterSpacing(0.02f);
        textPaint.setFontFeatureSettings("tnum");
        float size = (thumbnail ? 0.62f : 0.64f) * r;
        textPaint.setTextSize(size);
        float total = r * 2f + gap + textPaint.measureText(time);
        if (total > w * 0.88f) {
            float k = w * 0.88f / total;
            r *= k;
            gap *= k;
            size *= k;
            textPaint.setTextSize(size);
            total = r * 2f + gap + textPaint.measureText(time);
        }
        float cx = (w - total) * 0.5f + r;
        float cy = h * 0.5f;

        begin(c, DIAL, cx, cy);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6.0 - 90.0);
            boolean major = i % 5 == 0;
            float inner = r * (i % 15 == 0 ? 0.85f : major ? 0.88f : 0.94f);
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            linePaint.setColor(Color.argb(major ? 235 : 120, 255, 255, 255));
            linePaint.setStrokeWidth(Math.max(1f, r * (i == 0 ? 0.022f : 0.011f)));
            c.drawLine(cx + cos * inner, cy + sin * inner, cx + cos * r, cy + sin * r, linePaint);
        }

        subPaint.setTypeface(FontCache.condensed());
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(0.24f * r);
        subPaint.setColor(Color.argb(245, 255, 255, 255));
        float d = r * 0.68f;
        drawCenteredText(c, "12", cx, cy - d, subPaint);
        drawCenteredText(c, "3", cx + d, cy, subPaint);
        drawCenteredText(c, "6", cx, cy + d, subPaint);
        drawCenteredText(c, "9", cx - d, cy, subPaint);

        double hourAngle = Math.toRadians((hourOfDay % 12 + min / 60.0) * 30.0 - 90.0);
        double minAngle = Math.toRadians((min + sec / 60.0) * 6.0 - 90.0);
        double secAngle = Math.toRadians(sec * 6.0 - 90.0);
        drawHand(c, cx, cy, hourAngle, r * 0.5f, r * 0.055f, Color.WHITE);
        drawHand(c, cx, cy, minAngle, r * 0.72f, r * 0.044f, Color.WHITE);

        int secondColor = customColor ? accentColor : Color.parseColor("#2ED573");
        linePaint.setColor(secondColor);
        linePaint.setStrokeWidth(Math.max(1.2f, 0.018f * r));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        float cos = (float) Math.cos(secAngle), sin = (float) Math.sin(secAngle);
        if (showSeconds || thumbnail) {
            c.drawLine(cx - cos * r * 0.2f, cy - sin * r * 0.2f, cx + cos * r * 0.86f, cy + sin * r * 0.86f, linePaint);
        }
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(Color.WHITE);
        c.drawCircle(cx, cy, Math.max(2f, 0.042f * r), shapePaint);
        shapePaint.setColor(secondColor);
        c.drawCircle(cx, cy, Math.max(1.2f, r * 0.011f), shapePaint);

        end(c);

        float tx = cx + r + gap;
        subPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextSize(0.29f * size);
        subPaint.setColor(Color.parseColor("#9A9AA6"));
        float y = cy - 0.26f * size;
        begin(c, GREETING, tx + subPaint.measureText(greeting(hourOfDay)) * 0.5f, y - 0.1f * size);
        c.drawText(greeting(hourOfDay), tx, y, subPaint);
        end(c);
        textPaint.setColor(Color.parseColor("#F5F5F7"));
        textPaint.getTextBounds(time, 0, time.length(), bounds);
        y += bounds.height() + 0.16f * size;
        begin(c, TIME, tx + textPaint.measureText(time) * 0.5f, y - bounds.height() * 0.5f);
        c.drawText(time, tx, y, textPaint);
        end(c);
        if (!thumbnail && (showDate || showBattery)) {
            y += 0.34f * size;
            subPaint.setTextSize(0.23f * size);
            subPaint.setColor(Color.argb(165, 255, 255, 255));
            String meta = showDate ? dateShort.format(now).toUpperCase(Locale.getDefault()) : "";
            if (showBattery) {
                String battery = batteryPercent + "%" + (batteryCharging ? " ⚡" : "");
                meta = meta.isEmpty() ? battery : meta + "  ·  " + battery;
            }
            begin(c, DATE, tx + subPaint.measureText(meta) * 0.5f, y - 0.08f * size);
            c.drawText(meta, tx, y, subPaint);
            end(c);
        }
    }

    private void drawHand(Canvas c, float cx, float cy, double angle, float length, float width, int color) {
        c.save();
        c.translate(cx, cy);
        c.rotate((float) Math.toDegrees(angle));
        float half = width * 0.5f;
        rect.set(-width * 0.6f, -half, length, half);
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(color);
        c.drawRoundRect(rect, half, half, shapePaint);
        if (length > 18f) {
            rect.set(length * 0.2f, -half * 0.42f, length * 0.8f, half * 0.42f);
            punch(holePaint, true);
            c.drawRoundRect(rect, half * 0.3f, half * 0.3f, holePaint);
            punch(holePaint, false);
        }
        c.restore();
    }

    // ---- stacked and dial styles (11-13) ----

    private static final int SOFT_GREY = 0xff9ca3af;

    private int mainColor() {
        return customColor ? accentColor : Color.WHITE;
    }

    private String dayLine(boolean withBattery) {
        String s = showDate ? new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now) : "";
        if (withBattery && showBattery) s += (s.isEmpty() ? "" : "  \u00b7  ") + batteryPercent + "%";
        return s;
    }

    private void label(Canvas c, String text, float x, float y, float size, int color, Paint.Align align) {
        subPaint.setTypeface(FontCache.oswald(getContext()));
        subPaint.setFontFeatureSettings(null);
        subPaint.setTextAlign(align);
        subPaint.setTextSize(size);
        subPaint.setColor(color);
        c.drawText(text, x, y, subPaint);
        subPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void timeLabel(Canvas c, String text, float x, float y, float size, int color, Paint.Align align) {
        subPaint.setTypeface(face(FontCache.oswald(getContext())));
        subPaint.setFontFeatureSettings(null);
        subPaint.setTextAlign(align);
        subPaint.setTextSize(size);
        float width = subPaint.measureText(text), max = size * 1.35f;
        if (width > max) subPaint.setTextSize(size * max / width);
        subPaint.setColor(color);
        c.drawText(text, x, y, subPaint);
        subPaint.setTextAlign(Paint.Align.CENTER);
    }

    /** One puffy digit, centred on (x, y), with a black edge so overlapping digits stay apart. */
    private void bubbleDigit(Canvas c, String d, float x, float y, float height, int color) {
        textPaint.setTypeface(face(Typeface.create("sans-serif-black", Typeface.NORMAL)));
        textPaint.setTextSkewX(0f);
        textPaint.setShader(null);
        textPaint.setLetterSpacing(0f);
        textPaint.setTextSize(100f);
        textPaint.getTextBounds("0", 0, 1, bounds);
        textPaint.setTextSize(100f * height / Math.max(1, bounds.height()));
        textPaint.getTextBounds(d, 0, 1, bounds);
        float left = x - bounds.exactCenterX(), base = y - bounds.exactCenterY();
        textPaint.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setStyle(Paint.Style.STROKE);
        textPaint.setStrokeWidth(height * 0.2f);
        textPaint.setColor(Color.BLACK);
        punch(textPaint, true);
        c.drawText(d, left, base, textPaint);
        punch(textPaint, false);
        textPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        textPaint.setStrokeWidth(height * 0.11f);
        textPaint.setColor(color);
        c.drawText(d, left, base, textPaint);
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setStrokeWidth(0f);
    }

    private void drawBubble(Canvas c, float w, float h, int hour, int min) {
        float u = Math.min(w, h / 1.15f);
        float cx = w * 0.5f, cy = h * 0.5f - 0.08f * u;
        float height = 0.36f * u;
        begin(c, TIME, cx, cy);
        bubbleDigit(c, String.valueOf(hour / 10), cx - 0.16f * u, cy - 0.19f * u, height, mainColor());
        bubbleDigit(c, String.valueOf(hour % 10), cx + 0.11f * u, cy - 0.19f * u, height, SOFT_GREY);
        bubbleDigit(c, String.valueOf(min / 10), cx - 0.09f * u, cy + 0.19f * u, height, SOFT_GREY);
        bubbleDigit(c, String.valueOf(min % 10), cx + 0.18f * u, cy + 0.19f * u, height, mainColor());
        end(c);
        begin(c, DATE, cx, cy + 0.535f * u);
        label(c, dayLine(true), cx, cy + 0.55f * u, 0.045f * u, SOFT_GREY, Paint.Align.CENTER);
        end(c);
    }

    /** A line from the centre; angle in degrees clockwise from twelve. */
    private void spoke(Canvas c, float cx, float cy, double degrees, float from, float to, float width, int color) {
        double a = Math.toRadians(degrees - 90);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeWidth(Math.max(1f, width));
        linePaint.setColor(color);
        c.drawLine(cx + cos * from, cy + sin * from, cx + cos * to, cy + sin * to, linePaint);
    }

    private void needle(Canvas c, float cx, float cy, double degrees, float length, float half, int color) {
        digitPath.reset();
        digitPath.moveTo(cx - half * 0.3f, cy + length * 0.1f);
        digitPath.lineTo(cx - half, cy - length * 0.1f);
        digitPath.lineTo(cx, cy - length);
        digitPath.lineTo(cx + half, cy - length * 0.1f);
        digitPath.lineTo(cx + half * 0.3f, cy + length * 0.1f);
        digitPath.close();
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(color);
        c.save();
        c.rotate((float) degrees, cx, cy);
        c.drawPath(digitPath, shapePaint);
        c.restore();
    }

    private void ring(Canvas c, float cx, float cy, float r, float width, int color) {
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(Math.max(1f, width));
        linePaint.setColor(color);
        c.drawCircle(cx, cy, r, linePaint);
    }

    private void drawChrono(Canvas c, float w, float h, int hour, int min, int sec) {
        float u = Math.min(w, h / 1.1f);
        float r = 0.42f * u, cx = w * 0.5f, cy = h * 0.5f - 0.05f * u;
        begin(c, DIAL, cx, cy);
        for (int i = 0; i < 60; i++) {
            boolean major = i % 5 == 0;
            spoke(c, cx, cy, i * 6, r * (major ? 0.93f : 0.97f), r, r * (major ? 0.01f : 0.005f),
                    major ? Color.WHITE : 0x55ffffff);
        }
        float sub = 0.24f * r, off = 0.45f * r;
        // Seconds on the left.
        ring(c, cx - off, cy, sub, r * 0.004f, 0x55ffffff);
        for (int i = 0; i < 12; i++) spoke(c, cx - off, cy, i * 30, sub * 0.86f, sub, r * 0.006f, 0x99ffffff);
        if (showSeconds || thumbnail) spoke(c, cx - off, cy, sec * 6, 0, sub * 0.85f, r * 0.008f, Color.WHITE);
        end(c);
        // Battery on the right.
        begin(c, BATTERY, cx + off, cy);
        ring(c, cx + off, cy, sub, r * 0.004f, 0x55ffffff);
        if (showBattery) {
            rect.set(cx + off - sub * 0.86f, cy - sub * 0.86f, cx + off + sub * 0.86f, cy + sub * 0.86f);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(r * 0.016f);
            linePaint.setColor(mainColor());
            c.drawArc(rect, -90, 3.6f * batteryPercent, false, linePaint);
            label(c, batteryPercent + "%", cx + off, cy + sub * 0.12f, sub * 0.32f, Color.WHITE, Paint.Align.CENTER);
        }
        end(c);
        // Weekday at the bottom, Monday on top.
        begin(c, DIAL, cx, cy);
        float by = cy + off;
        ring(c, cx, by, sub, r * 0.004f, 0x55ffffff);
        String[] days = {"M", "T", "W", "T", "F", "S", "S"};
        int today = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(i * 360.0 / 7 - 90);
            label(c, days[i], cx + (float) Math.cos(a) * sub * 0.74f,
                    by + (float) Math.sin(a) * sub * 0.74f + sub * 0.09f, sub * 0.22f,
                    i == today ? Color.WHITE : 0x77ffffff, Paint.Align.CENTER);
        }
        spoke(c, cx, by, today * 360.0 / 7, 0, sub * 0.55f, r * 0.008f, Color.WHITE);

        needle(c, cx, cy, (hour % 12) * 30 + min * 0.5, r * 0.52f, r * 0.028f, mainColor());
        needle(c, cx, cy, min * 6 + sec * 0.1, r * 0.86f, r * 0.02f, SOFT_GREY);
        shapePaint.setColor(Color.WHITE);
        c.drawCircle(cx, cy, r * 0.024f, shapePaint);
        shapePaint.setColor(Color.BLACK);
        c.drawCircle(cx, cy, r * 0.01f, shapePaint);
        end(c);
        begin(c, DATE, cx, cy + r * 1.33f);
        label(c, dayLine(false).toUpperCase(Locale.getDefault()), cx, cy + r * 1.36f, r * 0.085f,
                SOFT_GREY, Paint.Align.CENTER);
        end(c);
    }

    private void drawHalfDial(Canvas c, float w, float h, int hour, int min, int sec) {
        float u = Math.min(w, h / 1.1f);
        float left = (w - u) * 0.5f, cy = h * 0.5f, r = 0.43f * u, cx = left + 1f;
        begin(c, DIAL, cx + r * 0.5f, cy);
        rect.set(cx - r, cy - r, cx + r, cy + r);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(Math.max(1f, u * 0.002f));
        linePaint.setColor(0x66ffffff);
        c.drawArc(rect, -90, 180, false, linePaint);
        // The half circle stands for a full turn: twelve at the top, twelve again at the bottom.
        for (int i = 0; i <= 12; i++) {
            boolean major = i % 3 == 0;
            spoke(c, cx, cy, i * 15, r * (major ? 0.92f : 0.96f), r, u * (major ? 0.003f : 0.002f),
                    major ? Color.WHITE : 0x88ffffff);
        }
        String[] marks = {"12", "3", "6", "9"};
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(i * 45 + 8 - 90);
            label(c, marks[i], cx + (float) Math.cos(a) * r * 0.85f, cy + (float) Math.sin(a) * r * 0.85f,
                    u * 0.028f, SOFT_GREY, Paint.Align.CENTER);
        }
        spoke(c, cx, cy, min * 3, 0, r * 0.9f, u * 0.003f, SOFT_GREY);
        spoke(c, cx, cy, ((hour % 12) * 60 + min) * 0.25, 0, r * 0.96f, u * 0.005f, mainColor());
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(Color.WHITE);
        double a = Math.toRadians(sec * 3 - 90);
        if (showSeconds || thumbnail) {
            c.drawCircle(cx + (float) Math.cos(a) * r * 1.07f, cy + (float) Math.sin(a) * r * 1.07f, u * 0.008f, shapePaint);
        }

        end(c);

        float right = left + u * 0.92f;
        begin(c, TIME, right - u * 0.16f, cy + u * 0.03f);
        timeLabel(c, String.format(Locale.US, "%02d", hour), right, cy - u * 0.02f, u * 0.36f, mainColor(), Paint.Align.RIGHT);
        timeLabel(c, String.format(Locale.US, "%02d", min), right, cy + u * 0.31f, u * 0.36f, SOFT_GREY, Paint.Align.RIGHT);
        end(c);
        begin(c, DATE, right - u * 0.1f, cy + u * 0.4f);
        label(c, dayLine(true).toUpperCase(Locale.getDefault()), right, cy + u * 0.42f, u * 0.035f,
                SOFT_GREY, Paint.Align.RIGHT);
        end(c);
    }
}
