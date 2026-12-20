package com.asser.launcher;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/**
 * Optional DeviceAdminReceiver enabling one-tap Sleep / Screen Off and Sleep Timer (15/30/60 min).
 * Gracefully shows an Arabic/English toast fallback if CVTE firmware hides Device Admin.
 */
public final class SleepAdminReceiver extends DeviceAdminReceiver {
    private static final Handler TIMER_HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable pendingSleep;

    public static ComponentName component(Context ctx) {
        return new ComponentName(ctx, SleepAdminReceiver.class);
    }

    public static void lockNow(Context ctx, I18n i18n) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = component(ctx);
            if (dpm != null && dpm.isAdminActive(admin)) {
                dpm.lockNow();
                DiagnosticLogger.log("SLEEP", "DevicePolicyManager.lockNow() executed");
                return;
            }
            Intent req = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            req.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            req.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    i18n.isArabic() ? "تفعيل قفل الشاشة للسكون من لوحة التحكم"
                            : "Enable screen lock for Sleep from Control Center");
            req.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(req);
            DiagnosticLogger.log("SLEEP", "Prompted Device Admin activation");
        } catch (Throwable t) {
            DiagnosticLogger.log("SLEEP", "Device Admin unavailable on firmware: " + t.getMessage());
            Toast.makeText(ctx,
                    i18n.isArabic()
                            ? "وضع السكون غير مدعوم من نظام CVTE — استخدم زر POWER في الريموت"
                            : "Screen lock is hidden by CVTE firmware — use the physical POWER button",
                    Toast.LENGTH_LONG).show();
        }
    }

    public static void scheduleSleep(final Context ctx, final int minutes, final I18n i18n) {
        if (pendingSleep != null) {
            TIMER_HANDLER.removeCallbacks(pendingSleep);
            pendingSleep = null;
        }
        if (minutes <= 0) {
            Toast.makeText(ctx, i18n.isArabic() ? "تم إلغاء مؤقت النوم" : "Sleep timer canceled",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        pendingSleep = new Runnable() {
            @Override
            public void run() {
                lockNow(ctx.getApplicationContext(), i18n);
                pendingSleep = null;
            }
        };
        TIMER_HANDLER.postDelayed(pendingSleep, minutes * 60L * 1000L);
        DiagnosticLogger.log("SLEEP", "Scheduled sleep timer: " + minutes + " min");
        Toast.makeText(ctx,
                i18n.isArabic() ? "تم ضبط مؤقت النوم بعد " + minutes + " دقيقة"
                        : "Sleep timer set for " + minutes + " min",
                Toast.LENGTH_SHORT).show();
    }
}
