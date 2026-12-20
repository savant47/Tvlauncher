package com.asser.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Modular dialogs for Stock Launcher Freeze, App Management, Pairing Email,
 * GitHub App Store + F-Droid Classic Bootstrap, Self-Updater, and Diagnostics.
 */
public final class DialogsHelper {
    private DialogsHelper() {
    }

    public static void showAppMenu(
            final Activity act,
            final AppInfo app,
            final LauncherPrefs prefs,
            final I18n i18n,
            final Runnable onChanged) {
        boolean isPinned = prefs.isPinned(app.packageName);
        String[] options = new String[]{
                isPinned ? i18n.unpinApp() : i18n.pinApp(),
                i18n.hideApp(),
                i18n.appInfo(),
                i18n.uninstall(),
                i18n.freezePkg()
        };
        new AlertDialog.Builder(act)
                .setTitle(app.label + "\n" + app.packageName)
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        DiagnosticLogger.log("APP", "Menu choice=" + which + " pkg=" + app.packageName);
                        if (which == 0) {
                            prefs.togglePin(app.packageName);
                            onChanged.run();
                        } else if (which == 1) {
                            prefs.setHidden(app.packageName, true);
                            onChanged.run();
                        } else if (which == 2) {
                            try {
                                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + app.packageName));
                                act.startActivity(i);
                            } catch (Throwable t) {
                                Toast.makeText(act, t.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        } else if (which == 3) {
                            if (app.isSystem) {
                                Toast.makeText(act,
                                        i18n.isArabic()
                                                ? "هذا تطبيق نظام — استخدم خيار التجميد بأمان"
                                                : "System app — use Freeze/Disable safely",
                                        Toast.LENGTH_LONG).show();
                            } else {
                                try {
                                    Intent del = new Intent(Intent.ACTION_DELETE,
                                            Uri.parse("package:" + app.packageName));
                                    act.startActivity(del);
                                } catch (Throwable t) {
                                    Toast.makeText(act, t.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            }
                        } else if (which == 4) {
                            showSingleFreezeDialog(act, app.packageName, i18n);
                        }
                    }
                })
                .setNegativeButton(i18n.close(), null)
                .show();
    }

    public static void showStockFreezeDialog(final Activity act, final I18n i18n) {
        final List<String> detected = BackgroundBlockerAndCleaner.detectStockLaunchersAndBloat(act);
        final String ip = TokenUtil.getLocalIpv4();
        final boolean hasRoot = BackgroundBlockerAndCleaner.isRootAvailable();

        StringBuilder msg = new StringBuilder();
        msg.append(i18n.stockWarning()).append("\n\n");
        msg.append(i18n.isArabic() ? "الحزم المكتشفة:\n" : "Detected packages:\n");
        if (detected.isEmpty()) {
            msg.append("• (none)\n");
        } else {
            int max = Math.min(8, detected.size());
            for (int i = 0; i < max; i++) {
                msg.append("• ").append(detected.get(i)).append('\n');
            }
            String samplePkg = detected.get(0);
            msg.append("\nADB Wi-Fi:\n");
            msg.append(BackgroundBlockerAndCleaner.buildAdbFreezeCommand(ip, samplePkg));
        }
        msg.append("\n\nRoot (su): ").append(hasRoot ? "YES" : "NO");

        AlertDialog.Builder b = new AlertDialog.Builder(act)
                .setTitle(i18n.freezeStock())
                .setMessage(msg.toString())
                .setNegativeButton(i18n.close(), null);

        if (!detected.isEmpty()) {
            final String adbCmd = BackgroundBlockerAndCleaner.buildAdbFreezeCommand(ip, detected.get(0));
            b.setNeutralButton(i18n.copy() + " ADB", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    copyText(act, adbCmd, i18n);
                }
            });
            if (hasRoot) {
                b.setPositiveButton("Root Freeze", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String res = BackgroundBlockerAndCleaner.freezeWithRoot(detected.get(0));
                        Toast.makeText(act, res, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }
        b.show();
    }

    private static void showSingleFreezeDialog(final Activity act, final String pkg, final I18n i18n) {
        final String adb = BackgroundBlockerAndCleaner.buildAdbFreezeCommand(TokenUtil.getLocalIpv4(), pkg);
        final boolean hasRoot = BackgroundBlockerAndCleaner.isRootAvailable();
        AlertDialog.Builder b = new AlertDialog.Builder(act)
                .setTitle(i18n.freezePkg() + ": " + pkg)
                .setMessage(i18n.stockWarning() + "\n\nADB:\n" + adb)
                .setNeutralButton(i18n.copy() + " ADB", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { copyText(act, adb, i18n); }
                })
                .setNegativeButton(i18n.close(), null);
        if (hasRoot) {
            b.setPositiveButton("Root Freeze", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    Toast.makeText(act, BackgroundBlockerAndCleaner.freezeWithRoot(pkg), Toast.LENGTH_LONG).show();
                }
            });
        }
        b.show();
    }

    public static void showPairingDialog(
            final Activity act,
            final LauncherPrefs prefs,
            final I18n i18n,
            final Runnable onSaved) {
        final EditText input = new EditText(act);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setHint("name@example.com");
        input.setText(prefs.getPairingEmail());

        String ip = TokenUtil.getLocalIpv4();
        new AlertDialog.Builder(act)
                .setTitle(i18n.pairingInfo() + " (" + (ip.length() == 0 ? i18n.noIp() : ip + ":" + LanReceiverService.HTTP_PORT) + ")")
                .setMessage(i18n.pairingExplain())
                .setView(input)
                .setPositiveButton(i18n.save(), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String val = input.getText().toString().trim().toLowerCase();
                        prefs.setPairingEmail(val);
                        DiagnosticLogger.log("PAIR", "Saved pairing email len=" + val.length());
                        Toast.makeText(act,
                                i18n.isArabic() ? "تم حفظ بريد الربط بنجاح" : "Pairing email saved",
                                Toast.LENGTH_SHORT).show();
                        onSaved.run();
                    }
                })
                .setNegativeButton(i18n.close(), null)
                .show();
    }

    public static void showBootstrapDialog(
            final Activity act,
            final LauncherPrefs prefs,
            final I18n i18n,
            final ExecutorService exec) {
        new AlertDialog.Builder(act)
                .setTitle(i18n.bootstrapTitle())
                .setMessage(i18n.bootstrapMsg())
                .setPositiveButton(i18n.install() + " F-Droid", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        prefs.setFirstRunDone(true);
                        downloadAndInstall(act, exec, "https://f-droid.org/F-Droid.apk",
                                "F-Droid.apk", i18n);
                    }
                })
                .setNegativeButton(i18n.later(), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        prefs.setFirstRunDone(true);
                    }
                })
                .show();
    }

    public static void showStoreDialog(
            final Activity act,
            final I18n i18n,
            final ExecutorService exec) {
        Toast.makeText(act,
                i18n.isArabic() ? "جارٍ تحميل المتجر الخفيف..." : "Loading lightweight store...",
                Toast.LENGTH_SHORT).show();
        exec.execute(new Runnable() {
            @Override
            public void run() {
                final List<GitHubAppStore.StoreItem> items = GitHubAppStore.fetchCatalog();
                act.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        String[] labels = new String[items.size()];
                        for (int i = 0; i < items.size(); i++) {
                            GitHubAppStore.StoreItem it = items.get(i);
                            labels[i] = (it.essential ? "\u2605 " : "")
                                    + it.name + "  (" + it.sizeMb + " MB • API " + it.minSdk + "+)";
                        }
                        new AlertDialog.Builder(act)
                                .setTitle(i18n.appStore())
                                .setItems(labels, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int which) {
                                        GitHubAppStore.StoreItem sel = items.get(which);
                                        downloadAndInstall(act, exec, sel.apkUrl,
                                                sel.packageName + ".apk", i18n);
                                    }
                                })
                                .setNegativeButton(i18n.close(), null)
                                .show();
                    }
                });
            }
        });
    }

    public static void checkForUpdatesDialog(
            final Activity act,
            final I18n i18n,
            final ExecutorService exec) {
        Toast.makeText(act,
                i18n.isArabic() ? "جارٍ فحص التحديثات..." : "Checking GitHub Releases...",
                Toast.LENGTH_SHORT).show();
        exec.execute(new Runnable() {
            @Override
            public void run() {
                final GitHubAppStore.UpdateInfo info = GitHubAppStore.checkSelfUpdate();
                act.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (info.error.length() > 0) {
                            Toast.makeText(act, "Update check: " + info.error, Toast.LENGTH_LONG).show();
                        } else if (!info.available) {
                            Toast.makeText(act,
                                    (i18n.isArabic() ? "أنت على أحدث إصدار " : "Up to date ") + info.currentVersion,
                                    Toast.LENGTH_LONG).show();
                        } else {
                            new AlertDialog.Builder(act)
                                    .setTitle(i18n.checkUpdates() + ": " + info.latestTag)
                                    .setMessage((i18n.isArabic() ? "الإصدار الحالي: " : "Current: ") + info.currentVersion
                                            + "\n" + (i18n.isArabic() ? "هل تريد التحميل والتثبيت الآن؟" : "Download and install now?"))
                                    .setPositiveButton(i18n.install(), new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface d, int w) {
                                            downloadAndInstall(act, exec, info.downloadUrl,
                                                    "AsserLauncher-TV-update.apk", i18n);
                                        }
                                    })
                                    .setNegativeButton(i18n.later(), null)
                                    .show();
                        }
                    }
                });
            }
        });
    }

    public static void showDiagnosticsDialog(final Activity act, final I18n i18n) {
        final String text = DiagnosticLogger.dumpText();
        ScrollView sv = new ScrollView(act);
        TextView tv = new TextView(act);
        tv.setText(text.length() == 0 ? "(empty)" : text);
        tv.setTextSize(11);
        int pad = ThemeTokens.dp(act, 12);
        tv.setPadding(pad, pad, pad, pad);
        sv.addView(tv);

        new AlertDialog.Builder(act)
                .setTitle(i18n.diagnostics() + " (Heap: " + DiagnosticLogger.getHeapUsedMb() + " MB)")
                .setView(sv)
                .setPositiveButton(i18n.copy(), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { copyText(act, text, i18n); }
                })
                .setNeutralButton(i18n.clear(), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { DiagnosticLogger.clear(); }
                })
                .setNegativeButton(i18n.close(), null)
                .show();
    }

    private static void downloadAndInstall(
            final Activity act,
            ExecutorService exec,
            final String url,
            final String filename,
            final I18n i18n) {
        Toast.makeText(act,
                (i18n.isArabic() ? "بدء التحميل: " : "Downloading: ") + filename,
                Toast.LENGTH_SHORT).show();
        exec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final File f = GitHubAppStore.downloadApk(act, url, filename,
                            new GitHubAppStore.DownloadCallback() {
                                @Override
                                public void onProgress(int percent, int kbps) {
                                    DiagnosticLogger.log("STORE", "DL " + filename + " " + percent + "% (" + kbps + " KB/s)");
                                }
                            });
                    act.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            GitHubAppStore.installApk(act, f);
                        }
                    });
                } catch (final Throwable t) {
                    DiagnosticLogger.log("ERROR", "DL failed " + filename + ": " + t.getMessage());
                    act.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(act,
                                    (i18n.isArabic() ? "فشل التحميل — يمكنك الإرسال من تطبيق Asser Remote: "
                                            : "Download failed — push via Asser Remote: ") + t.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private static void copyText(Context ctx, String text, I18n i18n) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("AsserLauncher", text));
                Toast.makeText(ctx, i18n.copied(), Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable ignored) {}
    }
}
