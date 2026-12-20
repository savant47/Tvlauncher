package com.asser.remote;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Tiny 120-entry ring buffer for troubleshooting pairing, cast, DPAD, and APK push errors.
 */
public final class DiagnosticLogger {
    private static final int MAX = 120;
    private static final String[] BUF = new String[MAX];
    private static int head = 0;
    private static int count = 0;
    private static final SimpleDateFormat FMT = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private DiagnosticLogger() {
    }

    public static synchronized void log(String tag, String msg) {
        String ts = FMT.format(new Date());
        BUF[head] = ts + " [" + tag + "] " + msg;
        head = (head + 1) % MAX;
        if (count < MAX) count++;
    }

    public static synchronized String dump() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            int idx = (head - 1 - i + MAX) % MAX;
            if (BUF[idx] != null) sb.append(BUF[idx]).append('\n');
        }
        return sb.toString();
    }

    public static synchronized void clear() {
        for (int i = 0; i < MAX; i++) BUF[i] = null;
        head = 0;
        count = 0;
    }
}
