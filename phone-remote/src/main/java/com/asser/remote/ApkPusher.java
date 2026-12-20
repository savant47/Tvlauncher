package com.asser.remote;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Fetches store/apps.json on the modern phone (reliable TLS), downloads selected APKs
 * or reads a local SAF URI, and pushes raw APK bytes over LAN HTTP to POST /push-apk on the TV.
 */
public final class ApkPusher {
    public static final String STORE_URL =
            "https://raw.githubusercontent.com/savant47/asser-launcher/main/store/apps.json";

    public static final class StoreEntry {
        public final String name;
        public final String packageName;
        public final double sizeMb;
        public final String apkUrl;

        public StoreEntry(String name, String packageName, double sizeMb, String apkUrl) {
            this.name = name;
            this.packageName = packageName;
            this.sizeMb = sizeMb;
            this.apkUrl = apkUrl;
        }
    }

    private ApkPusher() {
    }

    public static List<StoreEntry> fetchStoreCatalog() {
        List<StoreEntry> out = new ArrayList<StoreEntry>();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(STORE_URL).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            if (conn.getResponseCode() == 200) {
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                JSONArray arr = new JSONObject(sb.toString()).optJSONArray("apps");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        out.add(new StoreEntry(
                                o.optString("name", "App"),
                                o.optString("packageName", ""),
                                o.optDouble("sizeMb", 0.0),
                                o.optString("apkUrl", "")));
                    }
                }
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("STORE", "Fetch failed: " + t.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
        if (out.isEmpty()) {
            out.add(new StoreEntry("F-Droid Classic", "org.fdroid.fdroid", 11.4, "https://f-droid.org/F-Droid.apk"));
            out.add(new StoreEntry("AsserLauncher TV", "com.asser.launcher", 0.4,
                    "https://github.com/savant47/asser-launcher/releases/latest/download/AsserLauncher-TV-latest.apk"));
        }
        return out;
    }

    public static String pushFromUrl(String tvIp, String token, String apkUrl, String fileName) {
        HttpURLConnection dl = null;
        HttpURLConnection up = null;
        try {
            dl = (HttpURLConnection) new URL(apkUrl).openConnection();
            dl.setConnectTimeout(12000);
            dl.setReadTimeout(30000);
            dl.setInstanceFollowRedirects(true);
            int dlCode = dl.getResponseCode();
            if (dlCode >= 400) return "Download HTTP " + dlCode;

            long contentLen = dl.getContentLength();
            InputStream in = new BufferedInputStream(dl.getInputStream());

            up = openUploadConnection(tvIp, token, fileName, contentLen);
            long sent = pipeStream(in, up.getOutputStream());
            in.close();
            int upCode = up.getResponseCode();
            DiagnosticLogger.log("PUSH", "URL push " + fileName + " (" + (sent / 1024L) + " KB) HTTP " + upCode);
            return upCode == 200 ? "OK (" + (sent / 1024L) + " KB)" : ("TV HTTP " + upCode);
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "URL push failed: " + t.getMessage());
            return "Error: " + t.getMessage();
        } finally {
            if (dl != null) dl.disconnect();
            if (up != null) up.disconnect();
        }
    }

    public static String pushFromUri(Context ctx, String tvIp, String token, Uri apkUri, String fileName) {
        HttpURLConnection up = null;
        InputStream in = null;
        try {
            in = ctx.getContentResolver().openInputStream(apkUri);
            if (in == null) return "Cannot read selected APK";
            up = openUploadConnection(tvIp, token, fileName, -1);
            long sent = pipeStream(in, up.getOutputStream());
            int upCode = up.getResponseCode();
            DiagnosticLogger.log("PUSH", "Local push " + fileName + " (" + (sent / 1024L) + " KB) HTTP " + upCode);
            return upCode == 200 ? "OK (" + (sent / 1024L) + " KB)" : ("TV HTTP " + upCode);
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "Local push failed: " + t.getMessage());
            return "Error: " + t.getMessage();
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            if (up != null) up.disconnect();
        }
    }

    private static HttpURLConnection openUploadConnection(String tvIp, String token, String fileName, long contentLen) throws Exception {
        URL url = new URL("http://" + tvIp.trim() + ":" + TvDiscoveryClient.HTTP_PORT + "/push-apk");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(45000);
        conn.setRequestProperty("X-Account-Token", token);
        conn.setRequestProperty("X-Apk-Name", fileName);
        conn.setRequestProperty("Content-Type", "application/vnd.android.package-archive");
        if (contentLen > 0 && contentLen < Integer.MAX_VALUE) {
            conn.setFixedLengthStreamingMode((int) contentLen);
        } else {
            conn.setChunkedStreamingMode(16 * 1024);
        }
        return conn;
    }

    private static long pipeStream(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[16 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            total += n;
        }
        out.flush();
        out.close();
        return total;
    }
}
