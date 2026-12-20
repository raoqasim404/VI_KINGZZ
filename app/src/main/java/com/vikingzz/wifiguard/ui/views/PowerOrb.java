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
 * The one big button. Colour and glyph carry the state:
 *   mint  = device is allowed on the network
 *   red   = device is blocked
 *   violet spin = talking to the router
 *
 * A slow breathing glow makes the target obvious without any text.
 */
public final class PowerOrb extends View {

    private static final float PRESS_SCALE = 0.955f;

    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progress = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private int accent = Ui.MINT;
    private boolean busy;
    private float breath;
    private float scale = 1f;
    private float spin;

    private RadialGradient discShader;
    private int shaderForColor = 0;
    private ValueAnimator breathAnim;
    private ValueAnimator spinAnim;
    private ValueAnimator pressAnim;

    public PowerOrb(Context c) {
        super(c);
        init();
    }

    private void init() {
        setClickable(true);
        setFocusable(true);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dpi(getContext(), 1f));
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeWidth(Ui.dpi(getContext(), 7f));
        glyph.setStrokeCap(Paint.Cap.ROUND);
        glyph.setColor(0xFFFFFFFF);
        progress.setStyle(Paint.Style.STROKE);
        progress.setStrokeWidth(Ui.dpi(getContext(), 3f));
        progress.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        discShader = null;
    }

    public void setAccent(int color) {
        if (this.accent == color) {
            return;
        }
        this.accent = color;
        discShader = null;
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
            spinAnim = ValueAnimator.ofFloat(0f, 360f);
            spinAnim.setDuration(1100L);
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
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (breathAnim == null) {
            breathAnim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            breathAnim.setDuration(3200L);
            breathAnim.setRepeatCount(ValueAnimator.INFINITE);
            breathAnim.setInterpolator(new LinearInterpolator());
            breathAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    breath = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            breathAnim.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (breathAnim != null) {
            breathAnim.cancel();
            breathAnim = null;
        }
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
        float max = Math.min(getWidth(), getHeight()) / 2f;
        float r = max - Ui.dp(getContext(), 16f);

        float breathe = (float) (Math.sin(breath) * 0.5 + 0.5);
        float glowR = r * (1.10f + 0.05f * breathe);

        canvas.save();
        canvas.scale(scale, scale, cx, cy);

        glow.setShader(null);
        glow.setColor(Ui.alpha(accent, 0.10f + 0.05f * breathe));
        canvas.drawCircle(cx, cy, glowR, glow);

        if (discShader == null || shaderForColor != accent) {
            discShader = new RadialGradient(cx, cy - r * 0.45f, r * 1.5f,
                    new int[]{Ui.alpha(accent, 0.34f), Ui.alpha(accent, 0.12f), 0x05000000},
                    new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP);
            shaderForColor = accent;
        }
        disc.setShader(discShader);
        canvas.drawCircle(cx, cy, r, disc);

        ring.setColor(Ui.alpha(accent, 0.42f));
        canvas.drawCircle(cx, cy, r, ring);
        ring.setColor(0x14FFFFFF);
        canvas.drawCircle(cx, cy, r * 0.80f, ring);

        // power glyph
        float gr = r * 0.30f;
        oval.set(cx - gr, cy - gr + r * 0.06f, cx + gr, cy + gr + r * 0.06f);
        glyph.setColor(0xFFFFFFFF);
        glyph.setAlpha(235);
        canvas.drawArc(oval, 132f, 276f, false, glyph);
        canvas.drawLine(cx, cy - r * 0.42f, cx, cy - r * 0.10f, glyph);

        if (busy) {
            oval.set(cx - r * 1.02f, cy - r * 1.02f, cx + r * 1.02f, cy + r * 1.02f);
            progress.setColor(Ui.alpha(Ui.VIOLET, 0.95f));
            canvas.drawArc(oval, spin, 96f, false, progress);
            progress.setColor(0x1AFFFFFF);
            canvas.drawArc(oval, spin + 180f, 96f, false, progress);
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
        pressAnim.setDuration(160L);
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
