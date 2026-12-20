package com.asser.launcher;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

/**
 * Resolves TV Source/Input switching on CVTE_MSD338, MStar, and Android TV boards
 * with clear diagnostic logging and graceful fallback picker (never a silent no-op).
 */
public final class SourceInputHelper {
    private static final String[][] CANDIDATE_COMPONENTS = new String[][]{
            {"com.cvte.tv.provision", "com.cvte.tv.provision.SourceActivity"},
            {"com.cvte.tv.api.impl", "com.cvte.tv.api.impl.TvSourceActivity"},
            {"com.mstar.tv.tvplayer.ui", "com.mstar.tv.tvplayer.ui.RootActivity"},
            {"com.mstar.tv.tvplayer.ui", "com.mstar.tv.tvplayer.ui.channel.SourceInfoActivity"},
            {"com.hisilicon.tvui", "com.hisilicon.tvui.play.MainActivity"},
            {"com.realtek.tv", "com.realtek.tv.TvActivity"}
    };

    private static final String[] CANDIDATE_ACTIONS = new String[]{
            "com.android.tv.action.VIEW_INPUTS",
            "com.cvte.tv.intent.action.SOURCE",
            "com.mstar.tv.intent.action.SOURCE",
            "android.intent.action.VIEW_INPUTS"
    };

    private SourceInputHelper() {
    }

    public static boolean openInputs(final Context ctx, final I18n i18n) {
        DiagnosticLogger.log("SOURCE", "Attempting TV Source/Input intents...");

        for (int i = 0; i < CANDIDATE_ACTIONS.length; i++) {
            String action = CANDIDATE_ACTIONS[i];
            try {
                Intent it = new Intent(action);
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (it.resolveActivity(ctx.getPackageManager()) != null) {
                    ctx.startActivity(it);
                    DiagnosticLogger.log("SOURCE", "Opened action: " + action);
                    return true;
                }
            } catch (Throwable t) {
                DiagnosticLogger.log("SOURCE", "Action failed " + action + ": " + t.getMessage());
            }
        }

        for (int i = 0; i < CANDIDATE_COMPONENTS.length; i++) {
            String pkg = CANDIDATE_COMPONENTS[i][0];
            String cls = CANDIDATE_COMPONENTS[i][1];
            try {
                Intent it = new Intent();
                it.setComponent(new ComponentName(pkg, cls));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (it.resolveActivity(ctx.getPackageManager()) != null) {
                    ctx.startActivity(it);
                    DiagnosticLogger.log("SOURCE", "Opened component: " + pkg + "/" + cls);
                    return true;
                }
            } catch (Throwable t) {
                DiagnosticLogger.log("SOURCE", "Component failed " + pkg + ": " + t.getMessage());
            }
        }

        // Launch stock TV launcher fallback selector if board embeds source list inside home
        DiagnosticLogger.log("SOURCE", "No direct source intent matched; showing fallback dialog");
        showFallbackDialog(ctx, i18n);
        return false;
    }

    public static void openSpecificSource(Context ctx, String sourceName, I18n i18n) {
        DiagnosticLogger.log("SOURCE", "Requested input: " + sourceName);
        if (!openInputs(ctx, i18n)) {
            String msg = i18n.isArabic()
                    ? "استخدم زر SOURCE في ريموت JAC للتبديل إلى " + sourceName
                    : "Press SOURCE on the JAC remote to switch to " + sourceName;
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
        }
    }

    private static void showFallbackDialog(final Context ctx, final I18n i18n) {
        String title = i18n.isArabic() ? "مداخل التلفاز (Source)" : "TV Inputs (Source)";
        String[] options = i18n.isArabic()
                ? new String[]{
                    "استخدم زر SOURCE الفعلي في ريموت JAC (موصى به لـ CVTE_MSD338)",
                    "فتح إعدادات التلفاز / النظام",
                    "فتح إعدادات الشاشة (Display)"
                }
                : new String[]{
                    "Use physical SOURCE button on JAC remote (recommended for CVTE_MSD338)",
                    "Open System Settings",
                    "Open Display Settings"
                };

        new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            if (which == 1) {
                                Intent s = new Intent(Settings.ACTION_SETTINGS);
                                s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                ctx.startActivity(s);
                                DiagnosticLogger.log("SOURCE", "Opened System Settings fallback");
                            } else if (which == 2) {
                                Intent d = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                                d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                ctx.startActivity(d);
                                DiagnosticLogger.log("SOURCE", "Opened Display Settings fallback");
                            } else {
                                Toast.makeText(ctx,
                                        i18n.isArabic()
                                                ? "اضغط زر SOURCE على ريموت التلفاز لاختيار ATV / AV / HDMI"
                                                : "Press SOURCE on your TV remote for ATV / AV / HDMI",
                                        Toast.LENGTH_LONG).show();
                            }
                        } catch (Throwable t) {
                            DiagnosticLogger.log("ERROR", "Settings fallback failed: " + t.getMessage());
                        }
                    }
                })
                .setNegativeButton(i18n.close(), null)
                .show();
    }
}
