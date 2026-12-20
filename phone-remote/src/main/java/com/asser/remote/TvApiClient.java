package com.asser.remote;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

/**
 * Pure HttpURLConnection client for AsserLauncher returning real HTTP codes and error messages.
 */
public final class TvApiClient {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    static {
        try { System.setProperty("java.net.preferIPv4Stack", "true"); } catch (Throwable ignored) {}
    }

    public static final class ApiResult {
        public final boolean ok;
        public final int httpCode;
        public final JSONObject json;
        public final String error;

        public ApiResult(boolean ok, int httpCode, JSONObject json, String error) {
            this.ok = ok;
            this.httpCode = httpCode;
            this.json = json;
            this.error = error;
        }
    }

    private TvApiClient() {
    }

    public static ApiResult get(String ip, String path, String token, int timeoutMs) {
        return request("GET", ip, path, token, null, timeoutMs);
    }

    public static ApiResult post(String ip, String path, String token, JSONObject body, int timeoutMs) {
        return request("POST", ip, path, token, body == null ? "{}" : body.toString(), timeoutMs);
    }

    private static ApiResult request(String method, String ip, String path, String token, String jsonBody, int timeoutMs) {
        if (ip == null || ip.trim().length() == 0) {
            return new ApiResult(false, 0, null, "TV IP is empty");
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL("http://" + ip.trim() + ":" + TvDiscoveryClient.HTTP_PORT + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs + 1500);
            conn.setRequestProperty("X-Account-Token", token == null ? "" : token);
            conn.setRequestProperty("Accept", "application/json");
            if (jsonBody != null) {
                conn.setDoOutput(true);
                byte[] bytes = jsonBody.getBytes(UTF8);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setFixedLengthStreamingMode(bytes.length);
                OutputStream os = conn.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            }

            int code = conn.getResponseCode();
            InputStream stream = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            String raw = readAll(stream);
            JSONObject obj = null;
            if (raw.length() > 0 && raw.trim().startsWith("{")) {
                try { obj = new JSONObject(raw); } catch (Throwable ignored) {}
            }
            if (code == 403) {
                String msg = (obj != null && obj.has("error"))
                        ? obj.optString("error") : "HTTP 403 — Pairing email mismatch!";
                return new ApiResult(false, 403, obj, msg);
            }
            if (code >= 200 && code < 300) {
                return new ApiResult(true, code, obj, "");
            }
            String err = (obj != null && obj.has("error")) ? obj.optString("error") : ("HTTP " + code);
            return new ApiResult(false, code, obj, err);
        } catch (Throwable t) {
            return new ApiResult(false, 0, null, t.getClass().getSimpleName() + ": " + t.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream in) {
        if (in == null) return "";
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(in, UTF8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }
}
