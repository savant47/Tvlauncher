package com.asser.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import java.util.List;

/**
 * One-tap Source / Stock TV launcher resolver for CVTE_MSD338, MStar, and Android TV boards.
 * Launches the detected stock CVTE TV/Home package directly so the user can switch HDMI/AV
 * in one tap without pressing Home repeatedly.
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

    public static String findStockHomeOrTvPackage(Context ctx) {
        String self = ctx.getPackageName();
        PackageManager pm = ctx.getPackageManager();
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = pm.queryIntentActivities(home, 0);
            if (homes != null) {
                for (int i = 0; i < homes.size(); i++) {
                    String p = homes.get(i).activityInfo.packageName;
                    if (p != null && !p.equals(self) && !"android".equals(p)) {
                        return p;
                    }
                }
            }
        } catch (Throwable ignored) {}
        try {
            List<android.content.pm.ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (int i = 0; i < apps.size(); i++) {
                String p = apps.get(i).packageName;
                if (p == null || p.equals(self)) continue;
                String low = p.toLowerCase();
                if (low.startsWith("com.cvte.tv") || low.startsWith("com.mstar.tv")) {
                    if (pm.getLaunchIntentForPackage(p) != null) return p;
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static boolean openInputs(final Context ctx, final I18n i18n) {
        DiagnosticLogger.log("SOURCE", "Attempting one-tap Source/Stock TV launch...");
        PackageManager pm = ctx.getPackageManager();

        for (int i = 0; i < CANDIDATE_ACTIONS.length; i++) {
            try {
                Intent it = new Intent(CANDIDATE_ACTIONS[i]);
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (it.resolveActivity(pm) != null) {
                    ctx.startActivity(it);
                    DiagnosticLogger.log("SOURCE", "Opened action: " + CANDIDATE_ACTIONS[i]);
                    return true;
                }
            } catch (Throwable t) {
                DiagnosticLogger.log("SOURCE", "Action failed: " + t.getMessage());
            }
        }

        for (int i = 0; i < CANDIDATE_COMPONENTS.length; i++) {
            try {
                Intent it = new Intent();
                it.setComponent(new ComponentName(CANDIDATE_COMPONENTS[i][0], CANDIDATE_COMPONENTS[i][1]));
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (it.resolveActivity(pm) != null) {
                    ctx.startActivity(it);
                    DiagnosticLogger.log("SOURCE", "Opened component: " + CANDIDATE_COMPONENTS[i][0]);
                    return true;
                }
            } catch (Throwable t) {
                DiagnosticLogger.log("SOURCE", "Component failed: " + t.getMessage());
            }
        }

        // One-tap fallback: directly open the detected stock CVTE/MStar TV or Home package
        String stockPkg = findStockHomeOrTvPackage(ctx);
        if (stockPkg.length() > 0) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(stockPkg);
                if (launch == null) {
                    launch = new Intent(Intent.ACTION_MAIN);
                    launch.addCategory(Intent.CATEGORY_HOME);
                    launch.setPackage(stockPkg);
                }
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(launch);
                DiagnosticLogger.log("SOURCE", "Launched stock TV/Home package: " + stockPkg);
                return true;
            } catch (Throwable t) {
                DiagnosticLogger.log("SOURCE", "Stock package launch failed: " + t.getMessage());
            }
        }

        showFallbackDialog(ctx, i18n);
        return false;
    }

    private static void showFallbackDialog(final Context ctx, final I18n i18n) {
        final String hint = i18n.isArabic()
                ? "اضغط زر SOURCE على ريموت التلفاز لاختيار ATV / AV / HDMI"
                : "Press SOURCE on your TV remote for ATV / AV / HDMI";

        if (!(ctx instanceof Activity) || ((Activity) ctx).isFinishing()) {
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    try {
                        Toast.makeText(ctx.getApplicationContext(), hint, Toast.LENGTH_LONG).show();
                    } catch (Throwable ignored) {}
                }
            });
            try {
                Intent s = new Intent(Settings.ACTION_SETTINGS);
                s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(s);
            } catch (Throwable t) {
                DiagnosticLogger.log("ERROR", "Service settings fallback failed: " + t.getMessage());
            }
            return;
        }

        String title = i18n.isArabic() ? "مداخل التلفاز (Source)" : "TV Inputs (Source)";
        String[] options = i18n.isArabic()
                ? new String[]{
                    "استخدم زر SOURCE الفعلي في ريموت JAC (موصى به)",
                    "فتح إعدادات التلفاز / النظام",
                    "فتح إعدادات الشاشة (Display)"
                }
                : new String[]{
                    "Use physical SOURCE button on JAC remote",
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
                            } else if (which == 2) {
                                Intent d = new Intent(Settings.ACTION_DISPLAY_SETTINGS);
                                d.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                ctx.startActivity(d);
                            } else {
                                Toast.makeText(ctx, hint, Toast.LENGTH_LONG).show();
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
