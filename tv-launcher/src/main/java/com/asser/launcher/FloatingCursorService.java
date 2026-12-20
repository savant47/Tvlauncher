package com.asser.launcher;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * Lightweight on-screen pointer overlay controlled by Asser Remote Touch Mouse (POST /pointer).
 */
public final class FloatingCursorService extends Service {
    public static final String ACTION_MOVE = "com.asser.launcher.CURSOR_MOVE";
    public static final String ACTION_HIDE = "com.asser.launcher.CURSOR_HIDE";

    private static volatile FloatingCursorService instance;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private View cursorView;
    private WindowManager.LayoutParams lp;
    private int screenW = 1280;
    private int screenH = 720;
    private float curX = 640f;
    private float curY = 360f;
    private final Runnable autoHide = new Runnable() {
        @Override public void run() {
            if (cursorView != null) cursorView.setVisibility(View.GONE);
        }
    };

    public static void moveBy(Context ctx, float dx, float dy) {
        Intent it = new Intent(ctx, FloatingCursorService.class);
        it.setAction(ACTION_MOVE);
        it.putExtra("dx", dx);
        it.putExtra("dy", dy);
        try { ctx.startService(it); } catch (Throwable ignored) {}
    }

    public static void hide(Context ctx) {
        if (instance != null) {
            instance.mainHandler.post(instance.autoHide);
        }
    }

    public static float getX() { return instance != null ? instance.curX : 640f; }
    public static float getY() { return instance != null ? instance.curY : 360f; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm != null) {
            DisplayMetrics dm = new DisplayMetrics();
            wm.getDefaultDisplay().getMetrics(dm);
            screenW = Math.max(320, dm.widthPixels);
            screenH = Math.max(240, dm.heightPixels);
            curX = screenW / 2f;
            curY = screenH / 2f;
            attachCursor();
        }
    }

    private void attachCursor() {
        int size = ThemeTokens.dp(this, 18);
        View dot = new View(this);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor("#E638BDF8"));
        gd.setStroke(Math.max(2, ThemeTokens.dp(this, 2)), Color.WHITE);
        dot.setBackground(gd);

        int type = (Build.VERSION.SDK_INT >= 26)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY;
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

        lp = new WindowManager.LayoutParams(size, size, type, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = Math.round(curX);
        lp.y = Math.round(curY);
        try {
            wm.addView(dot, lp);
            cursorView = dot;
            DiagnosticLogger.log("CURSOR", "FloatingCursorService attached (" + screenW + "x" + screenH + ")");
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "FloatingCursorService addView failed: " + t.getMessage());
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_MOVE.equals(intent.getAction())) {
            float dx = intent.getFloatExtra("dx", 0f);
            float dy = intent.getFloatExtra("dy", 0f);
            curX = Math.max(0f, Math.min(screenW - 12f, curX + dx));
            curY = Math.max(0f, Math.min(screenH - 12f, curY + dy));
            if (cursorView != null && wm != null && lp != null) {
                cursorView.setVisibility(View.VISIBLE);
                lp.x = Math.round(curX);
                lp.y = Math.round(curY);
                try { wm.updateViewLayout(cursorView, lp); } catch (Throwable ignored) {}
                mainHandler.removeCallbacks(autoHide);
                mainHandler.postDelayed(autoHide, 8000L);
            }
        } else if (intent != null && ACTION_HIDE.equals(intent.getAction())) {
            if (cursorView != null) cursorView.setVisibility(View.GONE);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        mainHandler.removeCallbacks(autoHide);
        if (wm != null && cursorView != null) {
            try { wm.removeView(cursorView); } catch (Throwable ignored) {}
            cursorView = null;
        }
        instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
