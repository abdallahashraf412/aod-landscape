package com.aod.landscape;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/** Opening animation: dots gather into the logo, then the name, the author and a shine. */
final class SplashView extends View {
    private static final int COUNT = 900, GRID = 30;
    private static final float DURATION = 2.6f;

    private final Bitmap logo;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint background = new Paint();
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Matrix matrix = new Matrix();
    private final float[] startX = new float[COUNT], startY = new float[COUNT], delay = new float[COUNT];
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, DURATION);
    private final float[][] points = new float[3][COUNT * 2];
    private final int[] counts = new int[3];
    private LinearGradient gradient;
    private float time;
    private boolean finished;

    private final Runnable beforeFade;

    SplashView(Context c, Runnable beforeFade) {
        super(c);
        this.beforeFade = beforeFade;
        logo = BitmapFactory.decodeResource(getResources(), R.drawable.splash_logo);
        // Three loose clusters, in units of the view width, around the logo centre.
        float[][] clusters = {{-0.28f, -0.22f}, {-0.02f, -0.33f}, {0.27f, 0.12f}};
        Random r = new Random(7);
        for (int i = 0; i < COUNT; i++) {
            float[] k = clusters[i % clusters.length];
            startX[i] = k[0] + (float) r.nextGaussian() * 0.08f;
            startY[i] = k[1] + (float) r.nextGaussian() * 0.08f;
            delay[i] = r.nextFloat() * 0.15f;
        }
        setClickable(true);
        setOnClickListener(v -> finish());
        animator.setDuration((long) (DURATION * 1000));
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            time = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                finish();
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // The activity's first layout is slow; start after it so no frames are skipped.
        postOnAnimation(() -> postOnAnimation(() -> {
            if (!finished) animator.start();
        }));
    }

    @Override
    protected void onDetachedFromWindow() {
        finished = true;
        animator.cancel();
        super.onDetachedFromWindow();
    }

    private void finish() {
        if (finished) return;
        finished = true;
        if (beforeFade != null) beforeFade.run();
        animate().alpha(0f).setDuration(300).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.removeView(this);
        }).start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        background.setShader(new RadialGradient(w * 0.5f, h * 0.39f, Math.max(w, h) * 0.45f,
                new int[]{0xff0c1a2b, 0xff050a12, 0xff030509}, new float[]{0f, 0.6f, 1f},
                Shader.TileMode.CLAMP));
    }

    private static float progress(float t, float from, float to) {
        return Math.max(0f, Math.min(1f, (t - from) / (to - from)));
    }

    private static float ease(float x) {
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float unit = Math.min(w, h * 0.5f);
        float size = unit * 0.39f, cx = w * 0.5f, cy = h * 0.39f;
        box.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        c.drawRect(0, 0, w, h, background);

        float wipe = progress(time, 0.6f, 0.83f);
        float wipeX = box.left + size * wipe;
        if (wipe > 0f) {
            c.save();
            c.clipRect(box.left, box.top, wipeX, box.bottom);
            paint.setAlpha(255);
            c.drawBitmap(logo, null, box, paint);
            c.restore();
        }
        if (wipe < 1f) drawDots(c, unit, cx, cy, size, wipe > 0f ? wipeX : -1f);

        drawShine(c, size, progress(time, 1.8f, 2.15f));
        drawName(c, unit, cx, h * 0.548f);
        drawAuthor(c, unit, cx, h);
    }

    private void drawDots(Canvas c, float unit, float cx, float cy, float size, float hideLeftOf) {
        counts[0] = counts[1] = counts[2] = 0;
        for (int i = 0; i < COUNT; i++) {
            float tx = cx + ((i % GRID + 0.5f) / GRID - 0.5f) * size * 0.97f;
            float ty = cy + ((i / GRID + 0.5f) / GRID - 0.5f) * size * 0.97f;
            float p = smooth(progress(time, delay[i], 0.5f + delay[i]));
            float sx = cx + startX[i] * unit, sy = cy + startY[i] * unit;
            float x = sx + (tx - sx) * p, y = sy + (ty - sy) * p;
            if (x < hideLeftOf) continue;
            int colour = i % 11 == 0 ? 0 : (i % 3 == 0 ? 1 : 2);
            points[colour][counts[colour]++] = x;
            points[colour][counts[colour]++] = y;
        }
        dot.setStrokeCap(Paint.Cap.ROUND);
        dot.setStrokeWidth(Math.max(3f, unit * 0.007f));
        int[] colours = {0xff29a9f0, 0xffe8f2ff, 0xff86acd6};
        for (int k = 0; k < 3; k++) {
            dot.setColor(colours[k]);
            c.drawPoints(points[k], 0, counts[k], dot);
        }
    }

    private static float smooth(float x) {
        return x * x * (3f - 2f * x);
    }

    private void drawShine(Canvas c, float size, float p) {
        if (p <= 0f || p >= 1f) return;
        float band = size * 0.22f;
        if (gradient == null) {
            gradient = new LinearGradient(0, 0, band, band * 0.5f,
                    new int[]{0x00ffffff, 0x88ffffff, 0x00ffffff}, null, Shader.TileMode.CLAMP);
        }
        matrix.setTranslate(box.left - band + (size + band * 2) * p, box.top);
        gradient.setLocalMatrix(matrix);
        shine.setShader(gradient);
        // Paint the band only where the logo has pixels.
        int layer = c.saveLayer(box, null);
        c.drawBitmap(logo, null, box, paint);
        shine.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        c.drawRect(box, shine);
        c.restoreToCount(layer);
    }

    private void drawName(Canvas c, float unit, float cx, float baseline) {
        String name = "Tech Dose";
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(unit * 0.095f);
        float x = cx - paint.measureText(name) / 2;
        for (int i = 0; i < name.length(); i++) {
            String letter = name.substring(i, i + 1);
            float p = ease(progress(time, 1.05f + i * 0.06f, 1.25f + i * 0.06f));
            paint.setColor(i < 4 ? 0xfff5f7fa : 0xff29a9f0);
            paint.setAlpha((int) (255 * p));
            c.drawText(letter, x, baseline + (1f - p) * unit * 0.03f, paint);
            x += paint.measureText(letter);
        }
    }

    private void drawAuthor(Canvas c, float unit, float cx, float h) {
        float p = ease(progress(time, 1.45f, 1.85f));
        float rise = (1f - p) * unit * 0.03f;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(unit * 0.033f);
        paint.setColor(0xff8a93a3);
        paint.setAlpha((int) (255 * p));
        c.drawText("by", cx, h * 0.90f + rise, paint);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(unit * 0.047f);
        paint.setColor(0xfff5f7fa);
        paint.setAlpha((int) (255 * p));
        c.drawText("Abdallah Ashraf", cx, h * 0.93f + rise, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }
}
