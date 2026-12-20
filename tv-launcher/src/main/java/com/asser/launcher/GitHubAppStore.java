package com.asser.launcher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;

/**
 * Lightweight GitHub App Store + F-Droid Classic bootstrap + KitKat TLS 1.2 APK downloader
 * + GitHub Releases self-updater for savant47/asser-launcher.
 */
public final class GitHubAppStore {
    public static final String STORE_URL =
            "https://raw.githubusercontent.com/savant47/asser-launcher/main/store/apps.json";
    public static final String RELEASES_API =
            "https://api.github.com/repos/savant47/asser-launcher/releases/latest";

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

    public static List<StoreItem> fallbackCatalog() {
        List<StoreItem> list = new ArrayList<StoreItem>();
        list.add(new StoreItem(
                "F-Droid Classic",
                "org.fdroid.fdroid",
                "1.20.x",
                14,
                11.4,
                true,
                "متجر التطبيقات الحرة المتوافق مع Android 4.4 KitKat بدون خدمات جوجل.",
                "Open-source app store compatible with Android 4.4 KitKat (Zero-GMS).",
                "https://f-droid.org/F-Droid.apk"));
        list.add(new StoreItem(
                "AsserLauncher TV",
                "com.asser.launcher",
                "latest",
                19,
                0.4,
                false,
                "أحدث إصدار من لانشر AsserLauncher لشاشة التلفاز.",
                "Latest AsserLauncher TV release.",
                "https://github.com/savant47/asser-launcher/releases/latest/download/AsserLauncher-TV-latest.apk"));
        return list;
    }

    private static HttpURLConnection openConnection(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        if (conn instanceof HttpsURLConnection && Build.VERSION.SDK_INT <= 21) {
            try {
                ((HttpsURLConnection) conn).setSSLSocketFactory(new Tls12SocketFactory());
            } catch (Throwable t) {
                DiagnosticLogger.log("STORE", "TLS1.2 patch warning: " + t.getMessage());
            }
        }
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "AsserLauncher-TV/" + BuildConfig.VERSION_NAME);
        return conn;
    }

    public static List<StoreItem> fetchCatalog() {
        List<StoreItem> result = new ArrayList<StoreItem>();
        HttpURLConnection conn = null;
        try {
            conn = openConnection(STORE_URL);
            int code = conn.getResponseCode();
            if (code != 200) {
                DiagnosticLogger.log("STORE", "Catalog HTTP " + code + " — using fallback");
                return fallbackCatalog();
            }
            String json = readAll(conn.getInputStream());
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("apps");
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
                            o.optString("apkUrl", "")
                    ));
                }
            }
            DiagnosticLogger.log("STORE", "Loaded " + result.size() + " apps from GitHub");
            return result.isEmpty() ? fallbackCatalog() : result;
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Catalog fetch failed: " + t.getMessage());
            return fallbackCatalog();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static File downloadApk(Context ctx, String apkUrl, String fileName, DownloadCallback cb) throws Exception {
        File dir = ctx.getExternalCacheDir();
        if (dir == null) dir = ctx.getCacheDir();
        String safeName = fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safeName.endsWith(".apk")) safeName += ".apk";
        File outFile = new File(dir, safeName);
        if (outFile.exists()) outFile.delete();

        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            conn = openConnection(apkUrl);
            int code = conn.getResponseCode();
            if (code >= 400) {
                throw new Exception("HTTP " + code);
            }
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
                    long elapsedMs = Math.max(1L, now - start);
                    int kbps = (int) ((received / 1024L) * 1000L / elapsedMs);
                    cb.onProgress(pct, kbps);
                }
            }
            fos.flush();
            DiagnosticLogger.log("STORE", "Downloaded " + safeName + " (" + (received / 1024L) + " KB)");
            return outFile;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    public static void installApk(Context ctx, File apkFile) {
        try {
            Uri uri = ApkFileProvider.uriForApk(ctx, apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 24) {
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            ctx.startActivity(intent);
            DiagnosticLogger.log("STORE", "Launched installer for " + apkFile.getName());
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Installer launch failed: " + t.getMessage());
        }
    }

    public static UpdateInfo checkSelfUpdate() {
        String current = "v" + BuildConfig.VERSION_NAME;
        HttpURLConnection conn = null;
        try {
            conn = openConnection(RELEASES_API);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            int code = conn.getResponseCode();
            if (code != 200) {
                return new UpdateInfo(false, "", current, "", "HTTP " + code);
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
            boolean isNewer = tag.length() > 0 && !tag.equalsIgnoreCase(current)
                    && compareVersions(tag, current) > 0;
            DiagnosticLogger.log("UPDATER", "Checked latest=" + tag + " current=" + current + " newer=" + isNewer);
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
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        return sb.toString();
    }
}
