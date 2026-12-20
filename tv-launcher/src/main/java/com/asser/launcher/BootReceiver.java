package com.asser.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Starts FloatingClockService, LanReceiverService, and safe initial RAM cleanup on boot.
 */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, Intent intent) {
        DiagnosticLogger.log("BOOT", "Boot completed — starting AsserLauncher services");
        LauncherPrefs prefs = new LauncherPrefs(context);
        try {
            if (prefs.isClockEnabled()) {
                context.startService(new Intent(context, FloatingClockService.class));
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Boot clock start failed: " + t.getMessage());
        }
        try {
            if (prefs.isLanEnabled()) {
                context.startService(new Intent(context, LanReceiverService.class));
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Boot LAN start failed: " + t.getMessage());
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                BackgroundBlockerAndCleaner.cleanNow(context.getApplicationContext());
            }
        }).start();
    }
}
