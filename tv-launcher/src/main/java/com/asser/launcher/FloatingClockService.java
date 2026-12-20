package com.asser.launcher;

import android.app.AppOpsManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Permanent ultra-light (< 2MB RAM) top-right floating clock pinned over all apps.
 * Explicitly logs AppOps/canDrawOverlays and WindowManager.addView outcome for KitKat CVTE_MSD338.
 */
public final class FloatingClockService extends Service {
    private static volatile boolean running = false;
    private static volatile String lastError = "";

    private WindowManager wm;
    private TextView clockView;
    private BroadcastReceiver tickReceiver;
    private LauncherPrefs prefs;

    public static boolean isRunning() {
        return running;
    }

    public static String getLastError() {
        return lastError;
    }

    public static boolean canDrawOverlay(Context ctx) {
        if (Build.VERSION.SDK_INT >= 23) {
            return Settings.canDrawOverlays(ctx);
        }
        // Check KitKat (API 19-22) AppOpsManager OP_SYSTEM_ALERT_WINDOW (code 24)
        if (Build.VERSION.SDK_INT >= 19) {
            try {
                AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
                Method m = AppOpsManager.class.getMethod("checkOpNoThrow", int.class, int.class, String.class);
                Object result = m.invoke(ops, 24, Binder.getCallingUid(), ctx.getPackageName());
                if (result instanceof Integer) {
                    int mode = (Integer) result;
                    return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT;
                }
            } catch (Throwable t) {
                DiagnosticLogger.log("CLOCK", "AppOps check unavailable: " + t.getMessage());
            }
        }
        return true;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new LauncherPrefs(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        attachOverlay();
        registerTick();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (clockView == null) {
            attachOverlay();
        } else {
            updateClockText();
        }
        return START_STICKY;
    }

    private void attachOverlay() {
        if (wm == null) {
            lastError = "WindowManager null";
            DiagnosticLogger.log("ERROR", "FloatingClock: WindowManager null");
            return;
        }
        boolean allowed = canDrawOverlay(this);
        DiagnosticLogger.log("CLOCK", "Overlay check allowed=" + allowed + " sdk=" + Build.VERSION.SDK_INT);

        try {
            ThemeTokens theme = ThemeTokens.of(true);
            TextView tv = new TextView(this);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            tv.setSingleLine(true);
            int pxH = ThemeTokens.dp(this, 12);
            int pxV = ThemeTokens.dp(this, 6);
            tv.setPadding(pxH, pxV, pxH, pxV);

            GradientDrawable pill = theme.roundedRect(
                    Color.parseColor("#D80A0E17"),
                    Color.parseColor("#55FFFFFF"),
                    ThemeTokens.dp(this, 18),
                    Math.max(1, ThemeTokens.dp(this, 1)));
            tv.setBackground(pill);

            int type = (Build.VERSION.SDK_INT >= 26)
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY;

            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    flags,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.RIGHT;
            lp.x = ThemeTokens.dp(this, 24);
            lp.y = ThemeTokens.dp(this, 16);

            wm.addView(tv, lp);
            clockView = tv;
            running = true;
            lastError = "";
            updateClockText();
            DiagnosticLogger.log("CLOCK", "WindowManager.addView SUCCESS (type=" + type + ")");
        } catch (Throwable t) {
            running = false;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            DiagnosticLogger.log("ERROR", "WindowManager.addView FAILED: " + lastError);
        }
    }

    private void registerTick() {
        tickReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                updateClockText();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        try {
            registerReceiver(tickReceiver, filter);
        } catch (Throwable t) {
            DiagnosticLogger.log("CLOCK", "Tick receiver register failed: " + t.getMessage());
        }
    }

    private void updateClockText() {
        if (clockView == null) return;
        String pattern = (prefs != null && prefs.isClock24h()) ? "HH:mm" : "hh:mm a";
        try {
            String txt = new SimpleDateFormat(pattern, Locale.US).format(new Date());
            clockView.setText(txt);
        } catch (Throwable t) {
            clockView.setText("--:--");
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        if (tickReceiver != null) {
            try {
                unregisterReceiver(tickReceiver);
            } catch (Throwable ignored) {
            }
            tickReceiver = null;
        }
        if (wm != null && clockView != null) {
            try {
                wm.removeView(clockView);
                DiagnosticLogger.log("CLOCK", "Overlay removed cleanly");
            } catch (Throwable ignored) {
            }
            clockView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
