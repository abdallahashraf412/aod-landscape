package com.aod.landscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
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

/**
 * High-precision Canvas renderer for all 11 landscape AOD clock styles,
 * usable identically at fullscreen scale and in miniature style picker cards.
 */
public class ClockStyleView extends View {

    private int style = Prefs.STYLE_CLASSIC;
    private int accentColor = Color.parseColor("#90CAF9");
    private boolean use24Hour = false;
    private boolean showSeconds = false;
    private boolean showDate = true;
    private boolean showBattery = true;
    private boolean thumbnailMode = false;
    private int batteryPercent = 85;
    private boolean batteryCharging = false;

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shapePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path digitPath = new Path();
    private final Rect textBounds = new Rect();
    private final RectF rectF = new RectF();
    private final Calendar cal = Calendar.getInstance();
    private final Date nowDate = new Date();

    // Reusable static date formatters
    private final SimpleDateFormat fmtDateFull = new SimpleDateFormat("EEEE · MMMM d", Locale.getDefault());
    private final SimpleDateFormat fmtDateShort = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private final SimpleDateFormat fmtAmPm = new SimpleDateFormat("a", Locale.getDefault());

    private long fixedTimeMillis = -1L;

    public ClockStyleView(Context context) {
        super(context);
        init();
    }

    public ClockStyleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ClockStyleView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        textPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextAlign(Paint.Align.CENTER);
        holePaint.setColor(Color.BLACK);
        holePaint.setStyle(Paint.Style.FILL);
        boltPaint.setStyle(Paint.Style.FILL);
        boltPaint.setColor(Color.parseColor("#FFCA28"));
    }

    public void configure(int style, int accentColor, boolean use24Hour, boolean showSeconds,
                          boolean showDate, boolean showBattery, boolean thumbnailMode) {
        this.style = style;
        this.accentColor = accentColor;
        this.use24Hour = use24Hour;
        this.showSeconds = showSeconds;
        this.showDate = showDate;
        this.showBattery = showBattery;
        this.thumbnailMode = thumbnailMode;
        invalidate();
    }

    public void setStyle(int style) {
        this.style = style;
        invalidate();
    }

    public void setAccentColor(int color) {
        this.accentColor = color;
        invalidate();
    }

    public void setBatteryState(int percent, boolean charging) {
        this.batteryPercent = Math.max(0, Math.min(100, percent));
        this.batteryCharging = charging;
        invalidate();
    }

    public void setFixedTimeMillis(long millis) {
        this.fixedTimeMillis = millis;
        invalidate();
    }

    public void tick() {
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        long ts = fixedTimeMillis >= 0 ? fixedTimeMillis : System.currentTimeMillis();
        cal.setTimeInMillis(ts);
        nowDate.setTime(ts);

        int hour24 = cal.get(Calendar.HOUR_OF_DAY);
        int hour12 = cal.get(Calendar.HOUR);
        if (hour12 == 0) hour12 = 12;
        int displayHour = use24Hour ? hour24 : hour12;
        int minute = cal.get(Calendar.MINUTE);
        int second = cal.get(Calendar.SECOND);

        switch (style) {
            case Prefs.STYLE_CYBER_BLUE:
                drawFuturisticWide(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFFE0F7FF, 0xFF38BDF8, 0xFF1D4ED8, 0xFF60A5FA },
                        0x5538BDF8);
                break;
            case Prefs.STYLE_EMBER_ORANGE:
                drawFuturisticWide(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFFFFE5C2, 0xFFFF7A33, 0xFF9A1B10, 0xFFFF9F43 },
                        0x55FF6B2B);
                break;
            case Prefs.STYLE_CHROME_SILVER:
                drawFuturisticWide(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFFFFFFFF, 0xFFDDE3EA, 0xFF5C6672, 0xFFF4F6F8 },
                        0x33FFFFFF);
                break;
            case Prefs.STYLE_SUNSET_SCRIPT:
                drawBrushScript(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFFFED7AA, 0xFFFB7185, 0xFF9333EA, 0xFFFB923C },
                        0x44FB7185);
                break;
            case Prefs.STYLE_ELECTRIC_SCRIPT:
                drawBrushScript(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFF2563EB, 0xFF38BDF8, 0xFFE0F2FE, 0xFF60A5FA },
                        0x4438BDF8);
                break;
            case Prefs.STYLE_NEON_LIME_SCRIPT:
                drawBrushScript(canvas, w, h, displayHour, minute, second,
                        new int[] { 0xFFD9F99D, 0xFF84CC16, 0xFF16A34A, 0xFFBEF264 },
                        0x4484CC16);
                break;
            case Prefs.STYLE_BLOCKS_CORAL:
                drawGeometricBlocks(canvas, w, h, displayHour, minute,
                        new int[][] {
                                { 0xFFFF9B85, 0xFFE53935 }, // digit 0: coral red
                                { 0xFF9AA5B1, 0xFF2D3748 }, // digit 1: silver slate
                                { 0xFFFCD34D, 0xFFD97706 }, // digit 2: warm amber
                                { 0xFF94A3B8, 0xFF475569 }  // digit 3: slate
                        });
                break;
            case Prefs.STYLE_BLOCKS_MINT:
                drawGeometricBlocks(canvas, w, h, displayHour, minute,
                        new int[][] {
                                { 0xFF6EE7B7, 0xFF0F766E }, // digit 0: mint teal
                                { 0xFF9AA5B1, 0xFF2D3748 }, // digit 1: silver slate
                                { 0xFF38BDF8, 0xFF0369A1 }, // digit 2: bright cyan
                                { 0xFF94A3B8, 0xFF334155 }  // digit 3: slate
                        });
                break;
            case Prefs.STYLE_BLOCKS_VIOLET:
                drawGeometricBlocks(canvas, w, h, displayHour, minute,
                        new int[][] {
                                { 0xFFA78BFA, 0xFF4338CA }, // digit 0: violet
                                { 0xFFCBD5E1, 0xFF334155 }, // digit 1: silver slate
                                { 0xFF818CF8, 0xFF4F46E5 }, // digit 2: indigo
                                { 0xFF94A3B8, 0xFF334155 }  // digit 3: slate
                        });
                break;
            case Prefs.STYLE_ANALOG_COMBO:
                drawAnalogCombo(canvas, w, h, hour24, displayHour, minute, second);
                break;
            case Prefs.STYLE_CLASSIC:
            default:
                drawClassicMinimal(canvas, w, h, displayHour, minute, second);
                break;
        }
    }

    // =========================================================================
    // Style 0: Classic Minimal (original thin OLED typography)
    // =========================================================================
    private void drawClassicMinimal(Canvas canvas, float w, float h, int hour, int minute, int second) {
        String timeStr = String.format(Locale.US, use24Hour ? "%02d:%02d" : "%d:%02d", hour, minute);
        textPaint.setTypeface(FontCache.getClassicThin());
        textPaint.setTextSkewX(0f);
        textPaint.setShader(null);
        textPaint.setLetterSpacing(-0.03f);
        textPaint.setFontFeatureSettings("tnum");

        float targetTextH = thumbnailMode ? h * 0.42f : h * 0.42f;
        float size = fitTextSize(textPaint, timeStr, w * (thumbnailMode ? 0.72f : 0.66f), targetTextH);
        textPaint.setTextSize(size);
        textPaint.setColor(accentColor);
        textPaint.getTextBounds(timeStr, 0, timeStr.length(), textBounds);

        float textW = textPaint.measureText(timeStr);
        float baselineY = h * 0.5f + textBounds.height() * 0.46f;
        float extraW = 0f;
        String amPm = use24Hour ? "" : fmtAmPm.format(nowDate).toUpperCase(Locale.getDefault());
        String secStr = showSeconds ? String.format(Locale.US, "%02d", second) : "";

        subPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setFontFeatureSettings("tnum");
        float amPmSize = size * 0.16f;
        float secSize = size * 0.28f;
        if (!amPm.isEmpty() || !secStr.isEmpty()) {
            extraW = size * 0.24f;
        }

        float startX = (w - (textW + extraW)) * 0.5f;
        canvas.drawText(timeStr, startX, baselineY, textPaint);

        if (!amPm.isEmpty()) {
            subPaint.setTextSize(amPmSize);
            subPaint.setColor(Color.argb(175, 255, 255, 255));
            canvas.drawText(amPm, startX + textW + size * 0.06f,
                    baselineY - (secStr.isEmpty() ? size * 0.06f : secSize * 0.98f), subPaint);
        }
        if (!secStr.isEmpty()) {
            subPaint.setTextSize(secSize);
            subPaint.setColor(Color.argb(175, 255, 255, 255));
            canvas.drawText(secStr, startX + textW + size * 0.06f, baselineY, subPaint);
        }

        if (showDate) {
            drawDateLine(canvas, w * 0.5f, baselineY - textBounds.height() - h * 0.075f,
                    thumbnailMode ? h * 0.075f : h * 0.042f, Color.argb(200, 255, 255, 255));
        }

        float barY = baselineY + h * 0.08f;
        if (showDate || showBattery) {
            linePaint.setColor(Color.argb(140, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            linePaint.setStrokeWidth(Math.max(1.5f, h * 0.006f));
            float barHalf = thumbnailMode ? w * 0.06f : w * 0.04f;
            canvas.drawLine(w * 0.5f - barHalf, barY, w * 0.5f + barHalf, barY, linePaint);
        }
        if (showBattery) {
            drawBatteryInline(canvas, w * 0.5f, barY + (thumbnailMode ? h * 0.12f : h * 0.085f),
                    thumbnailMode ? h * 0.085f : h * 0.045f, accentColor, true);
        }
    }

    // =========================================================================
    // Styles 1-3: Futuristic Wide Metallic (Cyber Blue, Ember Orange, Chrome)
    // =========================================================================
    private void drawFuturisticWide(Canvas canvas, float w, float h, int hour, int minute, int second,
                                    int[] gradColors, int glowColor) {
        String timeStr = String.format(Locale.US, "%02d:%02d", hour, minute);
        if (showSeconds && !thumbnailMode) {
            timeStr = timeStr + String.format(Locale.US, ":%02d", second);
        }

        textPaint.setTypeface(FontCache.getMichroma(getContext()));
        textPaint.setTextSkewX(0f);
        textPaint.setLetterSpacing(0.06f);
        textPaint.setFontFeatureSettings("tnum");

        float maxW = thumbnailMode ? w * 0.80f : w * 0.82f;
        float maxH = thumbnailMode ? h * 0.36f : h * 0.38f;
        float size = fitTextSize(textPaint, timeStr, maxW, maxH);
        textPaint.setTextSize(size);
        textPaint.getTextBounds(timeStr, 0, timeStr.length(), textBounds);

        float textW = textPaint.measureText(timeStr);
        float startX = (w - textW) * 0.5f;
        float centerY = thumbnailMode ? h * 0.45f : h * 0.47f;
        float baselineY = centerY + textBounds.height() * 0.48f;
        float topY = baselineY - textBounds.height();

        // Subtle metallic outer glow
        if (!thumbnailMode) {
            glowPaint.set(textPaint);
            glowPaint.setShader(null);
            glowPaint.setColor(glowColor);
            glowPaint.setAlpha(75);
            glowPaint.setStrokeWidth(Math.max(2f, size * 0.06f));
            glowPaint.setStyle(Paint.Style.STROKE);
            canvas.drawText(timeStr, startX, baselineY, glowPaint);
        }

        // Crisp multi-stop metallic gradient
        LinearGradient shader = new LinearGradient(
                startX, topY,
                startX + textW * 0.25f, baselineY,
                gradColors,
                new float[] { 0.0f, 0.44f, 0.58f, 1.0f },
                Shader.TileMode.CLAMP
        );
        textPaint.setShader(shader);
        canvas.drawText(timeStr, startX, baselineY, textPaint);
        textPaint.setShader(null);

        drawFooterMeta(canvas, w, h, baselineY + (thumbnailMode ? h * 0.22f : h * 0.14f), gradColors[1]);
    }

    // =========================================================================
    // Styles 4-6: Brush Italic Script (Sunset, Electric, Neon Lime)
    // =========================================================================
    private void drawBrushScript(Canvas canvas, float w, float h, int hour, int minute, int second,
                                 int[] gradColors, int glowColor) {
        String timeStr = String.format(Locale.US, "%02d:%02d", hour, minute);
        if (showSeconds && !thumbnailMode) {
            timeStr = timeStr + String.format(Locale.US, ":%02d", second);
        }

        textPaint.setTypeface(FontCache.getKaushanScript(getContext()));
        textPaint.setTextSkewX(-0.08f);
        textPaint.setLetterSpacing(0.02f);
        textPaint.setFontFeatureSettings("tnum");

        float maxW = thumbnailMode ? w * 0.72f : w * 0.76f;
        float maxH = thumbnailMode ? h * 0.48f : h * 0.52f;
        float size = fitTextSize(textPaint, timeStr, maxW, maxH);
        textPaint.setTextSize(size);
        textPaint.getTextBounds(timeStr, 0, timeStr.length(), textBounds);

        float textW = textPaint.measureText(timeStr);
        float startX = (w - textW) * 0.5f;
        float centerY = thumbnailMode ? h * 0.45f : h * 0.47f;
        float baselineY = centerY + textBounds.height() * 0.42f;
        float topY = baselineY - textBounds.height();

        if (!thumbnailMode) {
            glowPaint.set(textPaint);
            glowPaint.setShader(null);
            glowPaint.setColor(glowColor);
            glowPaint.setAlpha(60);
            glowPaint.setStrokeWidth(Math.max(2f, size * 0.045f));
            glowPaint.setStyle(Paint.Style.STROKE);
            canvas.drawText(timeStr, startX, baselineY, glowPaint);
        }

        LinearGradient shader = new LinearGradient(
                startX, topY,
                startX + textW, baselineY,
                gradColors,
                new float[] { 0.0f, 0.35f, 0.65f, 1.0f },
                Shader.TileMode.CLAMP
        );
        textPaint.setShader(shader);
        canvas.drawText(timeStr, startX, baselineY, textPaint);
        textPaint.setShader(null);
        textPaint.setTextSkewX(0f);

        drawFooterMeta(canvas, w, h, baselineY + (thumbnailMode ? h * 0.22f : h * 0.14f), gradColors[1]);
    }

    // =========================================================================
    // Styles 7-9: Geometric Bauhaus Block Duotone (0213)
    // =========================================================================
    private void drawGeometricBlocks(Canvas canvas, float w, float h, int hour, int minute,
                                     int[][] digitGradients) {
        int[] digits = new int[] { hour / 10, hour % 10, minute / 10, minute % 10 };
        float digitH = thumbnailMode ? h * 0.42f : h * 0.44f;
        float unit = digitH / 100f;

        float[] widths = new float[4];
        float totalW = 0f;
        float gap = 12f * unit;
        float midGap = 16f * unit;
        for (int i = 0; i < 4; i++) {
            widths[i] = getBlockDigitWidth(digits[i]) * unit;
            totalW += widths[i];
        }
        totalW += gap + midGap + gap;

        // Shrink uniformly if wider than available width
        float maxW = thumbnailMode ? w * 0.72f : w * 0.72f;
        if (totalW > maxW) {
            float s = maxW / totalW;
            unit *= s;
            digitH *= s;
            gap *= s;
            midGap *= s;
            totalW = 0f;
            for (int i = 0; i < 4; i++) {
                widths[i] *= s;
                totalW += widths[i];
            }
            totalW += gap + midGap + gap;
        }

        float startX = (w - totalW) * 0.5f;
        float topY = (thumbnailMode ? h * 0.44f : h * 0.46f) - digitH * 0.5f;

        float curX = startX;
        for (int i = 0; i < 4; i++) {
            int[] pair = digitGradients[i % digitGradients.length];
            LinearGradient grad = new LinearGradient(
                    curX, topY,
                    curX + widths[i] * 0.35f, topY + digitH,
                    new int[] { pair[0], pair[1] },
                    new float[] { 0.0f, 1.0f },
                    Shader.TileMode.CLAMP
            );
            shapePaint.setStyle(Paint.Style.FILL);
            shapePaint.setShader(grad);
            drawBlockDigit(canvas, digits[i], curX, topY, unit, shapePaint, pair[0]);
            shapePaint.setShader(null);

            curX += widths[i] + (i == 1 ? midGap : gap);
        }

        drawFooterMeta(canvas, w, h, topY + digitH + (thumbnailMode ? h * 0.20f : h * 0.13f), digitGradients[0][0]);
    }

    private float getBlockDigitWidth(int d) {
        switch (d) {
            case 1: return 46f;
            case 0: return 62f;
            default: return 74f;
        }
    }

    private void drawBlockDigit(Canvas canvas, int digit, float ox, float oy, float u,
                                Paint paint, int topHighlightColor) {
        digitPath.reset();
        switch (digit) {
            case 0: {
                // Solid rounded vertical capsule / pill (matching screenshot's glowing 0)
                rectF.set(ox + 2 * u, oy + 2 * u, ox + 60 * u, oy + 98 * u);
                canvas.drawRoundRect(rectF, 29 * u, 29 * u, paint);
                // Subtle glossy upper dark band sheen just like reference screenshot
                Paint sheen = holePaint;
                int old = sheen.getColor();
                sheen.setColor(Color.argb(65, 0, 0, 0));
                rectF.set(ox + 2 * u, oy + 2 * u, ox + 60 * u, oy + 52 * u);
                canvas.drawRoundRect(rectF, 29 * u, 29 * u, sheen);
                sheen.setColor(old);
                break;
            }
            case 1: {
                // Bold solid rounded pillar
                rectF.set(ox + 3 * u, oy + 2 * u, ox + 43 * u, oy + 98 * u);
                canvas.drawRoundRect(rectF, 9 * u, 9 * u, paint);
                break;
            }
            case 2: {
                // Sculptural Bauhaus 2: rounded arch top flowing into flat bottom slab
                digitPath.moveTo(ox + 4 * u, oy + 34 * u);
                digitPath.cubicTo(ox + 4 * u, oy + 10 * u, ox + 20 * u, oy + 2 * u, ox + 38 * u, oy + 2 * u);
                digitPath.cubicTo(ox + 58 * u, oy + 2 * u, ox + 71 * u, oy + 14 * u, ox + 71 * u, oy + 33 * u);
                digitPath.cubicTo(ox + 71 * u, oy + 50 * u, ox + 61 * u, oy + 62 * u, ox + 42 * u, oy + 72 * u);
                digitPath.lineTo(ox + 71 * u, oy + 72 * u);
                digitPath.lineTo(ox + 71 * u, oy + 98 * u);
                digitPath.lineTo(ox + 3 * u, oy + 98 * u);
                digitPath.lineTo(ox + 3 * u, oy + 80 * u);
                digitPath.cubicTo(ox + 24 * u, oy + 58 * u, ox + 39 * u, oy + 44 * u, ox + 39 * u, oy + 34 * u);
                digitPath.cubicTo(ox + 39 * u, oy + 28 * u, ox + 35 * u, oy + 26 * u, ox + 30 * u, oy + 28 * u);
                digitPath.lineTo(ox + 4 * u, oy + 40 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                break;
            }
            case 3: {
                // Chunky double-lobed geometric 3 with sharp horizontal cutouts
                digitPath.moveTo(ox + 4 * u, oy + 2 * u);
                digitPath.lineTo(ox + 44 * u, oy + 2 * u);
                digitPath.cubicTo(ox + 64 * u, oy + 2 * u, ox + 72 * u, oy + 14 * u, ox + 72 * u, oy + 29 * u);
                digitPath.cubicTo(ox + 72 * u, oy + 41 * u, ox + 65 * u, oy + 48 * u, ox + 56 * u, oy + 50 * u);
                digitPath.cubicTo(ox + 66 * u, oy + 52 * u, ox + 73 * u, oy + 60 * u, ox + 73 * u, oy + 73 * u);
                digitPath.cubicTo(ox + 73 * u, oy + 88 * u, ox + 62 * u, oy + 98 * u, ox + 42 * u, oy + 98 * u);
                digitPath.lineTo(ox + 4 * u, oy + 98 * u);
                digitPath.lineTo(ox + 4 * u, oy + 69 * u);
                digitPath.lineTo(ox + 38 * u, oy + 69 * u);
                digitPath.lineTo(ox + 38 * u, oy + 61 * u);
                digitPath.lineTo(ox + 18 * u, oy + 61 * u);
                digitPath.lineTo(ox + 18 * u, oy + 39 * u);
                digitPath.lineTo(ox + 38 * u, oy + 39 * u);
                digitPath.lineTo(ox + 38 * u, oy + 31 * u);
                digitPath.lineTo(ox + 4 * u, oy + 31 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                break;
            }
            case 4: {
                digitPath.moveTo(ox + 3 * u, oy + 2 * u);
                digitPath.lineTo(ox + 29 * u, oy + 2 * u);
                digitPath.lineTo(ox + 29 * u, oy + 42 * u);
                digitPath.lineTo(ox + 43 * u, oy + 42 * u);
                digitPath.lineTo(ox + 43 * u, oy + 2 * u);
                digitPath.lineTo(ox + 71 * u, oy + 2 * u);
                digitPath.lineTo(ox + 71 * u, oy + 98 * u);
                digitPath.lineTo(ox + 43 * u, oy + 98 * u);
                digitPath.lineTo(ox + 43 * u, oy + 70 * u);
                digitPath.lineTo(ox + 3 * u, oy + 70 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                break;
            }
            case 5: {
                digitPath.moveTo(ox + 4 * u, oy + 2 * u);
                digitPath.lineTo(ox + 70 * u, oy + 2 * u);
                digitPath.lineTo(ox + 70 * u, oy + 29 * u);
                digitPath.lineTo(ox + 31 * u, oy + 29 * u);
                digitPath.lineTo(ox + 31 * u, oy + 39 * u);
                digitPath.lineTo(ox + 46 * u, oy + 39 * u);
                digitPath.cubicTo(ox + 64 * u, oy + 39 * u, ox + 73 * u, oy + 51 * u, ox + 73 * u, oy + 69 * u);
                digitPath.cubicTo(ox + 73 * u, oy + 87 * u, ox + 62 * u, oy + 98 * u, ox + 42 * u, oy + 98 * u);
                digitPath.lineTo(ox + 4 * u, oy + 98 * u);
                digitPath.lineTo(ox + 4 * u, oy + 69 * u);
                digitPath.lineTo(ox + 40 * u, oy + 69 * u);
                digitPath.lineTo(ox + 40 * u, oy + 62 * u);
                digitPath.lineTo(ox + 4 * u, oy + 62 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                break;
            }
            case 6: {
                digitPath.moveTo(ox + 3 * u, oy + 62 * u);
                digitPath.lineTo(ox + 3 * u, oy + 36 * u);
                digitPath.cubicTo(ox + 3 * u, oy + 12 * u, ox + 19 * u, oy + 2 * u, ox + 42 * u, oy + 2 * u);
                digitPath.lineTo(ox + 64 * u, oy + 2 * u);
                digitPath.lineTo(ox + 64 * u, oy + 28 * u);
                digitPath.lineTo(ox + 39 * u, oy + 28 * u);
                digitPath.cubicTo(ox + 33 * u, oy + 28 * u, ox + 30 * u, oy + 32 * u, ox + 30 * u, oy + 38 * u);
                digitPath.lineTo(ox + 45 * u, oy + 38 * u);
                digitPath.cubicTo(ox + 64 * u, oy + 38 * u, ox + 73 * u, oy + 50 * u, ox + 73 * u, oy + 68 * u);
                digitPath.cubicTo(ox + 73 * u, oy + 87 * u, ox + 60 * u, oy + 98 * u, ox + 38 * u, oy + 98 * u);
                digitPath.cubicTo(ox + 15 * u, oy + 98 * u, ox + 3 * u, oy + 84 * u, ox + 3 * u, oy + 62 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                // Inner cutout
                canvas.drawCircle(ox + 39 * u, oy + 69 * u, 11 * u, holePaint);
                break;
            }
            case 7: {
                digitPath.moveTo(ox + 3 * u, oy + 2 * u);
                digitPath.lineTo(ox + 71 * u, oy + 2 * u);
                digitPath.lineTo(ox + 71 * u, oy + 28 * u);
                digitPath.lineTo(ox + 43 * u, oy + 98 * u);
                digitPath.lineTo(ox + 11 * u, oy + 98 * u);
                digitPath.lineTo(ox + 38 * u, oy + 30 * u);
                digitPath.lineTo(ox + 3 * u, oy + 30 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                break;
            }
            case 8: {
                rectF.set(ox + 6 * u, oy + 2 * u, ox + 68 * u, oy + 52 * u);
                canvas.drawRoundRect(rectF, 24 * u, 24 * u, paint);
                rectF.set(ox + 3 * u, oy + 46 * u, ox + 71 * u, oy + 98 * u);
                canvas.drawRoundRect(rectF, 25 * u, 25 * u, paint);
                canvas.drawCircle(ox + 37 * u, oy + 27 * u, 9.5f * u, holePaint);
                canvas.drawCircle(ox + 37 * u, oy + 72 * u, 11 * u, holePaint);
                break;
            }
            case 9: {
                digitPath.moveTo(ox + 71 * u, oy + 38 * u);
                digitPath.lineTo(ox + 71 * u, oy + 64 * u);
                digitPath.cubicTo(ox + 71 * u, oy + 88 * u, ox + 55 * u, oy + 98 * u, ox + 32 * u, oy + 98 * u);
                digitPath.lineTo(ox + 10 * u, oy + 98 * u);
                digitPath.lineTo(ox + 10 * u, oy + 72 * u);
                digitPath.lineTo(ox + 35 * u, oy + 72 * u);
                digitPath.cubicTo(ox + 41 * u, oy + 72 * u, ox + 44 * u, oy + 68 * u, ox + 44 * u, oy + 62 * u);
                digitPath.lineTo(ox + 29 * u, oy + 62 * u);
                digitPath.cubicTo(ox + 10 * u, oy + 62 * u, ox + 2 * u, oy + 50 * u, ox + 2 * u, oy + 32 * u);
                digitPath.cubicTo(ox + 2 * u, oy + 13 * u, ox + 15 * u, oy + 2 * u, ox + 37 * u, oy + 2 * u);
                digitPath.cubicTo(ox + 60 * u, oy + 2 * u, ox + 71 * u, oy + 16 * u, ox + 71 * u, oy + 38 * u);
                digitPath.close();
                canvas.drawPath(digitPath, paint);
                canvas.drawCircle(ox + 36 * u, oy + 31 * u, 11 * u, holePaint);
                break;
            }
        }
    }

    // =========================================================================
    // Style 10: Analog Dial + Greeting + Digital Combo (reference screenshot!)
    // =========================================================================
    private void drawAnalogCombo(Canvas canvas, float w, float h, int hour24, int displayHour,
                                 int minute, int second) {
        float dialRadius = thumbnailMode ? Math.min(h * 0.36f, w * 0.19f) : Math.min(h * 0.34f, w * 0.19f);
        float gap = dialRadius * (thumbnailMode ? 0.38f : 0.42f);

        String timeStr = String.format(Locale.US, "%02d:%02d", displayHour, minute);
        if (showSeconds || thumbnailMode) {
            timeStr = timeStr + String.format(Locale.US, ":%02d", second);
        }

        textPaint.setTypeface(FontCache.getOswald(getContext()));
        textPaint.setTextSkewX(0f);
        textPaint.setShader(null);
        textPaint.setLetterSpacing(0.02f);
        textPaint.setFontFeatureSettings("tnum");
        float digitSize = dialRadius * (thumbnailMode ? 0.62f : 0.64f);
        textPaint.setTextSize(digitSize);
        float timeW = textPaint.measureText(timeStr);

        float totalW = dialRadius * 2f + gap + timeW;
        if (totalW > w * 0.88f) {
            float s = (w * 0.88f) / totalW;
            dialRadius *= s;
            gap *= s;
            digitSize *= s;
            textPaint.setTextSize(digitSize);
            timeW = textPaint.measureText(timeStr);
            totalW = dialRadius * 2f + gap + timeW;
        }

        float dialCx = (w - totalW) * 0.5f + dialRadius;
        float dialCy = h * 0.5f;

        // 1. Minimalist Analog Dial (60 radial ticks, NO border circle)
        for (int i = 0; i < 60; i++) {
            double angle = Math.toRadians(i * 6.0 - 90.0);
            boolean isHour = (i % 5 == 0);
            boolean isCardinal = (i % 15 == 0);
            float outerR = dialRadius;
            float innerR = dialRadius * (isCardinal ? 0.85f : isHour ? 0.88f : 0.94f);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            linePaint.setColor(isHour ? Color.argb(235, 255, 255, 255) : Color.argb(120, 255, 255, 255));
            linePaint.setStrokeWidth(Math.max(1f, dialRadius * (isHour ? 0.022f : 0.011f)));
            linePaint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(
                    dialCx + cos * innerR, dialCy + sin * innerR,
                    dialCx + cos * outerR, dialCy + sin * outerR,
                    linePaint
            );
        }

        // Cardinal numerals: 12, 3, 6, 9
        subPaint.setTypeface(FontCache.getCondensed());
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(dialRadius * 0.24f);
        subPaint.setColor(Color.argb(245, 255, 255, 255));
        float numR = dialRadius * 0.68f;
        drawCenteredText(canvas, "12", dialCx, dialCy - numR, subPaint);
        drawCenteredText(canvas, "3", dialCx + numR, dialCy, subPaint);
        drawCenteredText(canvas, "6", dialCx, dialCy + numR, subPaint);
        drawCenteredText(canvas, "9", dialCx - numR, dialCy, subPaint);

        // Hands
        double hourAngle = Math.toRadians(((hour24 % 12) + minute / 60.0) * 30.0 - 90.0);
        double minAngle = Math.toRadians((minute + second / 60.0) * 6.0 - 90.0);
        double secAngle = Math.toRadians(second * 6.0 - 90.0);

        // Hour hand (sleek skeleton white bar)
        drawSkeletonHand(canvas, dialCx, dialCy, hourAngle, dialRadius * 0.50f,
                dialRadius * 0.055f, Color.WHITE);
        // Minute hand (longer sleek skeleton white bar)
        drawSkeletonHand(canvas, dialCx, dialCy, minAngle, dialRadius * 0.72f,
                dialRadius * 0.044f, Color.WHITE);
        // Emerald green sweeping second hand + tail
        linePaint.setColor(Color.parseColor("#2ED573"));
        linePaint.setStrokeWidth(Math.max(1.2f, dialRadius * 0.018f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(
                dialCx - (float) Math.cos(secAngle) * dialRadius * 0.20f,
                dialCy - (float) Math.sin(secAngle) * dialRadius * 0.20f,
                dialCx + (float) Math.cos(secAngle) * dialRadius * 0.86f,
                dialCy + (float) Math.sin(secAngle) * dialRadius * 0.86f,
                linePaint
        );

        // Center pivot
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(Color.WHITE);
        canvas.drawCircle(dialCx, dialCy, Math.max(2f, dialRadius * 0.042f), shapePaint);
        shapePaint.setColor(Color.parseColor("#2ED573"));
        canvas.drawCircle(dialCx, dialCy, Math.max(1.2f, dialRadius * 0.022f), shapePaint);

        // 2. Right side: Greeting + Crisp Condensed Digital Clock
        float rightX = dialCx + dialRadius + gap;
        String greeting = getGreeting(hour24);

        subPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextSize(digitSize * 0.29f);
        subPaint.setColor(Color.parseColor("#9A9AA6"));
        float greetingY = dialCy - digitSize * 0.26f;
        canvas.drawText(greeting, rightX, greetingY, subPaint);

        textPaint.setColor(Color.parseColor("#F5F5F7"));
        textPaint.getTextBounds(timeStr, 0, timeStr.length(), textBounds);
        float timeBaseline = greetingY + textBounds.height() + digitSize * 0.16f;
        canvas.drawText(timeStr, rightX, timeBaseline, textPaint);

        if (!thumbnailMode && (showDate || showBattery)) {
            float metaY = timeBaseline + digitSize * 0.34f;
            subPaint.setTextSize(digitSize * 0.23f);
            subPaint.setColor(Color.argb(165, 255, 255, 255));
            String meta = "";
            if (showDate) {
                meta = fmtDateShort.format(nowDate).toUpperCase(Locale.getDefault());
            }
            if (showBattery) {
                String b = batteryPercent + "%" + (batteryCharging ? " ⚡" : "");
                meta = meta.isEmpty() ? b : (meta + "  ·  " + b);
            }
            canvas.drawText(meta, rightX, metaY, subPaint);
        }
    }

    private void drawSkeletonHand(Canvas canvas, float cx, float cy, double angle,
                                  float length, float width, int color) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate((float) Math.toDegrees(angle));
        float halfW = width * 0.5f;
        rectF.set(-width * 0.6f, -halfW, length, halfW);
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(color);
        canvas.drawRoundRect(rectF, halfW, halfW, shapePaint);
        // Subtle hollow inner slot for authentic skeleton watch look
        if (length > 18f) {
            rectF.set(length * 0.20f, -halfW * 0.42f, length * 0.80f, halfW * 0.42f);
            canvas.drawRoundRect(rectF, halfW * 0.3f, halfW * 0.3f, holePaint);
        }
        canvas.restore();
    }

    private void drawCenteredText(Canvas canvas, String text, float cx, float cy, Paint paint) {
        paint.getTextBounds(text, 0, text.length(), textBounds);
        canvas.drawText(text, cx, cy + textBounds.height() * 0.48f, paint);
    }

    private String getGreeting(int hour24) {
        if (hour24 >= 5 && hour24 < 12) return "Good morning";
        if (hour24 >= 12 && hour24 < 17) return "Good afternoon";
        if (hour24 >= 17 && hour24 < 21) return "Good evening";
        return "Good night";
    }

    // =========================================================================
    // Shared Meta Line (compact date + subtle moon/battery indicator below clock)
    // =========================================================================
    private void drawFooterMeta(Canvas canvas, float w, float h, float centerY, int tintColor) {
        if (thumbnailMode) {
            // Mirror the sleek tiny date + subtle amber dot/icon under each card in screenshot
            subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(Math.max(7f, h * 0.08f));
            subPaint.setColor(Color.argb(170, 220, 225, 235));
            String shortDate = fmtDateShort.format(nowDate).toUpperCase(Locale.getDefault());
            canvas.drawText(shortDate, w * 0.5f - h * 0.06f, centerY + h * 0.03f, subPaint);
            shapePaint.setShader(null);
            shapePaint.setStyle(Paint.Style.FILL);
            shapePaint.setColor(Color.parseColor("#FFCA28"));
            canvas.drawCircle(w * 0.5f + w * 0.14f, centerY, Math.max(2f, h * 0.025f), shapePaint);
            return;
        }

        if (!showDate && !showBattery) return;

        float metaSize = Math.max(12f, h * 0.042f);
        if (showDate) {
            drawDateLine(canvas, w * 0.5f, centerY, metaSize, Color.argb(185, 255, 255, 255));
        }
        if (showBattery) {
            float batY = showDate ? centerY + h * 0.08f : centerY;
            drawBatteryInline(canvas, w * 0.5f, batY, metaSize * 0.95f, tintColor, true);
        }
    }

    private void drawDateLine(Canvas canvas, float cx, float baselineY, float size, int color) {
        subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextSize(size);
        subPaint.setLetterSpacing(0.18f);
        subPaint.setColor(color);
        String text = (thumbnailMode ? fmtDateShort : fmtDateFull).format(nowDate).toUpperCase(Locale.getDefault());
        canvas.drawText(text, cx, baselineY, subPaint);
        subPaint.setLetterSpacing(0f);
    }

    private void drawBatteryInline(Canvas canvas, float cx, float cy, float textSize,
                                   int fillTint, boolean showPercent) {
        String label = batteryCharging ? batteryPercent + "% · Charging" : batteryPercent + "%";
        subPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextSize(textSize);
        subPaint.setFontFeatureSettings("tnum");

        float batW = textSize * 1.8f;
        float batH = textSize * 0.9f;
        float gap = textSize * 0.45f;
        float labelW = showPercent ? subPaint.measureText(label) : 0f;
        float totalW = batW + (showPercent ? gap + labelW : 0f);
        float startX = cx - totalW * 0.5f;

        // Battery outline
        float stroke = Math.max(1.2f, batH * 0.11f);
        linePaint.setColor(Color.argb(180, 255, 255, 255));
        linePaint.setStrokeWidth(stroke);
        linePaint.setStyle(Paint.Style.STROKE);
        float bodyRight = startX + batW - batW * 0.12f;
        rectF.set(startX, cy - batH * 0.5f, bodyRight, cy + batH * 0.5f);
        canvas.drawRoundRect(rectF, batH * 0.2f, batH * 0.2f, linePaint);
        linePaint.setStyle(Paint.Style.FILL);

        // Nub
        rectF.set(bodyRight + stroke * 0.6f, cy - batH * 0.22f, startX + batW, cy + batH * 0.22f);
        shapePaint.setShader(null);
        shapePaint.setStyle(Paint.Style.FILL);
        shapePaint.setColor(Color.argb(180, 255, 255, 255));
        canvas.drawRoundRect(rectF, 2f, 2f, shapePaint);

        // Fill
        int color = batteryCharging ? Color.parseColor("#69F0AE")
                : (batteryPercent <= 20 ? Color.parseColor("#FF5252") : fillTint);
        shapePaint.setColor(color);
        float pad = stroke * 1.3f;
        float maxFill = Math.max(0f, (bodyRight - pad) - (startX + pad));
        float fillW = maxFill * (batteryPercent / 100f);
        if (fillW > 0.5f) {
            rectF.set(startX + pad, cy - batH * 0.5f + pad, startX + pad + fillW, cy + batH * 0.5f - pad);
            canvas.drawRoundRect(rectF, batH * 0.1f, batH * 0.1f, shapePaint);
        }

        if (showPercent) {
            subPaint.setColor(Color.argb(200, 255, 255, 255));
            subPaint.getTextBounds(label, 0, label.length(), textBounds);
            canvas.drawText(label, startX + batW + gap, cy + textBounds.height() * 0.45f, subPaint);
        }
    }

    private float fitTextSize(Paint paint, String text, float maxWidth, float maxHeight) {
        float trial = 100f;
        paint.setTextSize(trial);
        float w = paint.measureText(text);
        paint.getTextBounds(text, 0, text.length(), textBounds);
        float h = Math.max(1f, textBounds.height());
        float scaleW = maxWidth / Math.max(1f, w);
        float scaleH = maxHeight / h;
        return trial * Math.min(scaleW, scaleH);
    }
}
