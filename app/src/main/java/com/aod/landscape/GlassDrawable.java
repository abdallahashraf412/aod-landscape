package com.aod.landscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** A translucent pane with a light-catching rim. */
final class GlassDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float radius;
    private final int top, bottom, bright, faint;

    GlassDrawable(Context c, float radiusDp) {
        float d = c.getResources().getDisplayMetrics().density;
        radius = radiusDp * d;
        top = c.getColor(R.color.glass_fill_top);
        bottom = c.getColor(R.color.glass_fill_bottom);
        bright = c.getColor(R.color.glass_rim);
        faint = c.getColor(R.color.glass_rim_faint);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(1.3f * d);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        box.set(b);
        box.inset(rim.getStrokeWidth() / 2, rim.getStrokeWidth() / 2);
        fill.setShader(new LinearGradient(0, box.top, 0, box.bottom, top, bottom, Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(box.left, box.top, box.right, box.bottom,
                new int[]{bright, faint, faint, bright}, new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawRoundRect(box, radius, radius, fill);
        canvas.drawRoundRect(box, radius, radius, rim);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter filter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
