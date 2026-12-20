package com.asser.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Non-root background RAM killer showing live Free/Total MB, stock TV launcher detector,
 * optional root freeze helper (su -c pm disable), and ADB Wi-Fi command builder.
 */
public final class BackgroundBlockerAndCleaner {
    public static final class CleanResult {
        public final int killedCount;
        public final int freeBeforeMb;
        public final int freeAfterMb;
        public final int totalMb;

        public CleanResult(int killedCount, int freeBeforeMb, int freeAfterMb, int totalMb) {
            this.killedCount = killedCount;
            this.freeBeforeMb = freeBeforeMb;
            this.freeAfterMb = freeAfterMb;
            this.totalMb = totalMb;
        }
    }

    private BackgroundBlockerAndCleaner() {
    }

    public static int getFreeRamMb(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return 0;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return (int) (mi.availMem / (1024L * 1024L));
        } catch (Throwable t) {
            return 0;
        }
    }

    public static int getTotalRamMb(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return 0;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return (int) (mi.totalMem / (1024L * 1024L));
        } catch (Throwable t) {
            return 468;
        }
    }

    public static List<String> detectStockLaunchersAndBloat(Context ctx) {
        Set<String> pkgs = new LinkedHashSet<String>();
        String self = ctx.getPackageName();
        PackageManager pm = ctx.getPackageManager();
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> homes = pm.queryIntentActivities(home, 0);
            if (homes != null) {
                for (int i = 0; i < homes.size(); i++) {
                    String p = homes.get(i).activityInfo.packageName;
                    if (p != null && !p.equals(self)) pkgs.add(p);
                }
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("RAM", "Home query failed: " + t.getMessage());
        }
        try {
            List<android.content.pm.ApplicationInfo> installed = pm.getInstalledApplications(0);
            for (int i = 0; i < installed.size(); i++) {
                String p = installed.get(i).packageName;
                if (p == null || p.equals(self)) continue;
                String low = p.toLowerCase();
                if (low.startsWith("com.cvte.")
                        || low.startsWith("com.mstar.")
                        || low.startsWith("com.android.launcher")
                        || low.contains("tvlauncher")) {
                    pkgs.add(p);
                }
            }
        } catch (Throwable ignored) {}
        return new ArrayList<String>(pkgs);
    }

    public static CleanResult cleanNow(Context ctx) {
        long start = System.currentTimeMillis();
        int before = getFreeRamMb(ctx);
        int total = getTotalRamMb(ctx);
        int killed = 0;
        String self = ctx.getPackageName();
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                List<String> targets = detectStockLaunchersAndBloat(ctx);
                for (int i = 0; i < targets.size(); i++) {
                    try { am.killBackgroundProcesses(targets.get(i)); killed++; } catch (Throwable ignored) {}
                }
                List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
                if (procs != null) {
                    for (int i = 0; i < procs.size(); i++) {
                        String[] list = procs.get(i).pkgList;
                        if (list == null) continue;
                        for (int j = 0; j < list.length; j++) {
                            String p = list[j];
                            if (p != null && !p.equals(self)
                                    && !p.equals("android")
                                    && !p.equals("com.android.systemui")) {
                                try { am.killBackgroundProcesses(p); killed++; } catch (Throwable ignored) {}
                            }
                        }
                    }
                }
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "RAM clean failed: " + t.getMessage());
        }
        System.gc();
        int after = getFreeRamMb(ctx);
        DiagnosticLogger.log("RAM", "Cleaned " + killed + " targets: "
                + before + "MB -> " + after + "MB / " + total + "MB");
        DiagnosticLogger.logSlowOp("RAM", "cleanNow", start);
        return new CleanResult(killed, before, after, total);
    }

    public static boolean isRootAvailable() {
        String[] paths = new String[]{"/system/xbin/su", "/system/bin/su", "/sbin/su", "/su/bin/su"};
        for (int i = 0; i < paths.length; i++) {
            if (new File(paths[i]).exists()) return true;
        }
        return false;
    }

    public static String freezeWithRoot(String pkg) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "pm disable " + pkg});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) out.append(line).append(' ');
            br.close();
            int code = p.waitFor();
            String res = "exit=" + code + " " + out.toString().trim();
            DiagnosticLogger.log("FREEZE", "Root disable " + pkg + " -> " + res);
            return res;
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Root disable failed: " + t.getMessage());
            return "error: " + t.getMessage();
        }
    }

    public static String buildAdbFreezeCommand(String tvIp, String pkg) {
        String ip = (tvIp == null || tvIp.length() == 0) ? "<TV_IP>" : tvIp;
        return "adb connect " + ip + ":5555 && adb shell pm disable-user --user 0 " + pkg;
    }
}
