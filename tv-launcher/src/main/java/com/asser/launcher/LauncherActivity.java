package com.asser.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * tvOS-inspired default TV Home Screen (Zero-GMS, pure Java, minSdk 19).
 * - Deep-midnight XML backdrop (0KB bitmap RAM) + frosted glass Top Bar / Top Shelf / 16:9 Grid
 * - Right-side safe padding so FloatingClockService never overlaps buttons
 * - Hides in-activity header clock whenever FloatingClockService is active (no duplicate clock)
 * - Deterministic visual LEFT/RIGHT/UP/DOWN traversal + custom res/anim/ transitions
 * - Auto-resumes FloatingClockService on resume after PackageInstaller
 */
public final class LauncherActivity extends Activity {
    private static final int GRID_COLS = 4;

    private LauncherPrefs prefs;
    private ThemeTokens theme;
    private I18n i18n;
    private IconCache gridIconCache;
    private IconCache dockIconCache;
    private AppGridAdapter gridAdapter;
    private ExecutorService bgExec;

    private FrameLayout rootFrame;
    private LinearLayout topBar;
    private LinearLayout dockRow;
    private RtlSafeGridView appGrid;
    private TextView ramBadge;
    private TextView ipBadge;
    private TextView clockBadge;
    private View connDot;
    private FrameLayout controlOverlay;
    private View firstTopBtn;

    private BroadcastReceiver remoteKeyReceiver;
    private BroadcastReceiver openCcReceiver;
    private BroadcastReceiver timeTickReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new LauncherPrefs(this);
        theme = ThemeTokens.of(prefs.isDarkTheme());
        i18n = new I18n(prefs.isArabic());
        bgExec = Executors.newFixedThreadPool(2);
        gridIconCache = new IconCache(this, 48);
        dockIconCache = new IconCache(this, 44);

        buildUi();
        startBackgroundServices();
        loadInstalledApps();
        registerReceivers();

        if (!prefs.isFirstRunDone()) {
            DialogsHelper.showBootstrapDialog(this, prefs, i18n, bgExec);
        }
    }

    private void buildUi() {
        rootFrame = new FrameLayout(this);
        if (theme.dark) rootFrame.setBackgroundResource(R.drawable.bg_tv_backdrop);
        else rootFrame.setBackgroundColor(theme.bgScreen);

        if (Build.VERSION.SDK_INT >= 17) {
            rootFrame.setLayoutDirection(i18n.isArabic()
                    ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        }

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        int padH = ThemeTokens.dp(this, 24);
        int padV = ThemeTokens.dp(this, 16);
        mainCol.setPadding(padH, padV, padH, padV);

        topBar = buildTopBar();
        mainCol.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView dockLbl = new TextView(this);
        dockLbl.setText(i18n.dockTitle());
        dockLbl.setTextColor(theme.textSecondary);
        dockLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = ThemeTokens.dp(this, 12);
        dlp.bottomMargin = ThemeTokens.dp(this, 6);
        mainCol.addView(dockLbl, dlp);

        HorizontalScrollView dockScroll = new HorizontalScrollView(this);
        dockScroll.setHorizontalScrollBarEnabled(false);
        dockScroll.setBackground(theme.roundedRect(
                theme.bgDock, theme.strokeSubtle,
                ThemeTokens.dp(this, 18), Math.max(1, ThemeTokens.dp(this, 1))));
        int dockPad = ThemeTokens.dp(this, 10);
        dockScroll.setPadding(dockPad, dockPad, dockPad, dockPad);
        dockRow = new LinearLayout(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        dockRow.setGravity(Gravity.CENTER_VERTICAL);
        dockScroll.addView(dockRow);
        mainCol.addView(dockScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView gridLbl = new TextView(this);
        gridLbl.setText(i18n.allAppsTitle());
        gridLbl.setTextColor(theme.textSecondary);
        gridLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = ThemeTokens.dp(this, 12);
        glp.bottomMargin = ThemeTokens.dp(this, 6);
        mainCol.addView(gridLbl, glp);

        appGrid = new RtlSafeGridView(this);
        appGrid.setNumColumns(GRID_COLS);
        int gap = ThemeTokens.dp(this, 12);
        appGrid.setHorizontalSpacing(gap);
        appGrid.setVerticalSpacing(gap);
        appGrid.setSelector(android.R.color.transparent);
        appGrid.setDrawSelectorOnTop(false);
        gridAdapter = new AppGridAdapter(this, gridIconCache, theme);
        appGrid.setAdapter(gridAdapter);

        appGrid.setOnEscapeUpListener(new RtlSafeGridView.OnEscapeUpListener() {
            @Override public void onEscapeUp() {
                if (dockRow.getChildCount() > 0 && dockRow.getChildAt(0).isFocusable()) {
                    dockRow.getChildAt(0).requestFocus();
                } else if (firstTopBtn != null) {
                    firstTopBtn.requestFocus();
                }
            }
        });
        appGrid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { gridAdapter.setSelectedPosition(pos); }
            @Override public void onNothingSelected(AdapterView<?> p) { gridAdapter.setSelectedPosition(-1); }
        });
        appGrid.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) { gridAdapter.notifyDataSetChanged(); }
        });
        appGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { launchApp(gridAdapter.getItem(pos)); }
        });
        appGrid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                DialogsHelper.showAppMenu(LauncherActivity.this, gridAdapter.getItem(pos), prefs, i18n,
                        new Runnable() { @Override public void run() { loadInstalledApps(); } });
                return true;
            }
        });

        mainCol.addView(appGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        rootFrame.addView(mainCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(rootFrame);
        refreshStatusBadges();
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(theme.roundedRect(
                theme.bgTopBar, theme.strokeSubtle,
                ThemeTokens.dp(this, 16), Math.max(1, ThemeTokens.dp(this, 1))));
        int ph = ThemeTokens.dp(this, 14);
        int pv = ThemeTokens.dp(this, 8);
        // Reserve explicit right-side safe margin so top-right FloatingClockService NEVER overlaps buttons
        int rightReserve = prefs.isClockEnabled() ? ThemeTokens.dp(this, 150) : ph;
        bar.setPadding(ph, pv, rightReserve, pv);

        TextView title = new TextView(this);
        title.setText(i18n.appTitle());
        title.setTextColor(theme.textPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        bar.addView(title);

        connDot = new View(this);
        int d = ThemeTokens.dp(this, 8);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(d, d);
        dotLp.setMargins(ThemeTokens.dp(this, 8), 0, ThemeTokens.dp(this, 8), 0);
        bar.addView(connDot, dotLp);

        ramBadge = new TextView(this);
        ramBadge.setTextColor(theme.textSecondary);
        ramBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        bar.addView(ramBadge);

        ipBadge = new TextView(this);
        ipBadge.setTextColor(theme.textSecondary);
        ipBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ipLp.setMargins(ThemeTokens.dp(this, 8), 0, ThemeTokens.dp(this, 8), 0);
        bar.addView(ipBadge, ipLp);

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        firstTopBtn = makeTopPill(i18n.appStore(), new View.OnClickListener() {
            @Override public void onClick(View v) { DialogsHelper.showStoreDialog(LauncherActivity.this, i18n, bgExec); }
        });
        bar.addView(firstTopBtn);
        bar.addView(makeTopPill(i18n.cleanRam(), new View.OnClickListener() {
            @Override public void onClick(View v) { runRamClean(); }
        }));
        bar.addView(makeTopPill(i18n.inputsShort(), new View.OnClickListener() {
            @Override public void onClick(View v) { SourceInputHelper.openInputs(LauncherActivity.this, i18n); }
        }));
        bar.addView(makeTopPill(i18n.controlCenter(), new View.OnClickListener() {
            @Override public void onClick(View v) { toggleControlCenter(); }
        }));

        clockBadge = new TextView(this);
        clockBadge.setTextColor(theme.textPrimary);
        clockBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        clockBadge.setTypeface(Typeface.create("sans-serif-light", Typeface.BOLD));
        LinearLayout.LayoutParams clkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clkLp.setMargins(ThemeTokens.dp(this, 8), 0, ThemeTokens.dp(this, 4), 0);
        bar.addView(clockBadge, clkLp);
        return bar;
    }

    private TextView makeTopPill(String text, View.OnClickListener click) {
        final TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(theme.textPrimary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(theme.focusablePill(this));
        int ph = ThemeTokens.dp(this, 12);
        int pv = ThemeTokens.dp(this, 7);
        tv.setPadding(ph, pv, ph, pv);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(ThemeTokens.dp(this, 4), 0, ThemeTokens.dp(this, 4), 0);
        tv.setLayoutParams(lp);
        tv.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                float s = hasFocus ? 1.05f : 1.0f;
                v.animate().scaleX(s).scaleY(s).setDuration(100).start();
            }
        });
        tv.setOnClickListener(click);
        return tv;
    }

    private void startBackgroundServices() {
        if (prefs.isClockEnabled()) {
            try { startService(new Intent(this, FloatingClockService.class)); } catch (Throwable ignored) {}
        }
        if (prefs.isLanEnabled()) {
            try { startService(new Intent(this, LanReceiverService.class)); } catch (Throwable ignored) {}
        }
    }

    private void loadInstalledApps() {
        bgExec.execute(new Runnable() {
            @Override public void run() {
                PackageManager pm = getPackageManager();
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
                List<String> pinnedOrder = prefs.getPinnedPackages();
                Set<String> hidden = prefs.getHiddenPackages();
                String self = getPackageName();
                final List<AppInfo> pinned = new ArrayList<AppInfo>();
                final List<AppInfo> all = new ArrayList<AppInfo>();
                if (resolved != null) {
                    for (int i = 0; i < resolved.size(); i++) {
                        ResolveInfo ri = resolved.get(i);
                        String pkg = ri.activityInfo.packageName;
                        if (pkg.equals(self) || hidden.contains(pkg)) continue;
                        String label = ri.loadLabel(pm).toString();
                        boolean isSys = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                        boolean isPin = pinnedOrder.contains(pkg);
                        AppInfo info = new AppInfo(label, pkg, isSys, isPin);
                        all.add(info);
                        if (isPin) pinned.add(info);
                    }
                }
                Collections.sort(all, new Comparator<AppInfo>() {
                    @Override public int compare(AppInfo a, AppInfo b) {
                        if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        gridAdapter.setItems(all);
                        DockAdapter.populateDock(LauncherActivity.this, dockRow, pinned,
                                dockIconCache, theme, i18n, new DockAdapter.DockItemListener() {
                                    @Override public void onDockClick(AppInfo app) { launchApp(app); }
                                    @Override public void onDockLongClick(AppInfo app) {
                                        DialogsHelper.showAppMenu(LauncherActivity.this, app, prefs, i18n,
                                                new Runnable() { @Override public void run() { loadInstalledApps(); } });
                                    }
                                });
                    }
                });
            }
        });
    }

    private void launchApp(AppInfo app) {
        if (app == null) return;
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(app.packageName);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
                overridePendingTransition(R.anim.app_open_enter, R.anim.app_open_exit);
                DiagnosticLogger.log("CLICK", "Launch " + app.packageName);
            }
        } catch (Throwable t) {
            Toast.makeText(this, t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void runRamClean() {
        bgExec.execute(new Runnable() {
            @Override public void run() {
                final BackgroundBlockerAndCleaner.CleanResult r =
                        BackgroundBlockerAndCleaner.cleanNow(LauncherActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        refreshStatusBadges();
                        String msg = i18n.isArabic()
                                ? "تم تنظيف " + r.killedCount + " • الرام: " + r.freeBeforeMb + " ← " + r.freeAfterMb + " / " + r.totalMb + " MB"
                                : "Cleaned " + r.killedCount + " • RAM: " + r.freeBeforeMb + " -> " + r.freeAfterMb + " / " + r.totalMb + " MB";
                        Toast.makeText(LauncherActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void refreshStatusBadges() {
        int freeMb = BackgroundBlockerAndCleaner.getFreeRamMb(this);
        int totalMb = BackgroundBlockerAndCleaner.getTotalRamMb(this);
        String ip = TokenUtil.getLocalIpv4();
        ramBadge.setText("RAM: " + freeMb + "/" + totalMb + "MB");
        ipBadge.setText(ip.length() == 0 ? i18n.noIp() : ip);
        int dotColor = LanReceiverService.hasRecentClient()
                ? theme.statusGreen : (LanReceiverService.isRunning() ? theme.statusAmber : theme.statusRed);
        connDot.setBackground(theme.roundedRect(dotColor, Color.TRANSPARENT, ThemeTokens.dp(this, 4), 0));

        // Hide duplicate in-activity clock whenever FloatingClockService is active
        boolean floatActive = FloatingClockService.isRunning();
        clockBadge.setVisibility(floatActive ? View.GONE : View.VISIBLE);
        if (!floatActive) {
            String pat = prefs.isClock24h() ? "HH:mm" : "hh:mm";
            clockBadge.setText(new SimpleDateFormat(pat, Locale.US).format(new Date()));
        }
        int ph = ThemeTokens.dp(this, 14);
        int pv = ThemeTokens.dp(this, 8);
        int rightReserve = (floatActive || prefs.isClockEnabled()) ? ThemeTokens.dp(this, 150) : ph;
        topBar.setPadding(ph, pv, rightReserve, pv);
    }

    private void openControlCenter() {
        if (controlOverlay != null) return;
        controlOverlay = ControlCenterOverlay.build(this, prefs, theme, i18n,
                BackgroundBlockerAndCleaner.getFreeRamMb(this),
                BackgroundBlockerAndCleaner.getTotalRamMb(this),
                TokenUtil.getLocalIpv4(),
                new ControlCenterOverlay.Actions() {
                    @Override public void onDismiss() { toggleControlCenter(); }
                    @Override public void onOpenInputs() { toggleControlCenter(); SourceInputHelper.openInputs(LauncherActivity.this, i18n); }
                    @Override public void onCleanRam() { runRamClean(); }
                    @Override public void onToggleClock() {
                        boolean next = !prefs.isClockEnabled();
                        prefs.setClockEnabled(next);
                        Intent svc = new Intent(LauncherActivity.this, FloatingClockService.class);
                        if (next) startService(svc); else stopService(svc);
                        toggleControlCenter();
                        refreshStatusBadges();
                        openControlCenter();
                    }
                    @Override public void onToggleClockFormat() {
                        prefs.setClock24h(!prefs.isClock24h());
                        if (prefs.isClockEnabled()) startService(new Intent(LauncherActivity.this, FloatingClockService.class));
                        toggleControlCenter();
                        refreshStatusBadges();
                        openControlCenter();
                    }
                    @Override public void onCycleClockLayer() {
                        prefs.cycleClockOverlayLayer();
                        if (prefs.isClockEnabled()) startService(new Intent(LauncherActivity.this, FloatingClockService.class));
                        toggleControlCenter();
                        openControlCenter();
                    }
                    @Override public void onSleepNow() {
                        toggleControlCenter();
                        SleepAdminReceiver.lockNow(LauncherActivity.this, i18n);
                    }
                    @Override public void onSleepTimer() {
                        new android.app.AlertDialog.Builder(LauncherActivity.this)
                                .setTitle(i18n.sleepTimer())
                                .setItems(new String[]{"15 min", "30 min", "60 min", "Cancel"},
                                        new android.content.DialogInterface.OnClickListener() {
                                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                                int[] mins = new int[]{15, 30, 60, 0};
                                                SleepAdminReceiver.scheduleSleep(LauncherActivity.this, mins[w], i18n);
                                            }
                                        }).show();
                    }
                    @Override public void onOpenOverlaySettings() {
                        try {
                            Intent i = Build.VERSION.SDK_INT >= 23
                                    ? new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))
                                    : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Throwable t) { Toast.makeText(LauncherActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
                    }
                    @Override public void onToggleLanguage() {
                        prefs.setLang(prefs.isArabic() ? "en" : "ar");
                        i18n = new I18n(prefs.isArabic());
                        controlOverlay = null;
                        buildUi();
                        loadInstalledApps();
                    }
                    @Override public void onToggleTheme() {
                        prefs.setThemeMode(prefs.isDarkTheme() ? "light" : "dark");
                        theme = ThemeTokens.of(prefs.isDarkTheme());
                        controlOverlay = null;
                        buildUi();
                        loadInstalledApps();
                    }
                    @Override public void onOpenPairing() {
                        DialogsHelper.showPairingDialog(LauncherActivity.this, prefs, i18n,
                                new Runnable() { @Override public void run() { refreshStatusBadges(); } });
                    }
                    @Override public void onOpenAccessibility() {
                        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                        catch (Throwable t) { Toast.makeText(LauncherActivity.this, t.getMessage(), Toast.LENGTH_SHORT).show(); }
                    }
                    @Override public void onOpenStore() { DialogsHelper.showStoreDialog(LauncherActivity.this, i18n, bgExec); }
                    @Override public void onCheckUpdates() { DialogsHelper.checkForUpdatesDialog(LauncherActivity.this, i18n, bgExec); }
                    @Override public void onOpenFreezeManager() { DialogsHelper.showStockFreezeDialog(LauncherActivity.this, i18n); }
                    @Override public void onOpenDiagnostics() { DialogsHelper.showDiagnosticsDialog(LauncherActivity.this, i18n); }
                    @Override public void onRestoreHidden() {
                        for (String p : prefs.getHiddenPackages()) prefs.setHidden(p, false);
                        loadInstalledApps();
                        Toast.makeText(LauncherActivity.this, i18n.showHidden(), Toast.LENGTH_SHORT).show();
                    }
                });
        rootFrame.addView(controlOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void toggleControlCenter() {
        if (controlOverlay != null) {
            rootFrame.removeView(controlOverlay);
            controlOverlay = null;
        } else {
            openControlCenter();
        }
    }

    private void registerReceivers() {
        remoteKeyReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                int code = intent.getIntExtra(RemoteKeyDispatcher.EXTRA_KEY_CODE, KeyEvent.KEYCODE_UNKNOWN);
                if (code != KeyEvent.KEYCODE_UNKNOWN) {
                    dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
                    dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
                }
            }
        };
        registerReceiver(remoteKeyReceiver, new IntentFilter(RemoteKeyDispatcher.ACTION_REMOTE_KEY));

        openCcReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) { openControlCenter(); }
        };
        registerReceiver(openCcReceiver, new IntentFilter(RemoteKeyDispatcher.ACTION_OPEN_CONTROL_CENTER));

        timeTickReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) { refreshStatusBadges(); }
        };
        registerReceiver(timeTickReceiver, new IntentFilter(Intent.ACTION_TIME_TICK));
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (controlOverlay == null && appGrid != null && appGrid.hasFocus()
                    && appGrid.getSelectedItemPosition() >= 0) {
                AppInfo info = gridAdapter.getItem(appGrid.getSelectedItemPosition());
                DialogsHelper.showAppMenu(this, info, prefs, i18n,
                        new Runnable() { @Override public void run() { loadInstalledApps(); } });
            } else {
                toggleControlCenter();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK && controlOverlay != null) {
            toggleControlCenter();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        overridePendingTransition(R.anim.home_hold, R.anim.app_open_exit);
        FloatingClockService.resumeAfterInstaller(this);
        refreshStatusBadges();
        bgExec.execute(new Runnable() {
            @Override public void run() { BackgroundBlockerAndCleaner.cleanNow(LauncherActivity.this); }
        });
        loadInstalledApps();
    }

    @Override
    protected void onDestroy() {
        try { if (remoteKeyReceiver != null) unregisterReceiver(remoteKeyReceiver); } catch (Throwable ignored) {}
        try { if (openCcReceiver != null) unregisterReceiver(openCcReceiver); } catch (Throwable ignored) {}
        try { if (timeTickReceiver != null) unregisterReceiver(timeTickReceiver); } catch (Throwable ignored) {}
        if (gridIconCache != null) gridIconCache.evictAll();
        if (dockIconCache != null) dockIconCache.evictAll();
        if (bgExec != null) bgExec.shutdownNow();
        super.onDestroy();
    }
}
