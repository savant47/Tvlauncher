package com.asser.launcher;

import android.app.AppOpsManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Permanent ultra-light (< 2MB RAM) top-right clock pill showing:
 *   Time (hh:mm 12h/24h) + Arabic Day Name + Date (yyyy/MM/dd)
 * Uses overlay cascade (TYPE_SYSTEM_ALERT=2003 -> TYPE_PHONE=2002 -> TYPE_SYSTEM_OVERLAY=2006)
 * and supports installer-safe auto-pause so KitKat PackageInstaller is never blocked.
 */
public final class FloatingClockService extends Service {
    public static final String ACTION_PAUSE_OVERLAY = "com.asser.launcher.CLOCK_PAUSE";
    public static final String ACTION_RESUME_OVERLAY = "com.asser.launcher.CLOCK_RESUME";

    private static final String[] ARABIC_DAYS = new String[]{
            "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    private static volatile boolean running = false;
    private static volatile boolean pausedForInstaller = false;
    private static volatile String lastError = "";
    private static volatile int activeType = 0;

    private WindowManager wm;
    private LinearLayout pillContainer;
    private TextView timeView;
    private TextView dateView;
    private BroadcastReceiver tickReceiver;
    private LauncherPrefs prefs;

    public static boolean isRunning() { return running && !pausedForInstaller; }
    public static String getLastError() { return lastError; }
    public static int getActiveType() { return activeType; }

    public static void pauseForInstaller(Context ctx) {
        if (!running) return;
        pausedForInstaller = true;
        Intent it = new Intent(ctx, FloatingClockService.class);
        it.setAction(ACTION_PAUSE_OVERLAY);
        try { ctx.startService(it); } catch (Throwable ignored) {}
        DiagnosticLogger.log("CLOCK", "Auto-paused overlay for PackageInstaller safety");
    }

    public static void resumeAfterInstaller(Context ctx) {
        if (!pausedForInstaller) return;
        pausedForInstaller = false;
        LauncherPrefs lp = new LauncherPrefs(ctx);
        if (!lp.isClockEnabled()) return;
        Intent it = new Intent(ctx, FloatingClockService.class);
        it.setAction(ACTION_RESUME_OVERLAY);
        try { ctx.startService(it); } catch (Throwable ignored) {}
        DiagnosticLogger.log("CLOCK", "Restored overlay after PackageInstaller");
    }

    public static boolean canDrawOverlay(Context ctx) {
        if (Build.VERSION.SDK_INT >= 23) return Settings.canDrawOverlays(ctx);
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
        String action = intent == null ? null : intent.getAction();
        if (ACTION_PAUSE_OVERLAY.equals(action)) {
            if (pillContainer != null) pillContainer.setVisibility(View.GONE);
            return START_STICKY;
        }
        if (ACTION_RESUME_OVERLAY.equals(action)) {
            pausedForInstaller = false;
            if (pillContainer != null) pillContainer.setVisibility(View.VISIBLE);
            else attachOverlay();
            updateClockText();
            return START_STICKY;
        }
        // Re-attach cleanly when layer or format changes
        if (pillContainer != null) {
            removeOverlay();
        }
        attachOverlay();
        return START_STICKY;
    }

    private int[] buildTypeCascade() {
        if (Build.VERSION.SDK_INT >= 26) {
            return new int[]{WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY};
        }
        int preferred = prefs != null ? prefs.getClockOverlayLayer() : 0;
        if (preferred == 1) {
            return new int[]{WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                    WindowManager.LayoutParams.TYPE_SYSTEM_ALERT};
        }
        if (preferred == 2) {
            return new int[]{WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                    WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                    WindowManager.LayoutParams.TYPE_PHONE};
        }
        return new int[]{WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY};
    }

    private void attachOverlay() {
        if (wm == null) {
            lastError = "WindowManager null";
            DiagnosticLogger.log("ERROR", "FloatingClock: WindowManager null");
            return;
        }
        boolean allowed = canDrawOverlay(this);
        DiagnosticLogger.log("CLOCK", "Overlay check allowed=" + allowed + " sdk=" + Build.VERSION.SDK_INT);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int ph = ThemeTokens.dp(this, 12);
        int pv = ThemeTokens.dp(this, 5);
        box.setPadding(ph, pv, ph, pv);

        GradientDrawable pill = ThemeTokens.of(true).roundedRect(
                Color.parseColor("#CC0B101B"),
                Color.parseColor("#44FFFFFF"),
                ThemeTokens.dp(this, 14),
                Math.max(1, ThemeTokens.dp(this, 1)));
        box.setBackground(pill);

        timeView = new TextView(this);
        timeView.setTextColor(Color.WHITE);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        timeView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        timeView.setSingleLine(true);
        box.addView(timeView);

        dateView = new TextView(this);
        dateView.setTextColor(Color.parseColor("#CBD5E1"));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        dateView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        dateView.setSingleLine(true);
        box.addView(dateView);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

        int[] types = buildTypeCascade();
        String lastErr = "";
        for (int i = 0; i < types.length; i++) {
            int type = types[i];
            try {
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        type, flags, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.RIGHT;
                lp.x = ThemeTokens.dp(this, 24);
                lp.y = ThemeTokens.dp(this, 20);
                wm.addView(box, lp);
                pillContainer = box;
                activeType = type;
                running = true;
                lastError = "";
                if (pausedForInstaller) box.setVisibility(View.GONE);
                updateClockText();
                DiagnosticLogger.log("CLOCK", "WindowManager.addView SUCCESS (type=" + type + ")");
                return;
            } catch (Throwable t) {
                lastErr = "type=" + type + " " + t.getClass().getSimpleName() + ": " + t.getMessage();
                DiagnosticLogger.log("CLOCK", "addView attempt failed: " + lastErr);
            }
        }
        running = false;
        lastError = lastErr;
        DiagnosticLogger.log("ERROR", "FloatingClock all overlay types failed: " + lastErr);
    }

    private void removeOverlay() {
        if (wm != null && pillContainer != null) {
            try { wm.removeView(pillContainer); } catch (Throwable ignored) {}
            pillContainer = null;
        }
    }

    private void registerTick() {
        tickReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) { updateClockText(); }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        try { registerReceiver(tickReceiver, filter); }
        catch (Throwable t) { DiagnosticLogger.log("CLOCK", "Tick register failed: " + t.getMessage()); }
    }

    private void updateClockText() {
        if (timeView == null || dateView == null) return;
        Date now = new Date();
        String pattern = (prefs != null && prefs.isClock24h()) ? "HH:mm" : "hh:mm a";
        try {
            timeView.setText(new SimpleDateFormat(pattern, Locale.US).format(now));
            Calendar cal = Calendar.getInstance();
            cal.setTime(now);
            int dow = cal.get(Calendar.DAY_OF_WEEK);
            String dayAr = (dow >= 1 && dow <= 7) ? ARABIC_DAYS[dow - 1] : "";
            String dateStr = new SimpleDateFormat("yyyy/MM/dd", Locale.US).format(now);
            dateView.setText(dayAr + " " + dateStr);
        } catch (Throwable t) {
            timeView.setText("--:--");
            dateView.setText("");
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        pausedForInstaller = false;
        if (tickReceiver != null) {
            try { unregisterReceiver(tickReceiver); } catch (Throwable ignored) {}
            tickReceiver = null;
        }
        removeOverlay();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
