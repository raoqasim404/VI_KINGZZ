package com.vikingzz.wifiguard.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Design tokens + tiny view factory. Keeping the whole visual language in one
 * file keeps the screens readable and consistent.
 */
public final class Ui {

    public static final int BG_TOP = 0xFF07060E;
    public static final int BG_BOTTOM = 0xFF141026;

    public static final int VIOLET = 0xFF7C5CFF;
    public static final int MINT = 0xFF2BE8C4;
    public static final int DANGER = 0xFFFF4767;
    public static final int AMBER = 0xFFFFB020;

    public static final int TEXT = 0xFFF4F2FF;
    public static final int DIM = 0xFF9B96B8;
    public static final int FAINT = 0xFF6A6585;

    private static Typeface BLACK;
    private static Typeface MEDIUM;
    private static Typeface REGULAR;
    private static Typeface MONO;

    private Ui() {
    }

    // ------------------------------------------------------------ metrics

    public static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static int dpi(Context c, float v) {
        return Math.round(dp(c, v));
    }

    public static int sp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics()));
    }

    // ------------------------------------------------------------ type

    public static Typeface black() {
        if (BLACK == null) {
            BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);
        }
        return BLACK;
    }

    public static Typeface medium() {
        if (MEDIUM == null) {
            MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }
        return MEDIUM;
    }

    public static Typeface regular() {
        if (REGULAR == null) {
            REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
        }
        return REGULAR;
    }

    public static Typeface mono() {
        if (MONO == null) {
            MONO = Typeface.create("monospace", Typeface.NORMAL);
        }
        return MONO;
    }

    // ------------------------------------------------------------ drawables

    public static GradientDrawable solid(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** The frosted panel used for every card. */
    public static Drawable card(Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x1AFFFFFF, 0x0AFFFFFF});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(c, 22));
        d.setStroke(Math.max(1, dpi(c, 1)), 0x22FFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), d, null);
    }

    public static Drawable cardFlat(Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x16FFFFFF, 0x08FFFFFF});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(c, 22));
        d.setStroke(Math.max(1, dpi(c, 1)), 0x1FFFFFFF);
        return d;
    }

    public static Drawable pill(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(999);
        if (stroke != 0) {
            d.setStroke(1, stroke);
        }
        return d;
    }

    public static Drawable circularButton(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0x14FFFFFF);
        d.setStroke(Math.max(1, dpi(c, 1)), 0x22FFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), d, null);
    }

    /** Filled accent button (CTA). */
    public static Drawable primaryButton(Context c, int from, int to) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{from, to});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(c, 18));
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), d, null);
    }

    public static Drawable inputBackground(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(0x14FFFFFF);
        d.setCornerRadius(dp(c, 16));
        d.setStroke(Math.max(1, dpi(c, 1)), 0x26FFFFFF);
        return d;
    }

    // ------------------------------------------------------------ widgets

    public static TextView text(Context c, CharSequence s, float sizeSp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setTypeface(tf == null ? regular() : tf);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView headline(Context c, CharSequence s, float sizeSp) {
        TextView t = text(c, s, sizeSp, TEXT, black());
        t.setLetterSpacing(-0.02f);
        return t;
    }

    public static TextView label(Context c, CharSequence s) {
        TextView t = text(c, s, 11f, FAINT, medium());
        t.setAllCaps(true);
        t.setLetterSpacing(0.16f);
        return t;
    }

    public static ImageView icon(Context c, int res, int tint, float sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        int px = dpi(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    public static View dot(Context c, int color, float sizeDp) {
        View v = new View(c);
        int px = dpi(c, sizeDp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px, px);
        v.setLayoutParams(lp);
        v.setBackground(oval(color));
        return v;
    }

    public static View spacer(Context c, float hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpi(c, hDp)));
        return v;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View space(Context c, float wDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dpi(c, wDp), 1));
        return v;
    }

    public static View flexible(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static int alpha(int color, float a) {
        int al = Math.round(Color.alpha(color) * a);
        return Color.argb(clamp(al), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int mix(int a, int b, float t) {
        float u = Math.max(0f, Math.min(1f, t));
        return Color.argb(
                Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * u),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * u),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * u),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * u));
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }
}
