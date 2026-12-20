package com.asser.remote;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure JDK SHA-256 pairing token derivation and active Wi-Fi/Hotspot /24 subnet prefix finder.
 */
public final class TokenUtil {
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private TokenUtil() {
    }

    public static String sha256Email(String email) {
        if (email == null) return "";
        String clean = email.trim().toLowerCase();
        if (clean.length() == 0) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(clean.getBytes(UTF8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (int i = 0; i < d.length; i++) {
                int v = d[i] & 0xFF;
                if (v < 16) sb.append('0');
                sb.append(Integer.toHexString(v));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static List<String> getLocalSubnets() {
        Set<String> prefixes = new LinkedHashSet<String>();
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs != null && ifs.hasMoreElements()) {
                NetworkInterface nif = ifs.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        String host = addr.getHostAddress();
                        if (host != null && !host.startsWith("169.254.")) {
                            int dot = host.lastIndexOf('.');
                            if (dot > 0) prefixes.add(host.substring(0, dot + 1));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        // Ensure common Android Hotspot subnet is checked when tethering
        prefixes.add("192.168.43.");
        return new ArrayList<String>(prefixes);
    }
}
