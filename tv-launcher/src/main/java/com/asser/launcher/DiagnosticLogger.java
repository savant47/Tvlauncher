package com.asser.launcher;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight 200-entry ring-buffer diagnostic logger tracking clicks, navigation,
 * heap MB, slow UI ops, clock overlay state, source intents, LAN events, and errors.
 */
public final class DiagnosticLogger {
    private static final int MAX_ENTRIES = 200;
    private static final String[] BUFFER = new String[MAX_ENTRIES];
    private static int head = 0;
    private static int count = 0;
    private static final SimpleDateFormat TIME_FMT =
            new SimpleDateFormat("HH:mm:ss", Locale.US);

    private DiagnosticLogger() {
    }

    public static synchronized void log(String tag, String message) {
        String ts;
        try {
            ts = TIME_FMT.format(new Date());
        } catch (Throwable t) {
            ts = "--:--:--";
        }
        String entry = ts + " [" + tag + "] (" + getHeapUsedMb() + "MB) " + message;
        BUFFER[head] = entry;
        head = (head + 1) % MAX_ENTRIES;
        if (count < MAX_ENTRIES) {
            count++;
        }
    }

    public static void logSlowOp(String tag, String opName, long startMs) {
        long elapsed = System.currentTimeMillis() - startMs;
        if (elapsed >= 40L) {
            log(tag, "SLOW " + opName + " took " + elapsed + "ms");
        }
    }

    public static int getHeapUsedMb() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        return (int) (used / (1024L * 1024L));
    }

    public static synchronized List<String> snapshotNewestFirst() {
        List<String> out = new ArrayList<String>(count);
        for (int i = 0; i < count; i++) {
            int idx = (head - 1 - i + MAX_ENTRIES) % MAX_ENTRIES;
            if (BUFFER[idx] != null) {
                out.add(BUFFER[idx]);
            }
        }
        return out;
    }

    public static synchronized String dumpText() {
        List<String> lines = snapshotNewestFirst();
        StringBuilder sb = new StringBuilder(lines.size() * 64);
        for (int i = 0; i < lines.size(); i++) {
            sb.append(lines.get(i)).append('\n');
        }
        return sb.toString();
    }

    public static synchronized void clear() {
        for (int i = 0; i < MAX_ENTRIES; i++) {
            BUFFER[i] = null;
        }
        head = 0;
        count = 0;
        log("LOG", "Diagnostic buffer cleared");
    }
}
