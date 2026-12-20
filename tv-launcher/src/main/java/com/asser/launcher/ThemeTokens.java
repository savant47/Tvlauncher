package com.asser.launcher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * Centralized tvOS-inspired Dark & Light color tokens and zero-reflow drawable factories.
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
            bgScreen = Color.parseColor("#0A0E17");
            bgTopBar = Color.parseColor("#D9121826");
            bgDock = Color.parseColor("#CC151D2E");
            bgPanel = Color.parseColor("#F0101624");
            bgCard = Color.parseColor("#CC1A2233");
            bgCardFocused = Color.parseColor("#24314A");
            strokeSubtle = Color.parseColor("#2EFFFFFF");
            strokeFocus = Color.parseColor("#FFFFFFFF");
            textPrimary = Color.parseColor("#F8FAFC");
            textSecondary = Color.parseColor("#94A3B8");
            accentBlue = Color.parseColor("#3B82F6");
            statusGreen = Color.parseColor("#22C55E");
            statusAmber = Color.parseColor("#F59E0B");
            statusRed = Color.parseColor("#EF4444");
            clockPillBg = Color.parseColor("#C80B101C");
        } else {
            bgScreen = Color.parseColor("#E8EEF5");
            bgTopBar = Color.parseColor("#E6FFFFFF");
            bgDock = Color.parseColor("#D9F4F7FB");
            bgPanel = Color.parseColor("#F5FFFFFF");
            bgCard = Color.parseColor("#FFFFFFFF");
            bgCardFocused = Color.parseColor("#DCEAFE");
            strokeSubtle = Color.parseColor("#260F172A");
            strokeFocus = Color.parseColor("#2563EB");
            textPrimary = Color.parseColor("#0F172A");
            textSecondary = Color.parseColor("#475569");
            accentBlue = Color.parseColor("#2563EB");
            statusGreen = Color.parseColor("#16A34A");
            statusAmber = Color.parseColor("#D97706");
            statusRed = Color.parseColor("#DC2626");
            clockPillBg = Color.parseColor("#CC0F172A");
        }
    }

    public static ThemeTokens of(boolean dark) {
        return new ThemeTokens(dark);
    }

    public static int dp(Context ctx, float dpValue) {
        float density = ctx.getResources().getDisplayMetrics().density;
        return Math.round(dpValue * density);
    }

    /** Rounded surface drawable with fixed stroke width (prevents layout reflow on focus). */
    public GradientDrawable roundedRect(int fill, int stroke, int radiusPx, int strokeWidthPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(radiusPx);
        gd.setStroke(strokeWidthPx, stroke);
        return gd;
    }

    /** Zero-reflow StateListDrawable swapping stroke/fill cleanly on D-pad focus. */
    public StateListDrawable focusableCard(Context ctx, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int sw = Math.max(2, dp(ctx, 2));
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = roundedRect(bgCardFocused, strokeFocus, r, sw);
        GradientDrawable pressed = roundedRect(accentBlue, strokeFocus, r, sw);
        GradientDrawable normal = roundedRect(bgCard, strokeSubtle, r, sw);
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_selected}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public StateListDrawable focusablePill(Context ctx) {
        int r = dp(ctx, 20);
        int sw = Math.max(2, dp(ctx, 2));
        StateListDrawable sld = new StateListDrawable();
        GradientDrawable focused = roundedRect(accentBlue, strokeFocus, r, sw);
        GradientDrawable normal = roundedRect(bgCard, strokeSubtle, r, sw);
        sld.addState(new int[]{android.R.attr.state_pressed}, focused);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_selected}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }
}
