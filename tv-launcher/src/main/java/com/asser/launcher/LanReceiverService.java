package com.asser.launcher;

import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * IPv4-first Zero-GMS LAN & Hotspot Receiver Service:
 * - UDP Discovery :47991
 * - HTTP JSON Server :47992 (/ping, /status, /apps, /launch, /launch-source,
 *   /control-panel, /pointer, /cast, /push-apk, /dpad, /clock, /clean-ram)
 */
public final class LanReceiverService extends Service {
    public static final int UDP_PORT = 47991;
    public static final int HTTP_PORT = 47992;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    static {
        try { System.setProperty("java.net.preferIPv4Stack", "true"); } catch (Throwable ignored) {}
    }

    private static volatile boolean running = false;
    private static volatile long lastClientTimeMs = 0L;

    private volatile boolean stopRequested = false;
    private ServerSocket serverSocket;
    private DatagramSocket udpSocket;
    private ExecutorService pool;
    private LauncherPrefs prefs;

    public static boolean isRunning() { return running; }
    public static boolean hasRecentClient() { return System.currentTimeMillis() - lastClientTimeMs < 30000L; }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new LauncherPrefs(this);
        pool = Executors.newCachedThreadPool();
        startServers();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!running && !stopRequested) startServers();
        return START_STICKY;
    }

    private void startServers() {
        stopRequested = false;
        running = true;
        pool.execute(new Runnable() { @Override public void run() { runUdpDiscovery(); } });
        pool.execute(new Runnable() { @Override public void run() { runHttpServer(); } });
        DiagnosticLogger.log("LAN", "Started IPv4 UDP:" + UDP_PORT + " HTTP:" + HTTP_PORT);
    }

    private void runUdpDiscovery() {
        try {
            udpSocket = new DatagramSocket(UDP_PORT);
            udpSocket.setBroadcast(true);
            byte[] buf = new byte[512];
            while (!stopRequested) {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                udpSocket.receive(pkt);
                String msg = new String(pkt.getData(), 0, pkt.getLength(), UTF8).trim();
                if (!msg.startsWith("ASSER_LAUNCHER_DISCOVER|")) continue;
                String incomingToken = msg.substring("ASSER_LAUNCHER_DISCOVER|".length()).trim();
                String expected = TokenUtil.sha256Email(prefs.getPairingEmail());
                if (expected.length() == 0 || !TokenUtil.constantTimeEquals(expected, incomingToken)) {
                    DiagnosticLogger.log("LAN", "UDP discover rejected from " + pkt.getAddress().getHostAddress());
                    continue;
                }
                byte[] outBytes = buildStatusJson().toString().getBytes(UTF8);
                udpSocket.send(new DatagramPacket(outBytes, outBytes.length, pkt.getAddress(), pkt.getPort()));
                lastClientTimeMs = System.currentTimeMillis();
            }
        } catch (Throwable t) {
            if (!stopRequested) DiagnosticLogger.log("ERROR", "UDP loop error: " + t.getMessage());
        } finally {
            try { if (udpSocket != null) udpSocket.close(); } catch (Throwable ignored) {}
        }
    }

    private void runHttpServer() {
        try {
            serverSocket = new ServerSocket(HTTP_PORT);
            while (!stopRequested) {
                final Socket client = serverSocket.accept();
                pool.execute(new Runnable() { @Override public void run() { handleHttpClient(client); } });
            }
        } catch (Throwable t) {
            if (!stopRequested) DiagnosticLogger.log("ERROR", "HTTP server error: " + t.getMessage());
        } finally {
            try { if (serverSocket != null) serverSocket.close(); } catch (Throwable ignored) {}
        }
    }

    private void handleHttpClient(Socket socket) {
        try {
            socket.setSoTimeout(30000);
            InputStream in = new BufferedInputStream(socket.getInputStream());
            OutputStream out = socket.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.length() == 0) return;
            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0].toUpperCase() : "GET";
            String path = parts.length > 1 ? parts[1] : "/";
            int qIdx = path.indexOf('?');
            if (qIdx >= 0) path = path.substring(0, qIdx);

            Map<String, String> headers = new HashMap<String, String>();
            String hLine;
            while ((hLine = readLine(in)) != null && hLine.length() > 0) {
                int c = hLine.indexOf(':');
                if (c > 0) headers.put(hLine.substring(0, c).trim().toLowerCase(), hLine.substring(c + 1).trim());
            }

            long contentLength = 0L;
            String cl = headers.get("content-length");
            if (cl != null) {
                try { contentLength = Long.parseLong(cl); } catch (Throwable ignored) {}
            }

            String expectedToken = TokenUtil.sha256Email(prefs.getPairingEmail());
            String providedToken = headers.get("x-account-token");
            if (expectedToken.length() == 0) {
                sendJson(out, 403, errorJson("Pairing email is not configured on TV"));
                return;
            }
            if (!TokenUtil.constantTimeEquals(expectedToken, providedToken)) {
                sendJson(out, 403, errorJson("X-Account-Token mismatch — verify pairing email"));
                DiagnosticLogger.log("LAN", "403 " + method + " " + path + " (token mismatch)");
                return;
            }

            lastClientTimeMs = System.currentTimeMillis();

            if ("POST".equals(method) && "/push-apk".equals(path)) {
                handlePushApk(in, out, contentLength, headers.get("x-apk-name"));
                return;
            }

            String body = readBody(in, (int) Math.min(contentLength, 512 * 1024));

            if ("/ping".equals(path) || "/status".equals(path)) {
                sendJson(out, 200, buildStatusJson());
            } else if ("/apps".equals(path)) {
                sendJson(out, 200, buildAppsJson());
            } else if ("POST".equals(method) && "/launch".equals(path)) {
                String pkg = new JSONObject(body).optString("packageName", "");
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                    DiagnosticLogger.log("LAN", "Launched " + pkg);
                    sendJson(out, 200, okJson("launched", pkg));
                } else {
                    sendJson(out, 404, errorJson("App not found: " + pkg));
                }
            } else if ("POST".equals(method) && "/launch-source".equals(path)) {
                boolean ok = SourceInputHelper.openInputs(this, new I18n(prefs.isArabic()));
                JSONObject r = new JSONObject();
                r.put("ok", ok);
                r.put("stockPackage", SourceInputHelper.findStockHomeOrTvPackage(this));
                sendJson(out, 200, r);
            } else if ("POST".equals(method) && "/control-panel".equals(path)) {
                Intent openCc = new Intent(RemoteKeyDispatcher.ACTION_OPEN_CONTROL_CENTER);
                openCc.setPackage(getPackageName());
                sendBroadcast(openCc);
                sendJson(out, 200, okJson("panel", "control_center"));
            } else if ("POST".equals(method) && "/pointer".equals(path)) {
                handlePointer(body, out);
            } else if ("POST".equals(method) && "/cast".equals(path)) {
                handleCast(body, out);
            } else if ("POST".equals(method) && "/dpad".equals(path)) {
                JSONObject res = RemoteKeyDispatcher.dispatch(this, new JSONObject(body).optString("key", ""));
                sendJson(out, res.optBoolean("dispatched", false) ? 200 : 422, res);
            } else if ("POST".equals(method) && "/clock".equals(path)) {
                JSONObject req = new JSONObject(body);
                boolean enable = req.has("enabled") ? req.optBoolean("enabled") : !prefs.isClockEnabled();
                prefs.setClockEnabled(enable);
                Intent svc = new Intent(this, FloatingClockService.class);
                if (enable) startService(svc); else stopService(svc);
                JSONObject resp = new JSONObject();
                resp.put("ok", true);
                resp.put("clockEnabled", enable);
                resp.put("overlayType", FloatingClockService.getActiveType());
                sendJson(out, 200, resp);
            } else if ("POST".equals(method) && "/clean-ram".equals(path)) {
                BackgroundBlockerAndCleaner.CleanResult r = BackgroundBlockerAndCleaner.cleanNow(this);
                JSONObject resp = new JSONObject();
                resp.put("ok", true);
                resp.put("killed", r.killedCount);
                resp.put("freeBeforeMb", r.freeBeforeMb);
                resp.put("freeAfterMb", r.freeAfterMb);
                resp.put("totalMb", r.totalMb);
                sendJson(out, 200, resp);
            } else {
                sendJson(out, 404, errorJson("Unknown endpoint: " + path));
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("ERROR", "HTTP request error: " + t.getMessage());
        } finally {
            try { socket.close(); } catch (Throwable ignored) {}
        }
    }

    private void handlePointer(String body, OutputStream out) throws Exception {
        JSONObject req = new JSONObject(body);
        String action = req.optString("action", "move");
        if ("move".equals(action)) {
            float dx = (float) req.optDouble("dx", 0.0);
            float dy = (float) req.optDouble("dy", 0.0);
            FloatingCursorService.moveBy(this, dx, dy);
            sendJson(out, 200, okJson("action", "move"));
        } else if ("tap".equals(action) || "long_press".equals(action)) {
            RemoteKeyDispatcher.dispatch(this, "ok");
            sendJson(out, 200, okJson("action", action));
        } else if ("scroll".equals(action)) {
            float dy = (float) req.optDouble("dy", 0.0);
            RemoteKeyDispatcher.dispatch(this, dy < 0 ? "up" : "down");
            sendJson(out, 200, okJson("action", "scroll"));
        } else if ("hide".equals(action)) {
            FloatingCursorService.hide(this);
            sendJson(out, 200, okJson("action", "hide"));
        } else {
            sendJson(out, 400, errorJson("Unknown pointer action: " + action));
        }
    }

    private void handleCast(String body, OutputStream out) throws Exception {
        JSONObject req = new JSONObject(body);
        String url = req.optString("url", "").trim();
        String title = req.optString("title", "Cast");
        String mode = req.optString("mode", "auto");
        if (url.length() == 0) { sendJson(out, 400, errorJson("Empty URL")); return; }
        String low = url.toLowerCase();
        boolean isDirectVideo = "video".equals(mode)
                || low.endsWith(".mp4") || low.contains(".mp4?")
                || low.endsWith(".m3u8") || low.contains(".m3u8?")
                || low.endsWith(".mkv") || low.endsWith(".webm");
        if (isDirectVideo) {
            Intent player = new Intent(this, CastPlayerActivity.class);
            player.putExtra("url", url);
            player.putExtra("title", title);
            player.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(player);
            sendJson(out, 200, okJson("mode", "player"));
        } else {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(view);
            sendJson(out, 200, okJson("mode", "view"));
        }
    }

    private void handlePushApk(InputStream in, OutputStream out, long contentLength, String nameHeader) throws Exception {
        File dir = GitHubAppStore.getInstallStagingDir(this);
        String safe = (nameHeader == null || nameHeader.length() == 0)
                ? "pushed_app.apk" : nameHeader.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safe.endsWith(".apk")) safe += ".apk";
        File outFile = new File(dir, safe);
        if (outFile.exists()) outFile.delete();

        FileOutputStream fos = new FileOutputStream(outFile);
        byte[] buf = new byte[16 * 1024];
        long remaining = contentLength > 0 ? contentLength : Long.MAX_VALUE;
        long received = 0;
        while (remaining > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, remaining));
            if (n == -1) break;
            fos.write(buf, 0, n);
            received += n;
            if (contentLength > 0) remaining -= n;
        }
        fos.flush();
        fos.close();
        outFile.setReadable(true, false);

        if (!GitHubAppStore.isValidApkZip(outFile)) {
            DiagnosticLogger.log("ERROR", "Push rejected: invalid APK ZIP (" + received + " bytes)");
            sendJson(out, 400, errorJson("Invalid APK file (missing PK ZIP header)"));
            return;
        }

        DiagnosticLogger.log("LAN", "Received APK " + outFile.getAbsolutePath() + " (" + received + " bytes)");
        GitHubAppStore.installApk(this, outFile);
        JSONObject resp = new JSONObject();
        resp.put("ok", true);
        resp.put("bytes", received);
        resp.put("path", outFile.getAbsolutePath());
        sendJson(out, 200, resp);
    }

    private JSONObject buildStatusJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("deviceName", Build.MANUFACTURER + " " + Build.MODEL);
        o.put("androidVersion", Build.VERSION.RELEASE);
        o.put("sdk", Build.VERSION.SDK_INT);
        o.put("ip", TokenUtil.getLocalIpv4());
        o.put("port", HTTP_PORT);
        o.put("freeRamMb", BackgroundBlockerAndCleaner.getFreeRamMb(this));
        o.put("totalRamMb", BackgroundBlockerAndCleaner.getTotalRamMb(this));
        o.put("clockEnabled", prefs.isClockEnabled());
        o.put("clockRunning", FloatingClockService.isRunning());
        o.put("accessibilityEnabled", RemoteAccessibilityService.isConnected());
        o.put("version", BuildConfig.VERSION_NAME);
        return o;
    }

    private JSONObject buildAppsJson() throws Exception {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                ResolveInfo ri = list.get(i);
                JSONObject item = new JSONObject();
                item.put("label", ri.loadLabel(pm).toString());
                item.put("packageName", ri.activityInfo.packageName);
                arr.put(item);
            }
        }
        JSONObject root = new JSONObject();
        root.put("apps", arr);
        return root;
    }

    private static JSONObject okJson(String k, String v) throws Exception {
        JSONObject o = new JSONObject(); o.put("ok", true); o.put(k, v); return o;
    }

    private static JSONObject errorJson(String message) {
        JSONObject o = new JSONObject();
        try { o.put("ok", false); o.put("error", message); } catch (Throwable ignored) {}
        return o;
    }

    private static void sendJson(OutputStream out, int code, JSONObject body) throws Exception {
        byte[] bytes = body.toString().getBytes(UTF8);
        String reason = code == 200 ? "OK" : (code == 403 ? "Forbidden" : "Error");
        String header = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\nConnection: close\r\n\r\n";
        out.write(header.getBytes(UTF8));
        out.write(bytes);
        out.flush();
    }

    private static String readLine(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') bos.write(b);
            if (bos.size() > 4096) break;
        }
        return (b == -1 && bos.size() == 0) ? null : new String(bos.toByteArray(), UTF8);
    }

    private static String readBody(InputStream in, int length) throws Exception {
        if (length <= 0) return "{}";
        byte[] buf = new byte[length];
        int offset = 0;
        while (offset < length) {
            int n = in.read(buf, offset, length - offset);
            if (n == -1) break;
            offset += n;
        }
        return new String(buf, 0, offset, UTF8);
    }

    @Override
    public void onDestroy() {
        stopRequested = true; running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Throwable ignored) {}
        try { if (udpSocket != null) udpSocket.close(); } catch (Throwable ignored) {}
        if (pool != null) pool.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
