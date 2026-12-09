package com.ub.downloader;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Dark premium design helpers (same palette as the old app). */
public class Ui {
    public static final int BG = Color.parseColor("#070D1A");
    public static final int CARD = Color.parseColor("#101A2E");
    public static final int CARD_2 = Color.parseColor("#16233C");
    public static final int STROKE = Color.parseColor("#22304F");
    public static final int TEXT = Color.parseColor("#EAF2FF");
    public static final int TEXT_MID = Color.parseColor("#93A7C4");
    public static final int CYAN = Color.parseColor("#38E1FF");
    public static final int VIOLET = Color.parseColor("#8B7BFF");
    public static final int GREEN = Color.parseColor("#1E9E6A");
    public static final int GREEN_BRIGHT = Color.parseColor("#2FBF82");
    public static final int RED = Color.parseColor("#FF6B81");
    public static final int AMBER = Color.parseColor("#F2B134");
    public static final int PRIMARY_DEEP = Color.parseColor("#0A2E6E");

    public static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable rounded(Context ctx, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(ctx, radiusDp));
        return g;
    }

    public static GradientDrawable roundedStroke(Context ctx, int color, int strokeColor,
                                                 float radiusDp) {
        GradientDrawable g = rounded(ctx, color, radiusDp);
        g.setStroke(Math.max(1, dp(ctx, 1)), strokeColor);
        return g;
    }

    public static GradientDrawable grad(Context ctx, int[] colors, float radiusDp,
                                        GradientDrawable.Orientation o) {
        GradientDrawable g = new GradientDrawable(o, colors);
        g.setCornerRadius(dp(ctx, radiusDp));
        return g;
    }

    public static GradientDrawable primaryGradient(Context ctx) {
        return grad(ctx, new int[]{Color.parseColor("#1550B8"),
                        Color.parseColor("#0A2E6E"), Color.parseColor("#071733")},
                0, GradientDrawable.Orientation.TL_BR);
    }

    public static GradientDrawable brandGradient(Context ctx, float radiusDp) {
        return grad(ctx, new int[]{CYAN, VIOLET}, radiusDp,
                GradientDrawable.Orientation.LEFT_RIGHT);
    }

    public static GradientDrawable greenGradient(Context ctx, float radiusDp) {
        return grad(ctx, new int[]{GREEN_BRIGHT, GREEN}, radiusDp,
                GradientDrawable.Orientation.LEFT_RIGHT);
    }

    public static RippleDrawable ripple(GradientDrawable base, int rippleColor) {
        int a = Math.round(Color.alpha(rippleColor) * 0.4f);
        int c = Color.argb(a, Color.red(rippleColor), Color.green(rippleColor), Color.blue(rippleColor));
        return new RippleDrawable(ColorStateList.valueOf(c), base, null);
    }

    public static void shadow(Context ctx, View v) {
        v.setElevation(dp(ctx, 4));
    }

    public static TextView text(Context ctx, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s != null ? s : "");
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLetterSpacing(0.01f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static android.widget.Button button(Context ctx, String label,
                                               GradientDrawable bg, int textColor) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setBackground(ripple(bg, Color.WHITE));
        b.setAllCaps(false);
        shadow(ctx, b);
        return b;
    }

    public static android.widget.Button ghostButton(Context ctx, String label) {
        android.widget.Button b = new android.widget.Button(ctx);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.parseColor("#CFE2FF"));
        b.setBackground(ripple(rounded(ctx, Color.parseColor("#1B2A47"), 12), CYAN));
        b.setAllCaps(false);
        return b;
    }

    public static TextView chip(Context ctx, String label, int bg, int fg) {
        TextView t = text(ctx, label, 12, fg, true);
        t.setBackground(rounded(ctx, bg, 50));
        int ph = dp(ctx, 11);
        int pv = dp(ctx, 6);
        t.setPadding(ph, pv, ph, pv);
        return t;
    }

    public static LinearLayout.LayoutParams matchWrap(Context ctx, int topMarginDp,
                                                      int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                heightDp > 0 ? dp(ctx, heightDp) : ViewGroup.LayoutParams.WRAP_CONTENT);
        if (topMarginDp > 0) lp.topMargin = dp(ctx, topMarginDp);
        return lp;
    }

    public static TextView sectionTitle(Context ctx, String s) {
        TextView t = text(ctx, s.toUpperCase(), 12.5f, CYAN, true);
        t.setLetterSpacing(0.12f);
        return t;
    }
}
