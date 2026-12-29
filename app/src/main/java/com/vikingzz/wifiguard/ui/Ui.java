package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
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
 * One palette, one type scale, one set of shapes.
 *
 * The app is deliberately light: warm paper white, near-black ink, and a single
 * saturated colour that only ever means state (green = allowed, red = blocked).
 * No gradients, no purple, no decorative chrome.
 */
public final class Ui {

    /** Warm paper white - the canvas, and most of the screen. */
    public static final int BG = 0xFFFBFAF7;
    /** Pure white for cards sitting on the canvas. */
    public static final int SURFACE = 0xFFFFFFFF;
    /** Near-black with a warm cast, for all body text. */
    public static final int INK = 0xFF15140F;
    /** Secondary text. */
    public static final int INK_SOFT = 0xFF6B675C;
    /** Tertiary text, metalabels. */
    public static final int INK_FAINT = 0xFFA8A399;
    /** Hairline rules and outlines. */
    public static final int HAIR = 0xFFE6E2D8;
    /** Subtle fill for inputs / chips. */
    public static final int WASH = 0xFFF3F1EA;

    public static final int GREEN = 0xFF17A34A;
    public static final int GREEN_DEEP = 0xFF0E7A37;
    public static final int GREEN_WASH = 0xFFE8F5EC;

    public static final int RED = 0xFFD92D20;
    public static final int RED_DEEP = 0xFFA81E13;
    public static final int RED_WASH = 0xFFFBEAE7;

    public static final int AMBER = 0xFFB45309;

    // Names the secondary screens were written against. They now all resolve to
    // the light palette above, so nothing on screen can drift back to the old look.
    /** @deprecated use {@link #INK} */
    public static final int TEXT = INK;
    /** @deprecated use {@link #INK_SOFT} */
    public static final int DIM = INK_SOFT;
    /** @deprecated use {@link #INK_FAINT} */
    public static final int FAINT = INK_FAINT;
    /** @deprecated use {@link #BG} */
    public static final int BG_TOP = BG;
    /** @deprecated use {@link #GREEN} */
    public static final int MINT = GREEN;
    /** @deprecated use {@link #GREEN} */
    public static final int VIOLET = GREEN;
    /** @deprecated use {@link #RED} */
    public static final int DANGER = RED;

    private static Typeface BOLD;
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

    // -------------------------------------------------------------- type

    public static Typeface bold() {
        if (BOLD == null) {
            BOLD = Typeface.create("sans-serif", Typeface.BOLD);
        }
        return BOLD;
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

    /**
     * Paper-white system bars with dark icons. The theme attribute for dark
     * navigation icons only exists from API 27, so older devices (and only
     * them) get a dark bar instead of white-on-white buttons.
     */
    public static void applySystemBars(Activity a) {
        a.getWindow().setStatusBarColor(BG);
        if (Build.VERSION.SDK_INT >= 26) {
            a.getWindow().setNavigationBarColor(BG);
            View d = a.getWindow().getDecorView();
            d.setSystemUiVisibility(d.getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            a.getWindow().setNavigationBarColor(INK);
        }
    }

    // --------------------------------------------------------- drawables

    public static GradientDrawable solid(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable oval(int color) {        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static GradientDrawable pill(int fill, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(999);
        if (strokeColor != 0) {
            d.setStroke(1, strokeColor);
        }
        return d;
    }

    /** White card on paper: hairline outline, no shadow, generous radius. */
    public static Drawable card(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(SURFACE);
        d.setCornerRadius(dp(c, 20));
        d.setStroke(Math.max(1, dpi(c, 1)), HAIR);
        return new RippleDrawable(ColorStateList.valueOf(0x14000000), d, null);
    }

    public static Drawable cardFlat(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(SURFACE);
        d.setCornerRadius(dp(c, 20));
        d.setStroke(Math.max(1, dpi(c, 1)), HAIR);
        return d;
    }

    /** Circular icon button: white fill, hairline ring, ink glyph. */
    public static Drawable iconButton(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(SURFACE);
        d.setStroke(Math.max(1, dpi(c, 1)), HAIR);
        return new RippleDrawable(ColorStateList.valueOf(0x14000000), d, null);
    }

    public static Drawable primaryButton(Context c, int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(c, 16));
        return new RippleDrawable(ColorStateList.valueOf(0x22000000), d, null);
    }

    public static Drawable input(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(WASH);
        d.setCornerRadius(dp(c, 14));
        d.setStroke(Math.max(1, dpi(c, 1)), HAIR);
        return d;
    }

    // ----------------------------------------------------------- widgets

    public static TextView text(Context c, CharSequence s, float sizeSp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setTypeface(tf == null ? regular() : tf);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** The one big number/name on a screen. */
    public static TextView display(Context c, CharSequence s, float sizeSp) {
        TextView t = text(c, s, sizeSp, INK, bold());
        t.setLetterSpacing(-0.015f);
        return t;
    }

    /** Small uppercase metalabel. */
    public static TextView label(Context c, CharSequence s) {
        TextView t = text(c, s, 10.5f, INK_FAINT, medium());
        t.setAllCaps(true);
        t.setLetterSpacing(0.18f);
        return t;
    }

    public static TextView body(Context c, CharSequence s) {
        TextView t = text(c, s, 13f, INK_SOFT, regular());
        t.setLineSpacing(dp(c, 3f), 1f);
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
        v.setLayoutParams(new LinearLayout.LayoutParams(px, px));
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

    /** A 1dp rule. */
    public static View rule(Context c) {
        View v = new View(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpi(c, 1)));
        v.setLayoutParams(lp);
        v.setBackgroundColor(HAIR);
        return v;
    }

    /** Large screen title used by the secondary screens. */
    public static TextView headline(Context c, CharSequence s, float sizeSp) {
        TextView t = display(c, s, sizeSp);
        t.setLineSpacing(dp(c, 4f), 1f);
        return t;
    }

    /** @deprecated use {@link #bold()} */
    public static Typeface black() {
        return bold();
    }

    /** @deprecated use {@link #input(Context)} */
    public static Drawable inputBackground(Context c) {
        return input(c);
    }

    /** @deprecated keep the two-colour call shape; the fill wins, shade ignored. */
    public static Drawable primaryButton(Context c, int fill, int shade) {
        return primaryButton(c, fill);
    }

    public static int alpha(int color, float a) {
        int al = Math.round(Color.alpha(color) * Math.max(0f, Math.min(1f, a)));
        return Color.argb(al, Color.red(color), Color.green(color), Color.blue(color));
    }
}
