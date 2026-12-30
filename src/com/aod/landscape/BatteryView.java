package com.aod.landscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class BatteryView extends View {

    private int level = 85;
    private boolean charging = false;
    private int accentColor = Color.parseColor("#90CAF9");

    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint boltGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bodyRect = new RectF();
    private final RectF fillRect = new RectF();
    private final RectF nubRect = new RectF();
    private final Path boltPath = new Path();

    public BatteryView(Context context) {
        super(context);
        init();
    }

    public BatteryView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BatteryView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setColor(Color.argb(180, 255, 255, 255));
        fillPaint.setStyle(Paint.Style.FILL);
        nubPaint.setStyle(Paint.Style.FILL);
        nubPaint.setColor(Color.argb(180, 255, 255, 255));
        boltPaint.setStyle(Paint.Style.FILL);
        boltPaint.setColor(Color.parseColor("#0A0A0D"));
        boltGlowPaint.setStyle(Paint.Style.STROKE);
        boltGlowPaint.setColor(Color.WHITE);
    }

    public void setBatteryState(int percent, boolean isCharging) {
        int clamped = Math.max(0, Math.min(100, percent));
        if (this.level != clamped || this.charging != isCharging) {
            this.level = clamped;
            this.charging = isCharging;
            invalidate();
        }
    }

    public void setAccentColor(int color) {
        this.accentColor = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float stroke = Math.max(1.5f, h * 0.1f);
        outlinePaint.setStrokeWidth(stroke);

        float nubWidth = w * 0.09f;
        float nubHeight = h * 0.42f;
        float bodyRight = w - nubWidth - stroke * 0.8f;

        bodyRect.set(stroke * 0.5f, stroke * 0.5f, bodyRight, h - stroke * 0.5f);
        float corner = h * 0.22f;
        canvas.drawRoundRect(bodyRect, corner, corner, outlinePaint);

        // Terminal nub
        float nubLeft = bodyRight + stroke * 0.4f;
        nubRect.set(nubLeft, (h - nubHeight) * 0.5f, w, (h + nubHeight) * 0.5f);
        canvas.drawRoundRect(nubRect, nubWidth * 0.4f, nubWidth * 0.4f, nubPaint);

        // Fill color
        int fillColor;
        if (charging) {
            fillColor = Color.parseColor("#69F0AE");
        } else if (level <= 20) {
            fillColor = Color.parseColor("#FF5252");
        } else {
            fillColor = accentColor;
        }
        fillPaint.setColor(fillColor);

        float pad = stroke * 1.4f;
        float innerLeft = bodyRect.left + pad;
        float innerTop = bodyRect.top + pad;
        float innerRight = bodyRect.right - pad;
        float innerBottom = bodyRect.bottom - pad;
        float maxFillW = Math.max(0, innerRight - innerLeft);
        float actualFillW = maxFillW * (level / 100f);

        if (actualFillW > 0.5f) {
            fillRect.set(innerLeft, innerTop, innerLeft + actualFillW, innerBottom);
            float innerCorner = Math.max(1f, corner * 0.5f);
            canvas.drawRoundRect(fillRect, innerCorner, innerCorner, fillPaint);
        }

        // Charging bolt overlay
        if (charging) {
            float cx = bodyRect.centerX();
            float cy = bodyRect.centerY();
            float bh = h * 0.56f;
            float bw = bh * 0.58f;
            boltPath.reset();
            boltPath.moveTo(cx + bw * 0.1f, cy - bh * 0.5f);
            boltPath.lineTo(cx - bw * 0.42f, cy + bh * 0.06f);
            boltPath.lineTo(cx - bw * 0.02f, cy + bh * 0.06f);
            boltPath.lineTo(cx - bw * 0.15f, cy + bh * 0.5f);
            boltPath.lineTo(cx + bw * 0.42f, cy - bh * 0.08f);
            boltPath.lineTo(cx + bw * 0.02f, cy - bh * 0.08f);
            boltPath.close();

            boltGlowPaint.setStrokeWidth(Math.max(1f, stroke * 0.6f));
            canvas.drawPath(boltPath, boltGlowPaint);
            canvas.drawPath(boltPath, boltPaint);
        }
    }
}
