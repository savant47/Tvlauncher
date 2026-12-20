package com.asser.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;

/**
 * KitKat-safe GitHub App Store + APK installer:
 * - IPv4-first networking + TLS 1.2 socket patch on API <= 21
 * - Follows HTTP 301/302/307/308 cross-host redirects
 * - World-readable APK staging + PK\x03\x04 ZIP magic check + PackageInfo logging
 * - Auto-pauses FloatingClockService before ACTION_VIEW so type=2003 never blocks installs
 */
public final class GitHubAppStore {
    public static final String STORE_URL =
            "https://raw.githubusercontent.com/savant47/asser-launcher/main/store/apps.json";
    public static final String RELEASES_API =
            "https://api.github.com/repos/savant47/asser-launcher/releases/latest";

    static {
        try { System.setProperty("java.net.preferIPv4Stack", "true"); } catch (Throwable ignored) {}
    }

    public static final class StoreItem {
        public final String name;
        public final String packageName;
        public final String version;
        public final int minSdk;
        public final double sizeMb;
        public final boolean essential;
        public final String description;
        public final String descriptionEn;
        public final String apkUrl;

        public StoreItem(String name, String packageName, String version, int minSdk,
                         double sizeMb, boolean essential, String description,
                         String descriptionEn, String apkUrl) {
            this.name = name;
            this.packageName = packageName;
            this.version = version;
            this.minSdk = minSdk;
            this.sizeMb = sizeMb;
            this.essential = essential;
            this.description = description;
            this.descriptionEn = descriptionEn;
            this.apkUrl = apkUrl;
        }
    }

    public static final class UpdateInfo {
        public final boolean available;
        public final String latestTag;
        public final String currentVersion;
        public final String downloadUrl;
        public final String error;

        public UpdateInfo(boolean available, String latestTag, String currentVersion,
                          String downloadUrl, String error) {
            this.available = available;
            this.latestTag = latestTag;
            this.currentVersion = currentVersion;
            this.downloadUrl = downloadUrl;
            this.error = error;
        }
    }

    public interface DownloadCallback {
        void onProgress(int percent, int kbps);
    }

    private GitHubAppStore() {
    }

    public static File getInstallStagingDir(Context ctx) {
        File ext = ctx.getExternalCacheDir();
        if (ext != null && (ext.exists() || ext.mkdirs()) && ext.canWrite()) {
            ext.setReadable(true, false);
            return ext;
        }
        try {
            File dl = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "AsserLauncher");
            if (dl.exists() || dl.mkdirs()) {
                dl.setReadable(true, false);
                return dl;
            }
        } catch (Throwable ignored) {}
        File internal = ctx.getCacheDir();
        internal.setReadable(true, false);
        return internal;
    }

    public static boolean isValidApkZip(File f) {
        if (f == null || !f.exists() || f.length() < 1024L) return false;
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            byte[] magic = new byte[4];
            int n = fis.read(magic);
            return n == 4 && magic[0] == 0x50 && magic[1] == 0x4B
                    && magic[2] == 0x03 && magic[3] == 0x04;
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (fis != null) fis.close(); } catch (Throwable ignored) {}
        }
    }

    public static List<StoreItem> fallbackCatalog() {
        List<StoreItem> list = new ArrayList<StoreItem>();
        list.add(new StoreItem("F-Droid Classic (KitKat)", "org.fdroid.fdroid", "1.19", 14, 10.6, true,
                "متجر التطبيقات الحرة المتوافق مع Android 4.4 KitKat بدون خدمات جوجل.",
                "Open-source app store (v1.19, minSdk 14) compatible with KitKat.",
                "https://f-droid.org/repo/org.fdroid.fdroid_1019050.apk"));
        list.add(new StoreItem("AsserLauncher TV", "com.asser.launcher", "latest", 19, 0.9, false,
                "أحدث إصدار من لانشر AsserLauncher لشاشة التلفاز.",
                "Latest AsserLauncher TV release.",
                "https://github.com/savant47/asser-launcher/releases/latest/download/AsserLauncher-TV-latest.apk"));
        return list;
    }

    private static HttpURLConnection openWithRedirects(String urlStr) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            if (conn instanceof HttpsURLConnection && Build.VERSION.SDK_INT <= 21) {
                try { ((HttpsURLConnection) conn).setSSLSocketFactory(new Tls12SocketFactory()); }
                catch (Throwable ignored) {}
            }
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "AsserLauncher-TV/" + BuildConfig.VERSION_NAME);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.length() == 0) throw new Exception("Empty redirect");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            return conn;
        }
        throw new Exception("Too many redirects");
    }

    public static List<StoreItem> fetchCatalog() {
        List<StoreItem> result = new ArrayList<StoreItem>();
        HttpURLConnection conn = null;
        try {
            conn = openWithRedirects(STORE_URL);
            if (conn.getResponseCode() != 200) return fallbackCatalog();
            JSONArray arr = new JSONObject(readAll(conn.getInputStream())).optJSONArray("apps");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    result.add(new StoreItem(
                            o.optString("name", "App"),
                            o.optString("packageName", ""),
                            o.optString("version", ""),
                            o.optInt("minSdk", 19),
                            o.optDouble("sizeMb", 0.0),
                            o.optBoolean("essential", false),
                            o.optString("description", ""),
                            o.optString("descriptionEn", o.optString("description", "")),
                            o.optString("apkUrl", "")));
                }
            }
            DiagnosticLogger.log("STORE", "Loaded " + result.size() + " apps");
            return result.isEmpty() ? fallbackCatalog() : result;
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Catalog fetch failed: " + t.getMessage());
            return fallbackCatalog();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static File downloadApk(Context ctx, String apkUrl, String fileName, DownloadCallback cb) throws Exception {
        File dir = getInstallStagingDir(ctx);
        String safeName = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safeName.endsWith(".apk")) safeName += ".apk";
        File outFile = new File(dir, safeName);
        if (outFile.exists()) outFile.delete();

        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            conn = openWithRedirects(apkUrl);
            int code = conn.getResponseCode();
            if (code >= 400) throw new Exception("HTTP " + code);
            int total = conn.getContentLength();
            in = new BufferedInputStream(conn.getInputStream());
            fos = new FileOutputStream(outFile);
            byte[] buf = new byte[16 * 1024];
            long received = 0;
            long start = System.currentTimeMillis();
            long lastNotify = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                fos.write(buf, 0, n);
                received += n;
                long now = System.currentTimeMillis();
                if (cb != null && now - lastNotify > 250L) {
                    lastNotify = now;
                    int pct = total > 0 ? (int) ((received * 100L) / total) : -1;
                    int kbps = (int) ((received / 1024L) * 1000L / Math.max(1L, now - start));
                    cb.onProgress(pct, kbps);
                }
            }
            fos.flush();
            outFile.setReadable(true, false);
            if (!isValidApkZip(outFile)) {
                throw new Exception("Downloaded file is not a valid APK ZIP (missing PK header)");
            }
            DiagnosticLogger.log("STORE", "Downloaded " + outFile.getAbsolutePath() + " (" + received + " bytes)");
            return outFile;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    public static void installApk(Context ctx, File apkFile) {
        try {
            apkFile.setReadable(true, false);
            if (!isValidApkZip(apkFile)) {
                DiagnosticLogger.log("ERROR", "Refusing install: invalid APK ZIP " + apkFile.getAbsolutePath());
                return;
            }
            PackageInfo pi = ctx.getPackageManager()
                    .getPackageArchiveInfo(apkFile.getAbsolutePath(), 0);
            String infoLog = pi != null
                    ? (pi.packageName + " v" + pi.versionCode + " (" + pi.versionName + ")")
                    : "unparsed";
            DiagnosticLogger.log("STORE", "Staging install: " + apkFile.getAbsolutePath()
                    + " bytes=" + apkFile.length() + " info=" + infoLog);

            // CRITICAL KitKat fix: pause overlay clock BEFORE PackageInstaller opens
            FloatingClockService.pauseForInstaller(ctx);

            Uri uri = (Build.VERSION.SDK_INT >= 24)
                    ? ApkFileProvider.uriForApk(ctx, apkFile)
                    : Uri.fromFile(apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 24) {
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            ctx.startActivity(intent);
        } catch (Throwable t) {
            FloatingClockService.resumeAfterInstaller(ctx);
            DiagnosticLogger.log("ERROR", "Installer launch failed: " + t.getMessage());
        }
    }

    public static UpdateInfo checkSelfUpdate() {
        String current = "v" + BuildConfig.VERSION_NAME;
        HttpURLConnection conn = null;
        try {
            conn = openWithRedirects(RELEASES_API);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            if (conn.getResponseCode() != 200) {
                return new UpdateInfo(false, "", current, "", "HTTP " + conn.getResponseCode());
            }
            JSONObject root = new JSONObject(readAll(conn.getInputStream()));
            String tag = root.optString("tag_name", "");
            String dlUrl = "";
            JSONArray assets = root.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String name = a.optString("name", "");
                    if (name.contains("AsserLauncher-TV") && name.endsWith(".apk")) {
                        dlUrl = a.optString("browser_download_url", "");
                        if (name.contains("latest")) break;
                    }
                }
            }
            boolean isNewer = tag.length() > 0 && compareVersions(tag, current) > 0;
            DiagnosticLogger.log("UPDATER", "latest=" + tag + " current=" + current + " newer=" + isNewer);
            return new UpdateInfo(isNewer, tag, current, dlUrl, "");
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Update check failed: " + t.getMessage());
            return new UpdateInfo(false, "", current, "", t.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static int compareVersions(String a, String b) {
        String[] pa = a.replace("v", "").replace("V", "").split("\\.");
        String[] pb = b.replace("v", "").replace("V", "").split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? safeInt(pa[i]) : 0;
            int vb = i < pb.length ? safeInt(pb[i]) : 0;
            if (va != vb) return va - vb;
        }
        return 0;
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (Throwable t) { return 0; }
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        return sb.toString();
    }
}
