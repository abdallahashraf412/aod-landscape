package com.aod.landscape;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Soft colour blobs behind the settings, so the glass cards have something to refract. */
public class GlassBackground extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GlassBackground(Context c, AttributeSet a) {
        super(c, a);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        blob(canvas, w * 0.05f, h * 0.08f, w * 0.85f, R.color.blob_1);
        blob(canvas, w * 1.0f, h * 0.40f, w * 0.80f, R.color.blob_2);
        blob(canvas, w * 0.10f, h * 0.85f, w * 0.90f, R.color.blob_3);
    }

    private void blob(Canvas canvas, float x, float y, float r, int color) {
        if (r <= 0) return;
        int c = getContext().getColor(color);
        paint.setShader(new RadialGradient(x, y, r, c, c & 0x00ffffff, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r, paint);
    }
}
