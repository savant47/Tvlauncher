package com.asser.remote;

import org.json.JSONObject;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Discovers AsserLauncher TVs using:
 * 1. UDP Broadcast on port 47991 with SHA-256 account token
 * 2. Bounded-thread /24 HTTP /ping probe (supports Mobile Hotspot 192.168.43.x)
 */
public final class TvDiscoveryClient {
    public static final int UDP_PORT = 47991;
    public static final int HTTP_PORT = 47992;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    static {
        try { System.setProperty("java.net.preferIPv4Stack", "true"); } catch (Throwable ignored) {}
    }

    public static final class DiscoveredTv {
        public final String name;
        public final String ip;
        public final int freeRamMb;
        public final String version;

        public DiscoveredTv(String name, String ip, int freeRamMb, String version) {
            this.name = name;
            this.ip = ip;
            this.freeRamMb = freeRamMb;
            this.version = version;
        }
    }

    private TvDiscoveryClient() {
    }

    public static List<DiscoveredTv> scan(final String token) {
        final Map<String, DiscoveredTv> found =
                Collections.synchronizedMap(new LinkedHashMap<String, DiscoveredTv>());

        // 1. UDP Broadcast discovery
        DatagramSocket sock = null;
        try {
            sock = new DatagramSocket();
            sock.setBroadcast(true);
            sock.setSoTimeout(700);
            byte[] payload = ("ASSER_LAUNCHER_DISCOVER|" + token).getBytes(UTF8);
            sock.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("255.255.255.255"), UDP_PORT));

            byte[] buf = new byte[1024];
            long deadline = System.currentTimeMillis() + 1200L;
            while (System.currentTimeMillis() < deadline) {
                try {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    sock.receive(pkt);
                    String json = new String(pkt.getData(), 0, pkt.getLength(), UTF8);
                    JSONObject o = new JSONObject(json);
                    String ip = o.optString("ip", pkt.getAddress().getHostAddress());
                    if (ip.length() > 0) {
                        found.put(ip, new DiscoveredTv(
                                o.optString("deviceName", "Asser TV"),
                                ip,
                                o.optInt("freeRamMb", 0),
                                o.optString("version", "")));
                        DiagnosticLogger.log("SCAN", "UDP found " + ip);
                    }
                } catch (SocketTimeoutException ignored) {
                    break;
                }
            }
        } catch (Throwable t) {
            DiagnosticLogger.log("SCAN", "UDP scan warning: " + t.getMessage());
        } finally {
            if (sock != null) sock.close();
        }

        // 2. Fallback /24 subnet HTTP probe if UDP didn't return TV (e.g. Hotspot AP isolation)
        if (found.isEmpty()) {
            List<String> prefixes = TokenUtil.getLocalSubnets();
            ExecutorService pool = Executors.newFixedThreadPool(16);
            int maxPrefixes = Math.min(2, prefixes.size());
            for (int p = 0; p < maxPrefixes; p++) {
                final String prefix = prefixes.get(p);
                for (int host = 1; host <= 254; host++) {
                    final String candidateIp = prefix + host;
                    pool.execute(new Runnable() {
                        @Override
                        public void run() {
                            if (!found.isEmpty()) return;
                            TvApiClient.ApiResult r = TvApiClient.get(candidateIp, "/ping", token, 280);
                            if (r.httpCode == 200 && r.json != null) {
                                found.put(candidateIp, new DiscoveredTv(
                                        r.json.optString("deviceName", "Asser TV"),
                                        candidateIp,
                                        r.json.optInt("freeRamMb", 0),
                                        r.json.optString("version", "")));
                                DiagnosticLogger.log("SCAN", "Probe found " + candidateIp);
                            }
                        }
                    });
                }
            }
            pool.shutdown();
            try { pool.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }

        return new ArrayList<DiscoveredTv>(found.values());
    }
}
