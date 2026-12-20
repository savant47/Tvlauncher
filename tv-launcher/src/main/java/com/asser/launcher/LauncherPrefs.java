package com.asser.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Thread-safe SharedPreferences wrapper writing asynchronously off the main thread.
 */
public final class LauncherPrefs {
    private static final String PREFS_NAME = "asser_launcher_prefs";
    private static final String KEY_EMAIL = "pairing_email";
    private static final String KEY_PINNED = "pinned_packages_csv";
    private static final String KEY_HIDDEN = "hidden_packages";
    private static final String KEY_CLOCK_ENABLED = "clock_enabled";
    private static final String KEY_CLOCK_24H = "clock_24h";
    private static final String KEY_CLOCK_LAYER = "clock_overlay_layer";
    private static final String KEY_LANG = "lang_mode";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_FIRST_RUN_DONE = "first_run_bootstrap_done";
    private static final String KEY_LAN_ENABLED = "lan_receiver_enabled";
    private static final String KEY_SAVED_VOL = "saved_music_volume";
    private static final String KEY_MUTED = "music_is_muted";

    private static final ExecutorService IO_EXEC = Executors.newSingleThreadExecutor();
    private final SharedPreferences prefs;

    public LauncherPrefs(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getPairingEmail() { return prefs.getString(KEY_EMAIL, ""); }

    public void setPairingEmail(final String email) {
        final String clean = email == null ? "" : email.trim().toLowerCase();
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putString(KEY_EMAIL, clean).apply(); }
        });
    }

    public boolean isClockEnabled() { return prefs.getBoolean(KEY_CLOCK_ENABLED, true); }

    public void setClockEnabled(final boolean enabled) {
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putBoolean(KEY_CLOCK_ENABLED, enabled).commit(); }
        });
    }

    public boolean isClock24h() { return prefs.getBoolean(KEY_CLOCK_24H, false); }

    public void setClock24h(final boolean use24h) {
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putBoolean(KEY_CLOCK_24H, use24h).commit(); }
        });
    }

    /** 0 = TYPE_SYSTEM_ALERT (2003), 1 = TYPE_PHONE (2002), 2 = TYPE_SYSTEM_OVERLAY (2006) */
    public int getClockOverlayLayer() { return prefs.getInt(KEY_CLOCK_LAYER, 0); }

    public void cycleClockOverlayLayer() {
        final int next = (getClockOverlayLayer() + 1) % 3;
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putInt(KEY_CLOCK_LAYER, next).commit(); }
        });
    }

    public int getSavedMusicVolume() { return prefs.getInt(KEY_SAVED_VOL, -1); }
    public boolean isMusicMuted() { return prefs.getBoolean(KEY_MUTED, false); }

    public void setMuteState(final boolean muted, final int savedVol) {
        IO_EXEC.execute(new Runnable() {
            @Override public void run() {
                prefs.edit().putBoolean(KEY_MUTED, muted).putInt(KEY_SAVED_VOL, savedVol).apply();
            }
        });
    }

    public boolean isLanEnabled() { return prefs.getBoolean(KEY_LAN_ENABLED, true); }

    public String getLang() { return prefs.getString(KEY_LANG, "ar"); }
    public boolean isArabic() { return "ar".equals(getLang()); }

    public void setLang(final String lang) {
        final String val = "en".equals(lang) ? "en" : "ar";
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putString(KEY_LANG, val).commit(); }
        });
    }

    public String getThemeMode() { return prefs.getString(KEY_THEME, "dark"); }
    public boolean isDarkTheme() { return !"light".equals(getThemeMode()); }

    public void setThemeMode(final String mode) {
        final String val = "light".equals(mode) ? "light" : "dark";
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putString(KEY_THEME, val).commit(); }
        });
    }

    public boolean isFirstRunDone() { return prefs.getBoolean(KEY_FIRST_RUN_DONE, false); }

    public void setFirstRunDone(final boolean done) {
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putBoolean(KEY_FIRST_RUN_DONE, done).apply(); }
        });
    }

    public List<String> getPinnedPackages() {
        String csv = prefs.getString(KEY_PINNED, "");
        List<String> list = new ArrayList<String>();
        if (csv != null && csv.length() > 0) {
            String[] parts = csv.split(",");
            Set<String> seen = new LinkedHashSet<String>();
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i].trim();
                if (p.length() > 0 && seen.add(p)) list.add(p);
            }
        }
        return list;
    }

    public boolean isPinned(String pkg) { return getPinnedPackages().contains(pkg); }

    public void togglePin(final String pkg) {
        final List<String> list = getPinnedPackages();
        if (list.contains(pkg)) list.remove(pkg); else list.add(0, pkg);
        final String csv = joinCsv(list);
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putString(KEY_PINNED, csv).commit(); }
        });
    }

    public Set<String> getHiddenPackages() {
        Set<String> raw = prefs.getStringSet(KEY_HIDDEN, Collections.<String>emptySet());
        return raw == null ? new HashSet<String>() : new HashSet<String>(raw);
    }

    public void setHidden(final String pkg, final boolean hidden) {
        final Set<String> copy = getHiddenPackages();
        if (hidden) copy.add(pkg); else copy.remove(pkg);
        IO_EXEC.execute(new Runnable() {
            @Override public void run() { prefs.edit().putStringSet(KEY_HIDDEN, copy).commit(); }
        });
    }

    private static String joinCsv(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(items.get(i));
        }
        return sb.toString();
    }
}
