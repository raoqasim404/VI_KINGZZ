package com.vikingzz.wifiguard.ui.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import com.vikingzz.wifiguard.ui.Ui;

/**
 * The button. A solid disc that is green when the device is allowed and red when
 * it is blocked, with a white power glyph. Flat colour, soft contact shadow, no
 * gradients on the face - the colour *is* the state.
 */
public final class PowerOrb extends View {

    private static final float PRESS_SCALE = 0.955f;

    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spinner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc = new RectF();

    private int accent = Ui.GREEN;
    private int shadowFor = 0;
    private float scale = 1f;
    private float spin;
    private boolean busy;

    private ValueAnimator spinAnim;
    private ValueAnimator pressAnim;

    public PowerOrb(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeCap(Paint.Cap.ROUND);
        glyph.setColor(0xFFFFFFFF);
        spinner.setStyle(Paint.Style.STROKE);
        spinner.setStrokeCap(Paint.Cap.ROUND);
        spinner.setColor(0xFFFFFFFF);
    }

    public void setAccent(int color) {
        if (this.accent == color) {
            return;
        }
        this.accent = color;
        invalidate();
    }

    public int accent() {
        return accent;
    }

    public void setBusy(boolean busy) {
        if (this.busy == busy) {
            return;
        }
        this.busy = busy;
        if (busy) {
            spinner.setStrokeWidth(Ui.dpi(getContext(), 4f));
            spinAnim = ValueAnimator.ofFloat(0f, 360f);
            spinAnim.setDuration(1000L);
            spinAnim.setRepeatCount(ValueAnimator.INFINITE);
            spinAnim.setInterpolator(new LinearInterpolator());
            spinAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    spin = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            spinAnim.start();
        } else if (spinAnim != null) {
            spinAnim.cancel();
            spinAnim = null;
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (spinAnim != null) {
            spinAnim.cancel();
            spinAnim = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - Ui.dp(getContext(), 14f);

        canvas.save();
        canvas.scale(scale, scale, cx, cy);

        // neutral contact shadow: depth, not a coloured halo
        if (shadowFor != 1) {
            shadow.setShader(new RadialGradient(cx, cy + r * 0.10f, r * 1.10f,
                    new int[]{0x2E000000, 0x14000000, 0x00000000},
                    new float[]{0.70f, 0.88f, 1f}, Shader.TileMode.CLAMP));
            shadowFor = 1;
        }
        canvas.drawCircle(cx, cy + r * 0.06f, r * 1.08f, shadow);

        face.setColor(accent);
        canvas.drawCircle(cx, cy, r, face);

        // power glyph, optically centred: stem gap at the top
        float gr = r * 0.30f;
        float gy = cy + r * 0.09f;
        glyph.setStrokeWidth(Ui.dp(getContext(), 7.2f));
        arc.set(cx - gr, gy - gr, cx + gr, gy + gr);
        canvas.drawArc(arc, 305f, 290f, false, glyph);
        canvas.drawLine(cx, gy - r * 0.48f, cx, gy - r * 0.02f, glyph);

        if (busy) {
            float sr = r * 0.80f;
            arc.set(cx - sr, cy - sr, cx + sr, cy + sr);
            spinner.setStrokeWidth(Ui.dp(getContext(), 3.5f));
            spinner.setAlpha(235);
            canvas.drawArc(arc, spin, 78f, false, spinner);
            spinner.setAlpha(80);
            canvas.drawArc(arc, spin + 180f, 60f, false, spinner);
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animateScale(PRESS_SCALE);
                return true;
            case MotionEvent.ACTION_CANCEL:
                animateScale(1f);
                return true;
            case MotionEvent.ACTION_UP:
                animateScale(1f);
                if (isEnabled()) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    performClick();
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void animateScale(final float target) {
        if (pressAnim != null) {
            pressAnim.cancel();
        }
        final float from = scale;
        pressAnim = ValueAnimator.ofFloat(0f, 1f);
        pressAnim.setDuration(150L);
        pressAnim.setInterpolator(new DecelerateInterpolator());
        pressAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                scale = from + (target - from) * t;
                invalidate();
            }
        });
        pressAnim.start();
    }
}
