package com.asser.launcher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * Centralized tvOS-inspired frosted-glass Dark & Light tokens without GPU blur overhead.
 */
public final class ThemeTokens {
    public final boolean dark;
    public final int bgScreen;
    public final int bgTopBar;
    public final int bgDock;
    public final int bgPanel;
    public final int bgCard;
    public final int bgCardFocused;
    public final int strokeSubtle;
    public final int strokeFocus;
    public final int textPrimary;
    public final int textSecondary;
    public final int accentBlue;
    public final int statusGreen;
    public final int statusAmber;
    public final int statusRed;
    public final int clockPillBg;

    private ThemeTokens(boolean dark) {
        this.dark = dark;
        if (dark) {
            bgScreen = Color.parseColor("#060A14");
            bgTopBar = Color.parseColor("#B8121A2B");
            bgDock = Color.parseColor("#B8121A2B");
            bgPanel = Color.parseColor("#E60D1422");
            bgCard = Color.parseColor("#B8121A2B");
            bgCardFocused = Color.parseColor("#E01B2942");
            strokeSubtle = Color.parseColor("#33FFFFFF");
            strokeFocus = Color.parseColor("#FF38BDF8");
            textPrimary = Color.parseColor("#F8FAFC");
            textSecondary = Color.parseColor("#94A3B8");
            accentBlue = Color.parseColor("#38BDF8");
            statusGreen = Color.parseColor("#22C55E");
            statusAmber = Color.parseColor("#F59E0B");
            statusRed = Color.parseColor("#EF4444");
            clockPillBg = Color.parseColor("#CC0B101B");
        } else {
            bgScreen = Color.parseColor("#E8EEF5");
            bgTopBar = Color.parseColor("#E0FFFFFF");
            bgDock = Color.parseColor("#D9F1F5F9");
            bgPanel = Color.parseColor("#F2FFFFFF");
            bgCard = Color.parseColor("#E6FFFFFF");
            bgCardFocused = Color.parseColor("#DBEAFE");
            strokeSubtle = Color.parseColor("#2E0F172A");
            strokeFocus = Color.parseColor("#0284C7");
            textPrimary = Color.parseColor("#0F172A");
            textSecondary = Color.parseColor("#475569");
            accentBlue = Color.parseColor("#0284C7");
            statusGreen = Color.parseColor("#16A34A");
            statusAmber = Color.parseColor("#D97706");
            statusRed = Color.parseColor("#DC2626");
            clockPillBg = Color.parseColor("#CC0B101B");
        }
    }

    public static ThemeTokens of(boolean dark) {
        return new ThemeTokens(dark);
    }

    public static int dp(Context ctx, float dpValue) {
        float density = ctx.getResources().getDisplayMetrics().density;
        return Math.round(dpValue * density);
    }

    public GradientDrawable roundedRect(int fill, int stroke, int radiusPx, int strokeWidthPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(radiusPx);
        gd.setStroke(strokeWidthPx, stroke);
        return gd;
    }

    public StateListDrawable focusableCard(Context ctx, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int sw = Math.max(2, dp(ctx, 2));
        int swSubtle = Math.max(1, dp(ctx, 1));
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = roundedRect(bgCardFocused, strokeFocus, r, sw);
        GradientDrawable pressed = roundedRect(accentBlue, strokeFocus, r, sw);
        GradientDrawable normal = roundedRect(bgCard, strokeSubtle, r, swSubtle);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_selected}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public StateListDrawable focusablePill(Context ctx) {
        int r = dp(ctx, 20);
        int sw = Math.max(2, dp(ctx, 2));
        int swSubtle = Math.max(1, dp(ctx, 1));
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = roundedRect(bgCardFocused, strokeFocus, r, sw);
        GradientDrawable pressed = roundedRect(accentBlue, strokeFocus, r, sw);
        GradientDrawable normal = roundedRect(bgCard, strokeSubtle, r, swSubtle);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_selected}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }
}
