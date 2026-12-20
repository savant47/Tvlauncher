package com.asser.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Slide-over frosted-glass Control Center with HDMI/AV Stock TV shortcut, RAM Booster,
 * Sleep / Sleep Timer, Clock Layer switcher, Language/Theme toggles, Pairing, Accessibility,
 * App Manager / Stock Freeze, Updater, and Diagnostics.
 */
public final class ControlCenterOverlay {
    public interface Actions {
        void onDismiss();
        void onOpenInputs();
        void onCleanRam();
        void onToggleClock();
        void onToggleClockFormat();
        void onCycleClockLayer();
        void onSleepNow();
        void onSleepTimer();
        void onOpenOverlaySettings();
        void onToggleLanguage();
        void onToggleTheme();
        void onOpenPairing();
        void onOpenAccessibility();
        void onOpenStore();
        void onCheckUpdates();
        void onOpenFreezeManager();
        void onOpenDiagnostics();
        void onRestoreHidden();
    }

    private ControlCenterOverlay() {
    }

    public static FrameLayout build(
            Context ctx, LauncherPrefs prefs, ThemeTokens theme, I18n i18n,
            int freeRamMb, int totalRamMb, String ip, final Actions actions) {
        FrameLayout scrim = new FrameLayout(ctx);
        scrim.setBackgroundColor(0x99000000);
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onDismiss(); }
        });

        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = ThemeTokens.dp(ctx, 18);
        panel.setPadding(pad, pad, pad, pad);
        panel.setBackground(theme.roundedRect(
                theme.bgPanel, theme.strokeSubtle,
                ThemeTokens.dp(ctx, 20), Math.max(1, ThemeTokens.dp(ctx, 1))));
        panel.setClickable(true);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        String pat = prefs.isClock24h() ? "HH:mm" : "hh:mm a";
        TextView bigClock = new TextView(ctx);
        bigClock.setText(new SimpleDateFormat(pat, Locale.US).format(new Date()));
        bigClock.setTextColor(theme.textPrimary);
        bigClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        bigClock.setTypeface(Typeface.create("sans-serif-light", Typeface.BOLD));
        header.addView(bigClock, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(makeTile(ctx, theme, i18n.close(), false, new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onDismiss(); }
        }));
        panel.addView(header);

        TextView sub = new TextView(ctx);
        String emailLabel = prefs.getPairingEmail().length() == 0
                ? (i18n.isArabic() ? "غير مضبوط" : "Not set") : prefs.getPairingEmail();
        sub.setText("RAM: " + freeRamMb + " / " + totalRamMb + " MB  •  "
                + (ip.length() == 0 ? i18n.noIp() : ip + ":" + LanReceiverService.HTTP_PORT)
                + "\n" + (i18n.isArabic() ? "بريد الربط: " : "Pairing: ") + emailLabel);
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = ThemeTokens.dp(ctx, 4);
        subLp.bottomMargin = ThemeTokens.dp(ctx, 10);
        panel.addView(sub, subLp);

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        addFullTile(ctx, body, theme, i18n.inputs(), true,
                new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenInputs(); } });

        addRow(ctx, body,
                makeTile(ctx, theme, i18n.cleanRam(), true,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onCleanRam(); } }),
                makeTile(ctx, theme, i18n.sleepNow(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onSleepNow(); } }));

        addRow(ctx, body,
                makeTile(ctx, theme, prefs.isClockEnabled() ? i18n.clockOn() : i18n.clockOff(), prefs.isClockEnabled(),
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onToggleClock(); } }),
                makeTile(ctx, theme, i18n.clockFormat24() + (prefs.isClock24h() ? " ✓" : ""), prefs.isClock24h(),
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onToggleClockFormat(); } }));

        addRow(ctx, body,
                makeTile(ctx, theme, i18n.clockLayer(prefs.getClockOverlayLayer()), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onCycleClockLayer(); } }),
                makeTile(ctx, theme, i18n.sleepTimer(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onSleepTimer(); } }));

        addRow(ctx, body,
                makeTile(ctx, theme, i18n.langToggle(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onToggleLanguage(); } }),
                makeTile(ctx, theme, i18n.themeToggle(theme.dark), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onToggleTheme(); } }));

        addRow(ctx, body,
                makeTile(ctx, theme, i18n.appStore(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenStore(); } }),
                makeTile(ctx, theme, i18n.checkUpdates(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onCheckUpdates(); } }));

        addFullTile(ctx, body, theme, i18n.pairingInfo(), prefs.getPairingEmail().length() > 0,
                new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenPairing(); } });
        addFullTile(ctx, body, theme,
                i18n.accessibilityStatus(RemoteAccessibilityService.isConnected()),
                RemoteAccessibilityService.isConnected(),
                new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenAccessibility(); } });
        if (!FloatingClockService.canDrawOverlay(ctx) || FloatingClockService.getLastError().length() > 0) {
            addFullTile(ctx, body, theme, i18n.overlayPermission() + " !", false,
                    new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenOverlaySettings(); } });
        }
        addFullTile(ctx, body, theme, i18n.freezeStock(), false,
                new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenFreezeManager(); } });
        addRow(ctx, body,
                makeTile(ctx, theme, i18n.showHidden(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onRestoreHidden(); } }),
                makeTile(ctx, theme, i18n.diagnostics(), false,
                        new View.OnClickListener() { @Override public void onClick(View v) { actions.onOpenDiagnostics(); } }));

        scroll.addView(body);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ThemeTokens.dp(ctx, 430), ViewGroup.LayoutParams.MATCH_PARENT,
                i18n.isArabic() ? Gravity.LEFT : Gravity.RIGHT);
        int m = ThemeTokens.dp(ctx, 18);
        plp.setMargins(m, m, m, m);
        scrim.addView(panel, plp);
        return scrim;
    }

    private static void addRow(Context ctx, LinearLayout parent, View left, View right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int gap = ThemeTokens.dp(ctx, 8);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = gap / 2;
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.leftMargin = gap / 2;
        row.addView(left, lp1);
        row.addView(right, lp2);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = ThemeTokens.dp(ctx, 7);
        parent.addView(row, rlp);
    }

    private static void addFullTile(Context ctx, LinearLayout parent, ThemeTokens theme,
                                    String text, boolean active, View.OnClickListener l) {
        TextView t = makeTile(ctx, theme, text, active, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ThemeTokens.dp(ctx, 7);
        parent.addView(t, lp);
    }

    private static TextView makeTile(Context ctx, ThemeTokens theme, String text,
                                     boolean active, View.OnClickListener l) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(active ? theme.textPrimary : theme.textSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setGravity(Gravity.CENTER);
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        int ph = ThemeTokens.dp(ctx, 10);
        int pv = ThemeTokens.dp(ctx, 11);
        tv.setPadding(ph, pv, ph, pv);
        tv.setBackground(theme.focusableCard(ctx, 12));
        tv.setOnClickListener(l);
        return tv;
    }
}
