package com.vikingzz.wifiguard.ui.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.vikingzz.wifiguard.ui.Ui;

/**
 * The app background: a deep vertical gradient with two soft coloured lights
 * that drift very slowly. Shaders are built once per size change and moved with
 * a local matrix, so the animation is three draw calls per frame.
 */
public final class AuroraView extends View {

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint violetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();

    private LinearGradient base;
    private RadialGradient violet;
    private RadialGradient mint;
    private ValueAnimator anim;
    private float phase;

    private float w;
    private float h;

    public AuroraView(Context c) {
        super(c);
        init();
    }

    public AuroraView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        violetPaint.setStyle(Paint.Style.FILL);
        mintPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldw, int oldh) {
        super.onSizeChanged(width, height, oldw, oldh);
        w = Math.max(1, width);
        h = Math.max(1, height);

        base = new LinearGradient(0, 0, 0, h,
                Ui.BG_TOP, Ui.BG_BOTTOM, Shader.TileMode.CLAMP);
        basePaint.setShader(base);

        float r1 = Math.max(w, h) * 0.62f;
        violet = new RadialGradient(0, 0, r1, new int[]{
                Ui.alpha(Ui.VIOLET, 0.55f),
                Ui.alpha(Ui.VIOLET, 0.18f),
                0x00000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        violetPaint.setShader(violet);

        float r2 = Math.max(w, h) * 0.5f;
        mint = new RadialGradient(0, 0, r2, new int[]{
                Ui.alpha(Ui.MINT, 0.22f),
                0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        mintPaint.setShader(mint);

        startIfNeeded();
    }

    private void startIfNeeded() {
        if (anim != null || w <= 0) {
            return;
        }
        anim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        anim.setDuration(21000L);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                phase = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startIfNeeded();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (base == null) {
            canvas.drawColor(Ui.BG_TOP);
            return;
        }
        canvas.drawRect(0, 0, w, h, basePaint);

        float dx = (float) Math.sin(phase) * w * 0.10f;
        float dy = (float) Math.cos(phase * 0.8f) * h * 0.05f;
        matrix.setTranslate(w * 0.18f + dx, h * 0.20f + dy);
        violet.setLocalMatrix(matrix);
        canvas.drawRect(0, 0, w, h, violetPaint);

        float dx2 = (float) Math.cos(phase * 0.7f) * w * 0.12f;
        float dy2 = (float) Math.sin(phase * 0.9f) * h * 0.06f;
        matrix.setTranslate(w * 0.86f + dx2, h * 0.78f + dy2);
        mint.setLocalMatrix(matrix);
        canvas.drawRect(0, 0, w, h, mintPaint);
    }
}
