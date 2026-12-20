package com.asser.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.view.KeyEvent;

import org.json.JSONObject;

/**
 * Dispatches remote /dpad commands with KitKat-safe toggle mute (saving/restoring
 * STREAM_MUSIC volume in SharedPreferences) and structured JSON status responses.
 */
public final class RemoteKeyDispatcher {
    public static final String ACTION_REMOTE_KEY = "com.asser.launcher.ACTION_REMOTE_KEY";
    public static final String ACTION_OPEN_CONTROL_CENTER = "com.asser.launcher.ACTION_OPEN_CC";
    public static final String EXTRA_KEY_CODE = "key_code";

    private RemoteKeyDispatcher() {
    }

    public static JSONObject dispatch(Context ctx, String keyName) {
        JSONObject res = new JSONObject();
        String k = keyName == null ? "" : keyName.trim().toLowerCase();
        try {
            if ("volume_up".equals(k) || "volume_down".equals(k) || "mute".equals(k)) {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    if ("volume_up".equals(k)) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
                        new LauncherPrefs(ctx).setMuteState(false, -1);
                    } else if ("volume_down".equals(k)) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                    } else {
                        toggleMuteSafe(ctx, am, res);
                    }
                    res.put("dispatched", true);
                    res.put("method", "audio_manager");
                    DiagnosticLogger.log("DPAD", "Dispatched " + k + " via AudioManager");
                    return res;
                }
            }

            if ("home".equals(k)) {
                RemoteAccessibilityService svc = RemoteAccessibilityService.getInstance();
                if (svc != null) {
                    boolean ok = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
                    res.put("dispatched", ok);
                    res.put("method", "accessibility_home");
                    return res;
                }
                Intent home = new Intent(ctx, LauncherActivity.class);
                home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                ctx.startActivity(home);
                res.put("dispatched", true);
                res.put("method", "intent_home");
                return res;
            }

            if ("back".equals(k) || "recents".equals(k)) {
                RemoteAccessibilityService svc = RemoteAccessibilityService.getInstance();
                if (svc != null) {
                    int action = "back".equals(k)
                            ? AccessibilityService.GLOBAL_ACTION_BACK
                            : AccessibilityService.GLOBAL_ACTION_RECENTS;
                    boolean ok = svc.performGlobalAction(action);
                    res.put("dispatched", ok);
                    res.put("method", "accessibility_" + k);
                    return res;
                }
                if ("back".equals(k)) {
                    sendLocalKey(ctx, KeyEvent.KEYCODE_BACK);
                    res.put("dispatched", true);
                    res.put("method", "local_broadcast_accessibility_off");
                    res.put("warning", "Accessibility disabled — works inside AsserLauncher only");
                    return res;
                }
                res.put("dispatched", false);
                res.put("method", "accessibility_required");
                res.put("error", "Enable Asser Remote Keys in TV Accessibility settings");
                return res;
            }

            int keyCode = mapDpadKey(k);
            if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
                res.put("dispatched", false);
                res.put("method", "unknown");
                res.put("error", "Unknown key: " + k);
                return res;
            }
            sendLocalKey(ctx, keyCode);
            res.put("dispatched", true);
            res.put("method", RemoteAccessibilityService.isConnected()
                    ? "local_broadcast_active" : "local_broadcast_launcher_only");
            DiagnosticLogger.log("DPAD", "Key " + k + " dispatched");
            return res;
        } catch (Throwable t) {
            try {
                res.put("dispatched", false);
                res.put("method", "exception");
                res.put("error", t.getMessage());
            } catch (Throwable ignored) {}
            DiagnosticLogger.log("ERROR", "DPAD exception for " + k + ": " + t.getMessage());
            return res;
        }
    }

    /** KitKat-safe toggle mute storing/restoring STREAM_MUSIC volume in SharedPreferences. */
    private static void toggleMuteSafe(Context ctx, AudioManager am, JSONObject res) throws Exception {
        LauncherPrefs lp = new LauncherPrefs(ctx);
        int current = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean isMuted = lp.isMusicMuted() || current == 0;
        if (!isMuted) {
            lp.setMuteState(true, current);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI);
            res.put("muted", true);
            res.put("savedVolume", current);
        } else {
            int restore = lp.getSavedMusicVolume();
            if (restore <= 0) {
                restore = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 3);
            }
            am.setStreamVolume(AudioManager.STREAM_MUSIC, restore, AudioManager.FLAG_SHOW_UI);
            lp.setMuteState(false, -1);
            res.put("muted", false);
            res.put("restoredVolume", restore);
        }
    }

    private static void sendLocalKey(Context ctx, int keyCode) {
        Intent it = new Intent(ACTION_REMOTE_KEY);
        it.setPackage(ctx.getPackageName());
        it.putExtra(EXTRA_KEY_CODE, keyCode);
        ctx.sendBroadcast(it);
    }

    private static int mapDpadKey(String k) {
        if ("up".equals(k)) return KeyEvent.KEYCODE_DPAD_UP;
        if ("down".equals(k)) return KeyEvent.KEYCODE_DPAD_DOWN;
        if ("left".equals(k)) return KeyEvent.KEYCODE_DPAD_LEFT;
        if ("right".equals(k)) return KeyEvent.KEYCODE_DPAD_RIGHT;
        if ("ok".equals(k) || "enter".equals(k)) return KeyEvent.KEYCODE_DPAD_CENTER;
        if ("menu".equals(k)) return KeyEvent.KEYCODE_MENU;
        return KeyEvent.KEYCODE_UNKNOWN;
    }
}
