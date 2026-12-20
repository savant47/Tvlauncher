package com.asser.launcher;

/**
 * Lightweight bilingual Arabic (RTL default) and English (LTR) strings table.
 */
public final class I18n {
    private final boolean ar;

    public I18n(boolean arabic) {
        this.ar = arabic;
    }

    public boolean isArabic() {
        return ar;
    }

    public String appTitle() { return "AsserLauncher"; }
    public String controlCenter() { return ar ? "لوحة التحكم" : "Control Center"; }
    public String appStore() { return ar ? "المتجر الخفيف" : "App Store"; }
    public String cleanRam() { return ar ? "تنظيف الرام" : "Clean RAM"; }
    public String inputs() { return ar ? "المداخل" : "Inputs"; }
    public String settings() { return ar ? "الإعدادات" : "Settings"; }
    public String diagnostics() { return ar ? "السجل" : "Diagnostics"; }
    public String dockTitle() { return ar ? "المفضلة (Dock)" : "Favorites Dock"; }
    public String dockHint() { return ar ? "اضغط مطولاً على أي تطبيق لتثبيته هنا" : "Long-press any app to pin to Dock"; }
    public String allAppsTitle() { return ar ? "التطبيقات" : "All Apps"; }
    public String ramLabel(int freeMb) { return "RAM: " + freeMb + " MB"; }
    public String noIp() { return ar ? "لا توجد شبكة" : "Offline"; }
    public String clockOn() { return ar ? "الساعة العائمة: تعمل" : "Floating Clock: ON"; }
    public String clockOff() { return ar ? "الساعة العائمة: متوقفة" : "Floating Clock: OFF"; }
    public String clockFormat24() { return ar ? "تنسيق 24 ساعة" : "24-Hour Format"; }
    public String langToggle() { return ar ? "English (LTR)" : "العربية (RTL)"; }
    public String themeToggle(boolean isDark) {
        if (ar) return isDark ? "الوضع الفاتح" : "الوضع الداكن";
        return isDark ? "Light Mode" : "Dark Mode";
    }
    public String pairingInfo() { return ar ? "ربط الهاتف" : "Phone Pairing"; }
    public String freezeStock() { return ar ? "حجب وتجميد اللانشر الأصلي" : "Freeze Stock Launcher"; }
    public String checkUpdates() { return ar ? "تحديث اللانشر" : "Check Updates"; }
    public String overlayPermission() { return ar ? "إذن الظهور فوق التطبيقات" : "Overlay Permission"; }
    public String accessibilityStatus(boolean enabled) {
        if (ar) return enabled ? "خدمة الأزرار العامة: مفعّلة" : "خدمة الأزرار العامة: معطّلة (اضغط للتفعيل)";
        return enabled ? "Global Remote Keys: Enabled" : "Global Remote Keys: Disabled (Tap to enable)";
    }
    public String pinApp() { return ar ? "تثبيت في شريط Dock" : "Pin to Dock"; }
    public String unpinApp() { return ar ? "إزالة من شريط Dock" : "Unpin from Dock"; }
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
    public String refresh() { return ar ? "تحديث" : "Refresh"; }
    public String copied() { return ar ? "تم النسخ إلى الحافظة" : "Copied to clipboard"; }
    public String pairingExplain() {
        return ar
                ? "بريد الربط هو أي بريد إلكتروني تختاره (مثلاً: name@example.com) وتكتبه نفسه داخل تطبيق Asser Remote على الهاتف. يُستخدم محلياً فقط لتوليد رمز حماية SHA-256 (X-Account-Token) ولا يُرسل لأي خادم خارجي."
                : "Pairing email is any email you choose and enter identically in Asser Remote on your phone. It is hashed locally via SHA-256 (X-Account-Token) to protect local Wi-Fi commands and never leaves your network.";
    }
    public String stockWarning() {
        return ar
                ? "تحذير أمان مهم (CVTE_MSD338): تأكد أولاً أن زر SOURCE في الريموت الأصلي يبدّل مداخل HDMI/AV بنجاح قبل تجميد اللانشر الأصلي!"
                : "Safety Warning (CVTE_MSD338): Verify your physical remote SOURCE button switches HDMI/AV inputs BEFORE disabling the stock launcher!";
    }
    public String bootstrapTitle() {
        return ar ? "تثبيت التطبيقات الأساسية" : "Install Essential Apps";
    }
    public String bootstrapMsg() {
        return ar
                ? "ابدأ بتثبيت متجر F-Droid Classic المتوافق مع Android 4.4 KitKat لتنزيل التطبيقات الخفيفة بأمان بدون خدمات جوجل."
                : "Start by installing F-Droid Classic (Android 4.4 KitKat compatible) to browse lightweight open-source apps without Google services.";
    }
}
