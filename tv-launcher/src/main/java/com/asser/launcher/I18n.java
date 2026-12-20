package com.asser.launcher;

/**
 * Lightweight bilingual Arabic (RTL default) and English (LTR) strings table.
 */
public final class I18n {
    private final boolean ar;

    public I18n(boolean arabic) {
        this.ar = arabic;
    }

    public boolean isArabic() { return ar; }

    public String appTitle() { return "AsserLauncher"; }
    public String controlCenter() { return ar ? "لوحة التحكم" : "Control Center"; }
    public String appStore() { return ar ? "المتجر الخفيف" : "App Store"; }
    public String cleanRam() { return ar ? "تنظيف الرام" : "Clean RAM"; }
    public String inputs() { return ar ? "مداخل HDMI/AV / التلفاز الأصلي" : "HDMI/AV / Stock TV"; }
    public String inputsShort() { return ar ? "المداخل" : "Source"; }
    public String settings() { return ar ? "الإعدادات" : "Settings"; }
    public String diagnostics() { return ar ? "السجل التشخيصي" : "Diagnostics"; }
    public String dockTitle() { return ar ? "الشريط العلوي (المفضلة)" : "Top Shelf (Favorites)"; }
    public String dockHint() { return ar ? "اضغط مطولاً على أي تطبيق أو MENU لتثبيته هنا" : "Long-press OK or MENU on any app to pin here"; }
    public String allAppsTitle() { return ar ? "التطبيقات" : "All Apps"; }
    public String ramLabel(int freeMb) { return "RAM: " + freeMb + " MB"; }
    public String noIp() { return ar ? "لا توجد شبكة" : "Offline"; }
    public String clockOn() { return ar ? "الساعة العائمة: تعمل" : "Floating Clock: ON"; }
    public String clockOff() { return ar ? "الساعة العائمة: متوقفة" : "Floating Clock: OFF"; }
    public String clockFormat24() { return ar ? "تنسيق 24 ساعة" : "24-Hour Format"; }
    public String clockLayer(int layer) {
        String name = layer == 0 ? "2003 ALERT" : (layer == 1 ? "2002 PHONE" : "2006 OVERLAY");
        return (ar ? "طبقة الساعة: " : "Clock Layer: ") + name;
    }
    public String sleepNow() { return ar ? "السكون / إطفاء الشاشة" : "Sleep / Screen Off"; }
    public String sleepTimer() { return ar ? "مؤقت النوم (15/30/60 د)" : "Sleep Timer (15/30/60m)"; }
    public String langToggle() { return ar ? "English (LTR)" : "العربية (RTL)"; }
    public String themeToggle(boolean isDark) {
        if (ar) return isDark ? "الوضع الفاتح" : "الوضع الداكن";
        return isDark ? "Light Mode" : "Dark Mode";
    }
    public String pairingInfo() { return ar ? "ربط الهاتف" : "Phone Pairing"; }
    public String freezeStock() { return ar ? "إدارة التطبيقات وتجميد اللانشر الأصلي" : "App Manager & Stock Freeze"; }
    public String checkUpdates() { return ar ? "تحديث اللانشر" : "Check Updates"; }
    public String overlayPermission() { return ar ? "إذن الظهور فوق التطبيقات" : "Overlay Permission"; }
    public String accessibilityStatus(boolean enabled) {
        if (ar) return enabled ? "خدمة الأزرار العامة: مفعّلة" : "خدمة الأزرار العامة: معطّلة (اضغط للتفعيل)";
        return enabled ? "Global Remote Keys: Enabled" : "Global Remote Keys: Disabled (Tap to enable)";
    }
    public String pinApp() { return ar ? "تثبيت في المفضلة" : "Pin to Top Shelf"; }
    public String unpinApp() { return ar ? "إزالة من المفضلة" : "Unpin from Top Shelf"; }
    public String hideApp() { return ar ? "إخفاء من الشبكة" : "Hide from Grid"; }
    public String showHidden() { return ar ? "إظهار التطبيقات المخفية" : "Restore Hidden Apps"; }
    public String appInfo() { return ar ? "معلومات التطبيق" : "App Info"; }
    public String uninstall() { return ar ? "إلغاء التثبيت" : "Uninstall"; }
    public String freezePkg() { return ar ? "تجميد / إيقاف" : "Freeze / Disable"; }
    public String close() { return ar ? "إغلاق" : "Close"; }
    public String save() { return ar ? "حفظ" : "Save"; }
    public String copy() { return ar ? "نسخ" : "Copy"; }
    public String clear() { return ar ? "مسح" : "Clear"; }
    public String install() { return ar ? "تثبيت" : "Install"; }
    public String later() { return ar ? "لاحقاً" : "Later"; }
    public String copied() { return ar ? "تم النسخ إلى الحافظة" : "Copied to clipboard"; }
    public String pairingExplain() {
        return ar
                ? "بريد الربط هو أي بريد إلكتروني تختاره وتكتبه نفسه داخل تطبيق Asser Remote على الهاتف. يُستخدم محلياً فقط لتوليد رمز حماية SHA-256 (X-Account-Token) ولا يُرسل لأي خادم خارجي."
                : "Pairing email is any email you enter identically in Asser Remote on your phone. It is hashed locally via SHA-256 (X-Account-Token) to protect local Wi-Fi commands.";
    }
    public String stockWarning() {
        return ar
                ? "تحذير أمان (CVTE_MSD338): تأكد أولاً أن زر SOURCE في ريموت JAC يعمل ويبدّل HDMI/AV قبل تجميد اللانشر الأصلي!"
                : "Safety Warning (CVTE_MSD338): Verify your physical SOURCE key switches HDMI/AV BEFORE disabling the stock launcher!";
    }
    public String bootstrapTitle() { return ar ? "تثبيت التطبيقات الأساسية" : "Install Essential Apps"; }
    public String bootstrapMsg() {
        return ar
                ? "ابدأ بتثبيت F-Droid Classic (v1.19 المتوافق مع Android 4.4 KitKat) لتنزيل التطبيقات الخفيفة بدون خدمات جوجل."
                : "Start by installing F-Droid Classic (v1.19, Android 4.4 KitKat compatible) to browse lightweight open-source apps.";
    }
}
