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
 * Lightweight tvOS-inspired slide-over Control Center panel containing Inputs,
 * Clock toggle & overlay status, RAM Cleaner, Language/Theme toggles, Pairing status,
 * Accessibility status, App Store/Updater, Stock Launcher Freeze, and Diagnostics.
 */
public final class ControlCenterOverlay {
    public interface Actions {
        void onDismiss();
        void onOpenInputs();
        void onCleanRam();
        void onToggleClock();
        void onToggleClockFormat();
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
            Context ctx,
            LauncherPrefs prefs,
            ThemeTokens theme,
            I18n i18n,
            int freeRamMb,
            String ip,
            final Actions actions) {
        FrameLayout scrim = new FrameLayout(ctx);
        scrim.setBackgroundColor(0x99000000);
        scrim.setClickable(true);
        scrim.setFocusable(false);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                actions.onDismiss();
            }
        });

        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = ThemeTokens.dp(ctx, 20);
        panel.setPadding(pad, pad, pad, pad);
        panel.setBackground(theme.roundedRect(
                theme.bgPanel, theme.strokeSubtle,
                ThemeTokens.dp(ctx, 22), Math.max(2, ThemeTokens.dp(ctx, 1))));
        panel.setClickable(true);

        // Header: Big tvOS Clock + Close
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        String pat = prefs.isClock24h() ? "HH:mm" : "hh:mm a";
        TextView bigClock = new TextView(ctx);
        bigClock.setText(new SimpleDateFormat(pat, Locale.US).format(new Date()));
        bigClock.setTextColor(theme.textPrimary);
        bigClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        bigClock.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams clkLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(bigClock, clkLp);

        TextView closeBtn = makeTile(ctx, theme, i18n.close(), false, new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onDismiss(); }
        });
        header.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(header);

        // Subtitle status
        TextView sub = new TextView(ctx);
        String emailLabel = prefs.getPairingEmail().length() == 0
                ? (i18n.isArabic() ? "غير مضبوط" : "Not set")
                : prefs.getPairingEmail();
        sub.setText(i18n.ramLabel(freeRamMb) + "  •  "
                + (ip.length() == 0 ? i18n.noIp() : ip + ":" + LanReceiverService.HTTP_PORT)
                + "\n" + (i18n.isArabic() ? "بريد الربط: " : "Pairing: ") + emailLabel);
        sub.setTextColor(theme.textSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = ThemeTokens.dp(ctx, 6);
        subLp.bottomMargin = ThemeTokens.dp(ctx, 14);
        panel.addView(sub, subLp);

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        // Row 1: Inputs & RAM
        addRow(ctx, body,
                makeTile(ctx, theme, i18n.inputs() + " (HDMI/AV)", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onOpenInputs(); }
                }),
                makeTile(ctx, theme, i18n.cleanRam(), true, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onCleanRam(); }
                }));

        // Row 2: Clock toggle & 24h format
        boolean clockOn = prefs.isClockEnabled();
        addRow(ctx, body,
                makeTile(ctx, theme, clockOn ? i18n.clockOn() : i18n.clockOff(), clockOn,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) { actions.onToggleClock(); }
                        }),
                makeTile(ctx, theme, i18n.clockFormat24() + (prefs.isClock24h() ? " ✓" : ""),
                        prefs.isClock24h(), new View.OnClickListener() {
                            @Override public void onClick(View v) { actions.onToggleClockFormat(); }
                        }));

        // Row 3: Language & Theme
        addRow(ctx, body,
                makeTile(ctx, theme, i18n.langToggle(), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onToggleLanguage(); }
                }),
                makeTile(ctx, theme, i18n.themeToggle(theme.dark), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onToggleTheme(); }
                }));

        // Row 4: Store & Updater
        addRow(ctx, body,
                makeTile(ctx, theme, i18n.appStore(), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onOpenStore(); }
                }),
                makeTile(ctx, theme, i18n.checkUpdates(), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onCheckUpdates(); }
                }));

        // Full width system tiles
        addFullTile(ctx, body, theme, i18n.pairingInfo(), prefs.getPairingEmail().length() > 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onOpenPairing(); }
                });
        addFullTile(ctx, body, theme,
                i18n.accessibilityStatus(RemoteAccessibilityService.isConnected()),
                RemoteAccessibilityService.isConnected(),
                new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onOpenAccessibility(); }
                });
        if (!FloatingClockService.canDrawOverlay(ctx) || FloatingClockService.getLastError().length() > 0) {
            addFullTile(ctx, body, theme,
                    i18n.overlayPermission() + " !",
                    false,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { actions.onOpenOverlaySettings(); }
                    });
        }
        addFullTile(ctx, body, theme, i18n.freezeStock(), false, new View.OnClickListener() {
            @Override public void onClick(View v) { actions.onOpenFreezeManager(); }
        });
        addRow(ctx, body,
                makeTile(ctx, theme, i18n.showHidden(), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onRestoreHidden(); }
                }),
                makeTile(ctx, theme, i18n.diagnostics(), false, new View.OnClickListener() {
                    @Override public void onClick(View v) { actions.onOpenDiagnostics(); }
                }));

        scroll.addView(body);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ThemeTokens.dp(ctx, 410),
                ViewGroup.LayoutParams.MATCH_PARENT,
                i18n.isArabic() ? Gravity.LEFT : Gravity.RIGHT);
        int m = ThemeTokens.dp(ctx, 20);
        plp.setMargins(m, m, m, m);
        scrim.addView(panel, plp);
        return scrim;
    }

    private static void addRow(Context ctx, LinearLayout parent, View left, View right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int gap = ThemeTokens.dp(ctx, 8);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = gap / 2;
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.leftMargin = gap / 2;
        row.addView(left, lp1);
        row.addView(right, lp2);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = ThemeTokens.dp(ctx, 8);
        parent.addView(row, rlp);
    }

    private static void addFullTile(
            Context ctx, LinearLayout parent, ThemeTokens theme,
            String text, boolean active, View.OnClickListener l) {
        TextView t = makeTile(ctx, theme, text, active, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = ThemeTokens.dp(ctx, 8);
        parent.addView(t, lp);
    }

    private static TextView makeTile(
            Context ctx, ThemeTokens theme, String text, boolean active, View.OnClickListener l) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(active ? theme.textPrimary : theme.textSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setGravity(Gravity.CENTER);
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        int ph = ThemeTokens.dp(ctx, 12);
        int pv = ThemeTokens.dp(ctx, 12);
        tv.setPadding(ph, pv, ph, pv);
        tv.setBackground(theme.focusableCard(ctx, 12));
        tv.setOnClickListener(l);
        return tv;
    }
}
