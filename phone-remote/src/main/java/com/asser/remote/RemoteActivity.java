package com.asser.remote;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ultra-light standalone Phone Remote & Cast companion (Zero-GMS, pure Java, minSdk 21).
 * Features: Wi-Fi & Hotspot Auto-Discovery, D-Pad & Media Remote with explicit HTTP/403
 * error reporting, URL Cast + Share Sheet (ACTION_SEND), TV App Launcher, and LAN APK Pusher.
 */
public final class RemoteActivity extends Activity {
    private static final int REQ_PICK_APK = 401;
    private static final String PREFS = "asser_remote_prefs";

    private SharedPreferences prefs;
    private ExecutorService exec;
    private boolean ar = true;

    private EditText emailInput;
    private EditText ipInput;
    private EditText castInput;
    private TextView statusBadge;
    private TextView diagBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ar = "ar".equals(prefs.getString("lang", "ar"));
        exec = Executors.newCachedThreadPool();

        buildUi();
        handleIncomingShareIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingShareIntent(intent);
    }

    private void handleIncomingShareIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null && shared.trim().length() > 0) {
                castInput.setText(shared.trim());
                DiagnosticLogger.log("SHARE", "Received shared URL: " + shared.trim());
                Toast.makeText(this, ar ? "تم استلام رابط للبث — اضغط بث على الشاشة" : "Link received — tap Cast to TV",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0A0E17"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, dp(24), pad, dp(28));
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("Asser Remote");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(makeSmallBtn(ar ? "EN" : "AR", "#1E293B", new View.OnClickListener() {
            @Override public void onClick(View v) {
                ar = !ar;
                prefs.edit().putString("lang", ar ? "ar" : "en").apply();
                buildUi();
            }
        }));
        root.addView(header);

        statusBadge = new TextView(this);
        statusBadge.setText(ar ? "جاهز للربط — أدخل نفس بريد الربط الموجود في الشاشة" : "Ready — enter the same pairing email set on the TV");
        statusBadge.setTextColor(Color.parseColor("#94A3B8"));
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusBadge.setPadding(0, dp(4), 0, dp(10));
        root.addView(statusBadge);

        // 1. Account & Wi-Fi/Hotspot Link Card
        LinearLayout linkCard = makeCard();
        emailInput = makeInput(ar ? "بريد الربط (نفس البريد على الشاشة)" : "Pairing Email (same as TV)",
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, prefs.getString("email", ""));
        linkCard.addView(emailInput);

        ipInput = makeInput(ar ? "عنوان IP الشاشة (مثال 192.168.1.10)" : "TV IP Address (e.g. 192.168.1.10)",
                InputType.TYPE_CLASS_TEXT, prefs.getString("last_ip", ""));
        linkCard.addView(ipInput);

        LinearLayout linkBtns = new LinearLayout(this);
        linkBtns.setOrientation(LinearLayout.HORIZONTAL);
        linkBtns.addView(makeFlexBtn(ar ? "بحث تلقائي (Wi-Fi / Hotspot)" : "Auto Scan", "#2563EB",
                new View.OnClickListener() { @Override public void onClick(View v) { scanForTv(); } }));
        linkBtns.addView(makeFlexBtn(ar ? "فحص الاتصال" : "Ping TV", "#0F766E",
                new View.OnClickListener() { @Override public void onClick(View v) { pingTv(); } }));
        linkCard.addView(linkBtns);
        root.addView(linkCard);

        // 2. D-Pad & Media Remote Card
        LinearLayout dpadCard = makeCard();
        LinearLayout rowUp = new LinearLayout(this);
        rowUp.setGravity(Gravity.CENTER);
        rowUp.addView(makePadBtn("\u25B2", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("up"); } }));
        dpadCard.addView(rowUp);

        LinearLayout rowMid = new LinearLayout(this);
        rowMid.setGravity(Gravity.CENTER);
        rowMid.addView(makePadBtn("\u25C0", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("left"); } }));
        rowMid.addView(makePadBtn("OK", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("ok"); } }));
        rowMid.addView(makePadBtn("\u25B6", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("right"); } }));
        dpadCard.addView(rowMid);

        LinearLayout rowDn = new LinearLayout(this);
        rowDn.setGravity(Gravity.CENTER);
        rowDn.addView(makePadBtn("\u25BC", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("down"); } }));
        dpadCard.addView(rowDn);

        LinearLayout navRow = new LinearLayout(this);
        navRow.addView(makeFlexBtn(ar ? "رجوع" : "Back", "#1E293B", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("back"); } }));
        navRow.addView(makeFlexBtn(ar ? "الرئيسية" : "Home", "#1E293B", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("home"); } }));
        navRow.addView(makeFlexBtn(ar ? "القائمة" : "Menu", "#1E293B", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("menu"); } }));
        dpadCard.addView(navRow);

        LinearLayout volRow = new LinearLayout(this);
        volRow.addView(makeFlexBtn("VOL -", "#1E293B", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("volume_down"); } }));
        volRow.addView(makeFlexBtn("MUTE", "#334155", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("mute"); } }));
        volRow.addView(makeFlexBtn("VOL +", "#1E293B", new View.OnClickListener() { @Override public void onClick(View v) { sendKey("volume_up"); } }));
        dpadCard.addView(volRow);

        LinearLayout utilRow = new LinearLayout(this);
        utilRow.addView(makeFlexBtn(ar ? "الساعة العائمة" : "Toggle Clock", "#1D4ED8",
                new View.OnClickListener() { @Override public void onClick(View v) { toggleTvClock(); } }));
        utilRow.addView(makeFlexBtn(ar ? "تنظيف رام الشاشة" : "Clean TV RAM", "#047857",
                new View.OnClickListener() { @Override public void onClick(View v) { cleanTvRam(); } }));
        dpadCard.addView(utilRow);

        diagBadge = new TextView(this);
        diagBadge.setText(ar ? "حالة الأوامر: جاهز" : "Command status: Ready");
        diagBadge.setTextColor(Color.parseColor("#CBD5E1"));
        diagBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        diagBadge.setPadding(dp(4), dp(8), dp(4), 0);
        dpadCard.addView(diagBadge);
        root.addView(dpadCard);

        // 3. Quick Cast Card
        LinearLayout castCard = makeCard();
        castInput = makeInput(ar ? "رابط فيديو (.mp4 / .m3u8) أو موقع للبث" : "Video (.mp4 / .m3u8) or web URL",
                InputType.TYPE_TEXT_VARIATION_URI, "");
        castCard.addView(castInput);
        castCard.addView(makeFullBtn(ar ? "بث على الشاشة" : "Cast to TV", "#2563EB",
                new View.OnClickListener() { @Override public void onClick(View v) { castUrl(); } }));
        root.addView(castCard);

        // 4. Apps, Store Push & Local APK Push + Logs
        LinearLayout pushCard = makeCard();
        LinearLayout r1 = new LinearLayout(this);
        r1.addView(makeFlexBtn(ar ? "تطبيقات الشاشة" : "TV Apps", "#1E293B",
                new View.OnClickListener() { @Override public void onClick(View v) { showTvApps(); } }));
        r1.addView(makeFlexBtn(ar ? "إرسال من المتجر" : "Store Push", "#1D4ED8",
                new View.OnClickListener() { @Override public void onClick(View v) { showStorePush(); } }));
        pushCard.addView(r1);

        LinearLayout r2 = new LinearLayout(this);
        r2.addView(makeFlexBtn(ar ? "إرسال ملف APK" : "Push Local APK", "#334155",
                new View.OnClickListener() { @Override public void onClick(View v) { pickLocalApk(); } }));
        r2.addView(makeFlexBtn(ar ? "سجل الاتصال" : "Logs", "#334155",
                new View.OnClickListener() { @Override public void onClick(View v) { showLogs(); } }));
        pushCard.addView(r2);
        root.addView(pushCard);

        scroll.addView(root);
        setContentView(scroll);
    }

    private String saveAndGetEmailToken() {
        String email = emailInput.getText().toString().trim().toLowerCase();
        prefs.edit().putString("email", email).apply();
        return TokenUtil.sha256Email(email);
    }

    private String saveAndGetIp() {
        String ip = ipInput.getText().toString().trim();
        prefs.edit().putString("last_ip", ip).apply();
        return ip;
    }

    private void scanForTv() {
        final String token = saveAndGetEmailToken();
        if (token.length() == 0) {
            setStatus(ar ? "أدخل بريد الربط أولاً" : "Enter pairing email first", "#EF4444");
            return;
        }
        setStatus(ar ? "جارٍ البحث عبر Wi-Fi / Hotspot..." : "Scanning Wi-Fi / Hotspot...", "#F59E0B");
        exec.execute(new Runnable() {
            @Override
            public void run() {
                final List<TvDiscoveryClient.DiscoveredTv> list = TvDiscoveryClient.scan(token);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (list.isEmpty()) {
                            setStatus(ar ? "لم يتم العثور على الشاشة — أدخل IP يدوياً وتأكد من تطابق البريد"
                                    : "No TV found — enter IP manually and verify pairing email", "#EF4444");
                            return;
                        }
                        if (list.size() == 1) {
                            TvDiscoveryClient.DiscoveredTv tv = list.get(0);
                            ipInput.setText(tv.ip);
                            prefs.edit().putString("last_ip", tv.ip).apply();
                            setStatus("✓ " + tv.name + " • " + tv.ip + " • RAM: " + tv.freeRamMb + "MB", "#22C55E");
                        } else {
                            String[] names = new String[list.size()];
                            for (int i = 0; i < list.size(); i++) {
                                names[i] = list.get(i).name + " (" + list.get(i).ip + ")";
                            }
                            new AlertDialog.Builder(RemoteActivity.this)
                                    .setTitle(ar ? "اختر الشاشة" : "Select TV")
                                    .setItems(names, new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) {
                                            TvDiscoveryClient.DiscoveredTv tv = list.get(w);
                                            ipInput.setText(tv.ip);
                                            prefs.edit().putString("last_ip", tv.ip).apply();
                                            setStatus("✓ " + tv.name + " • " + tv.ip + " • RAM: " + tv.freeRamMb + "MB", "#22C55E");
                                        }
                                    }).show();
                        }
                    }
                });
            }
        });
    }

    private void pingTv() {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override
            public void run() {
                final TvApiClient.ApiResult r = TvApiClient.get(ip, "/status", token, 2500);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (r.ok && r.json != null) {
                            boolean acc = r.json.optBoolean("accessibilityEnabled", false);
                            setStatus("✓ " + r.json.optString("deviceName", "TV")
                                    + " • RAM: " + r.json.optInt("freeRamMb", 0) + "MB"
                                    + (acc ? " • Keys: Global" : " • Keys: Launcher Only"), "#22C55E");
                        } else {
                            setStatus("✗ " + r.error, "#EF4444");
                            DiagnosticLogger.log("PING", r.error);
                        }
                    }
                });
            }
        });
    }

    private void sendKey(final String key) {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("key", key);
                    final TvApiClient.ApiResult r = TvApiClient.post(ip, "/dpad", token, body, 2000);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (r.ok && r.json != null) {
                                String method = r.json.optString("method", "ok");
                                String warn = r.json.optString("warning", "");
                                diagBadge.setText("✓ " + key + " → " + method + (warn.length() > 0 ? " (" + warn + ")" : ""));
                                diagBadge.setTextColor(Color.parseColor(warn.length() > 0 ? "#F59E0B" : "#22C55E"));
                            } else {
                                diagBadge.setText("✗ " + key + " → " + r.error);
                                diagBadge.setTextColor(Color.parseColor("#EF4444"));
                                Toast.makeText(RemoteActivity.this, r.error, Toast.LENGTH_SHORT).show();
                                DiagnosticLogger.log("DPAD", key + " ERR: " + r.error);
                            }
                        }
                    });
                } catch (Throwable t) {
                    DiagnosticLogger.log("ERROR", t.getMessage());
                }
            }
        });
    }

    private void toggleTvClock() {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override public void run() {
                final TvApiClient.ApiResult r = TvApiClient.post(ip, "/clock", token, new JSONObject(), 2500);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(RemoteActivity.this,
                                r.ok ? ("Clock: " + (r.json != null && r.json.optBoolean("clockEnabled") ? "ON" : "OFF")) : r.error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void cleanTvRam() {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override public void run() {
                final TvApiClient.ApiResult r = TvApiClient.post(ip, "/clean-ram", token, new JSONObject(), 4000);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (r.ok && r.json != null) {
                            Toast.makeText(RemoteActivity.this,
                                    "RAM: " + r.json.optInt("freeBeforeMb") + " → " + r.json.optInt("freeAfterMb") + " MB",
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(RemoteActivity.this, r.error, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        });
    }

    private void castUrl() {
        final String url = castInput.getText().toString().trim();
        if (url.length() == 0) {
            Toast.makeText(this, ar ? "أدخل رابطاً أولاً" : "Enter a URL first", Toast.LENGTH_SHORT).show();
            return;
        }
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("url", url);
                    body.put("title", "Asser Cast");
                    body.put("mode", "auto");
                    final TvApiClient.ApiResult r = TvApiClient.post(ip, "/cast", token, body, 3000);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            Toast.makeText(RemoteActivity.this,
                                    r.ok ? (ar ? "تم إرسال البث للشاشة" : "Sent to TV") : r.error,
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Throwable ignored) {}
            }
        });
    }

    private void showTvApps() {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override public void run() {
                final TvApiClient.ApiResult r = TvApiClient.get(ip, "/apps", token, 3500);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!r.ok || r.json == null) {
                            Toast.makeText(RemoteActivity.this, r.error, Toast.LENGTH_LONG).show();
                            return;
                        }
                        JSONArray arr = r.json.optJSONArray("apps");
                        if (arr == null || arr.length() == 0) return;
                        final String[] labels = new String[arr.length()];
                        final String[] pkgs = new String[arr.length()];
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            labels[i] = o.optString("label");
                            pkgs[i] = o.optString("packageName");
                        }
                        new AlertDialog.Builder(RemoteActivity.this)
                                .setTitle(ar ? "تطبيقات الشاشة" : "TV Apps")
                                .setItems(labels, new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, final int w) {
                                        exec.execute(new Runnable() {
                                            @Override public void run() {
                                                try {
                                                    JSONObject b = new JSONObject();
                                                    b.put("packageName", pkgs[w]);
                                                    TvApiClient.post(ip, "/launch", token, b, 2500);
                                                } catch (Throwable ignored) {}
                                            }
                                        });
                                    }
                                }).setNegativeButton(ar ? "إغلاق" : "Close", null).show();
                    }
                });
            }
        });
    }

    private void showStorePush() {
        final String ip = saveAndGetIp();
        final String token = saveAndGetEmailToken();
        exec.execute(new Runnable() {
            @Override public void run() {
                final List<ApkPusher.StoreEntry> entries = ApkPusher.fetchStoreCatalog();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        String[] labels = new String[entries.size()];
                        for (int i = 0; i < entries.size(); i++) {
                            labels[i] = entries.get(i).name + " (" + entries.get(i).sizeMb + " MB)";
                        }
                        new AlertDialog.Builder(RemoteActivity.this)
                                .setTitle(ar ? "إرسال تطبيق للشاشة" : "Push App to TV")
                                .setItems(labels, new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        final ApkPusher.StoreEntry e = entries.get(w);
                                        setStatus((ar ? "جارٍ إرسال " : "Pushing ") + e.name + "...", "#F59E0B");
                                        exec.execute(new Runnable() {
                                            @Override public void run() {
                                                final String res = ApkPusher.pushFromUrl(ip, token, e.apkUrl, e.packageName + ".apk");
                                                runOnUiThread(new Runnable() {
                                                    @Override public void run() {
                                                        setStatus(e.name + ": " + res, res.startsWith("OK") ? "#22C55E" : "#EF4444");
                                                    }
                                                });
                                            }
                                        });
                                    }
                                }).setNegativeButton(ar ? "إغلاق" : "Close", null).show();
                    }
                });
            }
        });
    }

    private void pickLocalApk() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("application/vnd.android.package-archive");
        try {
            startActivityForResult(pick, REQ_PICK_APK);
        } catch (Throwable t) {
            Toast.makeText(this, t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_APK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String ip = saveAndGetIp();
            final String token = saveAndGetEmailToken();
            setStatus(ar ? "جارٍ إرسال ملف APK..." : "Pushing local APK...", "#F59E0B");
            exec.execute(new Runnable() {
                @Override public void run() {
                    final String res = ApkPusher.pushFromUri(RemoteActivity.this, ip, token, uri, "local_push.apk");
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            setStatus("APK Push: " + res, res.startsWith("OK") ? "#22C55E" : "#EF4444");
                        }
                    });
                }
            });
        }
    }

    private void showLogs() {
        String txt = DiagnosticLogger.dump();
        new AlertDialog.Builder(this)
                .setTitle(ar ? "سجل الاتصال" : "Connection Logs")
                .setMessage(txt.length() == 0 ? "(empty)" : txt)
                .setNeutralButton(ar ? "مسح" : "Clear", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { DiagnosticLogger.clear(); }
                })
                .setNegativeButton(ar ? "إغلاق" : "Close", null)
                .show();
    }

    private void setStatus(String text, String hexColor) {
        statusBadge.setText(text);
        statusBadge.setTextColor(Color.parseColor(hexColor));
    }

    private LinearLayout makeCard() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#141A26"));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), Color.parseColor("#2A3548"));
        ll.setBackground(bg);
        int p = dp(12);
        ll.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        ll.setLayoutParams(lp);
        return ll;
    }

    private EditText makeInput(String hint, int type, String val) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(val);
        et.setInputType(type);
        et.setSingleLine(true);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#64748B"));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        return et;
    }

    private Button makePadBtn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("OK".equals(text) ? "#2563EB" : "#1E293B"));
        bg.setCornerRadius(dp(14));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(74), dp(54));
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private Button makeFlexBtn(String text, String colorHex, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        lp.setMargins(dp(3), dp(4), dp(3), dp(4));
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private Button makeFullBtn(String text, String colorHex, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private Button makeSmallBtn(String text, String colorHex, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(48)));
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (exec != null) exec.shutdownNow();
        super.onDestroy();
    }
}
