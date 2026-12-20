package com.example

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PreviewApp(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val pkg: String,
    val icon: ImageVector,
    val accent: Color,
    val isSystem: Boolean = false
)

private val BgDark = Color(0xFF0A0E17)
private val SurfaceDockDark = Color(0xCC151D2E)
private val CardDark = Color(0xFF1A2233)
private val StrokeDark = Color(0x2EFFFFFF)
private val AccentBlue = Color(0xFF3B82F6)
private val StatusGreen = Color(0xFF22C55E)
private val StatusAmber = Color(0xFFF59E0B)
private val TextPrimaryDark = Color(0xFFF8FAFC)
private val TextMutedDark = Color(0xFF94A3B8)

private val BgLight = Color(0xFFE8EEF5)
private val SurfaceDockLight = Color(0xE6FFFFFF)
private val CardLight = Color(0xFFFFFFFF)
private val StrokeLight = Color(0x260F172A)
private val TextPrimaryLight = Color(0xFF0F172A)
private val TextMutedLight = Color(0xFF475569)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AsserLauncherPreview()
        }
    }
}

@Composable
fun AsserLauncherPreview() {
    val ctx = LocalContext.current
    var arabic by remember { mutableStateOf(true) }
    var dark by remember { mutableStateOf(true) }
    var clockEnabled by remember { mutableStateOf(true) }
    var clock24h by remember { mutableStateOf(false) }
    var showControlCenter by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    var pairingEmail by remember { mutableStateOf("Savant47@gmail.com") }
    var castUrl by remember { mutableStateOf("") }
    var freeRamMb by remember { mutableIntStateOf(queryFreeRamMb(ctx)) }
    val logs = remember {
        mutableStateListOf(
            "09:42:01 [BOOT] AsserLauncher started (API 19 compatible core)",
            "09:42:02 [CLOCK] Top-right overlay clock active",
            "09:42:02 [LAN] UDP:47991 HTTP:47992 listening",
            "09:42:03 [NAV] RTL-safe visual D-pad engine enabled"
        )
    }
    val pinned = remember { mutableStateListOf("fdroid", "smarttube", "inputs", "files") }
    val apps = remember {
        listOf(
            PreviewApp("fdroid", "F-Droid Classic", "F-Droid Classic", "org.fdroid.fdroid", Icons.Default.Storefront, Color(0xFF1976D2)),
            PreviewApp("smarttube", "SmartTube", "SmartTube", "com.teamsmart.videomanager.tv", Icons.Default.PlayArrow, Color(0xFFDC2626)),
            PreviewApp("inputs", "المداخل (TV)", "TV Inputs", "com.cvte.tv.provision", Icons.Default.Input, Color(0xFF0F766E), true),
            PreviewApp("files", "مدير الملفات", "File Manager", "com.amaze.filemanager", Icons.Default.Folder, Color(0xFFD97706)),
            PreviewApp("cast", "مشغل البث", "Cast Player", "com.asser.launcher.cast", Icons.Default.Cast, Color(0xFF6366F1)),
            PreviewApp("settings", "إعدادات النظام", "System Settings", "com.android.settings", Icons.Default.Settings, Color(0xFF475569), true),
            PreviewApp("remote", "Asser Remote", "Asser Remote", "com.asser.remote", Icons.Default.PhoneAndroid, Color(0xFF2563EB)),
            PreviewApp("tv", "قنوات التلفاز", "Live TV", "com.mstar.tv.tvplayer.ui", Icons.Default.Tv, Color(0xFF0891B2), true)
        )
    }

    val bg = if (dark) BgDark else BgLight
    val dockBg = if (dark) SurfaceDockDark else SurfaceDockLight
    val cardBg = if (dark) CardDark else CardLight
    val stroke = if (dark) StrokeDark else StrokeLight
    val textMain = if (dark) TextPrimaryDark else TextPrimaryLight
    val textSub = if (dark) TextMutedDark else TextMutedLight
    val dir = if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val clockStr = remember(clock24h) {
        SimpleDateFormat(if (clock24h) "HH:mm" else "hh:mm a", Locale.US).format(Date())
    }

    fun addLog(tag: String, msg: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logs.add(0, "$ts [$tag] $msg")
    }

    BackHandler(enabled = showControlCenter || activeDialog != null) {
        if (activeDialog != null) activeDialog = null
        else if (showControlCenter) showControlCenter = false
    }

    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Scaffold(containerColor = bg) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Slim tvOS Top Bar
                    Surface(
                        color = dockBg,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, stroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.mipmap.ic_launcher),
                                contentDescription = "AsserLauncher logo",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "AsserLauncher",
                                        color = textMain,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(StatusGreen)
                                    )
                                }
                                Text(
                                    "RAM: $freeRamMb MB • KitKat 4.4.4 Core",
                                    color = textSub,
                                    fontSize = 11.sp
                                )
                            }
                            TopPillButton(
                                text = if (arabic) "لوحة التحكم" else "Control",
                                color = AccentBlue,
                                textColor = Color.White,
                                tag = "control_center_button"
                            ) {
                                showControlCenter = true
                                addLog("UI", "Opened Control Center")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Quick action chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ActionChip(Icons.Default.Storefront, if (arabic) "المتجر الخفيف" else "Store", cardBg, textMain, stroke, "store_chip") {
                                activeDialog = "store"
                            }
                        }
                        item {
                            ActionChip(Icons.Default.CleaningServices, if (arabic) "تنظيف الرام" else "Clean RAM", cardBg, textMain, stroke, "ram_chip") {
                                freeRamMb = queryFreeRamMb(ctx) + 18
                                addLog("RAM", "Cleaned background apps -> $freeRamMb MB free")
                                Toast.makeText(ctx, if (arabic) "تم تنظيف الرام ($freeRamMb MB متاح)" else "RAM cleaned ($freeRamMb MB free)", Toast.LENGTH_SHORT).show()
                            }
                        }
                        item {
                            ActionChip(Icons.Default.Input, if (arabic) "المداخل" else "Inputs", cardBg, textMain, stroke, "inputs_chip") {
                                activeDialog = "inputs"
                            }
                        }
                        item {
                            ActionChip(Icons.Default.PhoneAndroid, if (arabic) "ريموت الهاتف" else "Phone Remote", cardBg, textMain, stroke, "remote_chip") {
                                activeDialog = "remote"
                            }
                        }
                        item {
                            ActionChip(Icons.Default.Language, if (arabic) "English" else "العربية", cardBg, textMain, stroke, "lang_chip") {
                                arabic = !arabic
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // tvOS Dock Row
                    Text(
                        if (arabic) "المفضلة (Dock)" else "Favorites Dock",
                        color = textSub,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = dockBg,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, stroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(apps.filter { pinned.contains(it.id) }) { app ->
                                DockTile(app, arabic, cardBg, textMain, stroke) {
                                    if (app.id == "inputs") activeDialog = "inputs"
                                    else if (app.id == "remote") activeDialog = "remote"
                                    else if (app.id == "fdroid") activeDialog = "store"
                                    else {
                                        addLog("CLICK", "Launch ${app.pkg}")
                                        Toast.makeText(ctx, "${if (arabic) app.labelAr else app.labelEn} (${app.pkg})", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // App Grid
                    Text(
                        if (arabic) "التطبيقات (اضغط لتثبيت/فتح)" else "All Apps (Tap to launch/pin)",
                        color = textSub,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(apps) { app ->
                            val isPinned = pinned.contains(app.id)
                            Surface(
                                color = cardBg,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, if (isPinned) AccentBlue else stroke),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_card_${app.id}")
                                    .clickable {
                                        if (pinned.contains(app.id)) pinned.remove(app.id) else pinned.add(app.id)
                                        addLog("DOCK", "${if (isPinned) "Unpinned" else "Pinned"} ${app.pkg}")
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(app.accent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(app.icon, contentDescription = app.labelEn, tint = app.accent, modifier = Modifier.size(26.dp))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        if (arabic) app.labelAr else app.labelEn,
                                        color = textMain,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        if (isPinned) (if (arabic) "مثبت ★" else "Pinned ★") else (if (arabic) "إضافة للـDock" else "Tap to pin"),
                                        color = if (isPinned) AccentBlue else textSub,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Permanent Top-Right Floating Clock Overlay Pill Preview
                if (clockEnabled) {
                    Surface(
                        color = Color(0xD80A0E17),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 12.dp)
                    ) {
                        Text(
                            clockStr,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Control Center Slide-Over
                if (showControlCenter) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99000000))
                            .clickable { showControlCenter = false }
                    ) {
                        Surface(
                            color = if (dark) Color(0xF5101624) else Color(0xF5FFFFFF),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, stroke),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(16.dp)
                                .width(310.dp)
                                .clickable(enabled = false) {}
                        ) {
                            LazyColumn(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(clockStr, color = textMain, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { showControlCenter = false }) {
                                            Icon(Icons.Default.Close, contentDescription = "Close", tint = textMain)
                                        }
                                    }
                                    Text(
                                        if (arabic) "بريد الربط: $pairingEmail" else "Pairing: $pairingEmail",
                                        color = textSub,
                                        fontSize = 11.sp
                                    )
                                }
                                item { ControlTile(Icons.Default.Schedule, if (clockEnabled) (if (arabic) "الساعة العائمة: تعمل" else "Floating Clock: ON") else (if (arabic) "الساعة العائمة: متوقفة" else "Floating Clock: OFF"), cardBg, textMain, clockEnabled) { clockEnabled = !clockEnabled } }
                                item { ControlTile(Icons.Default.Schedule, if (arabic) "تنسيق 24 ساعة: ${if (clock24h) "نعم" else "لا"}" else "24h Format: ${if (clock24h) "ON" else "OFF"}", cardBg, textMain, clock24h) { clock24h = !clock24h } }
                                item { ControlTile(Icons.Default.Language, if (arabic) "تبديل إلى English (LTR)" else "Switch to العربية (RTL)", cardBg, textMain, false) { arabic = !arabic } }
                                item { ControlTile(Icons.Default.Apps, if (dark) (if (arabic) "الوضع الفاتح" else "Light Mode") else (if (arabic) "الوضع الداكن" else "Dark Mode"), cardBg, textMain, false) { dark = !dark } }
                                item { ControlTile(Icons.Default.PhoneAndroid, if (arabic) "إعداد بريد ربط الهاتف" else "Phone Pairing Email", cardBg, textMain, true) { activeDialog = "pairing" } }
                                item { ControlTile(Icons.Default.Lock, if (arabic) "حجب وتجميد اللانشر الأصلي" else "Freeze Stock Launcher", cardBg, textMain, false) { activeDialog = "freeze" } }
                                item { ControlTile(Icons.Default.Update, if (arabic) "تحديث اللانشر (GitHub)" else "Check GitHub Updates", cardBg, textMain, false) { addLog("UPDATER", "Checked savant47/asser-launcher v1.0.1"); Toast.makeText(ctx, "AsserLauncher v1.0.1 (latest)", Toast.LENGTH_SHORT).show() } }
                                item { ControlTile(Icons.Default.Terminal, if (arabic) "السجل التشخيصي" else "Diagnostic Logs", cardBg, textMain, false) { activeDialog = "logs" } }
                            }
                        }
                    }
                }

                // Interactive Dialogs
                when (activeDialog) {
                    "inputs" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text(if (arabic) "مداخل التلفاز (Source)" else "TV Inputs (Source)") },
                        text = { Text(if (arabic) "يدعم CVTE_MSD338 / MStar / Android TV:\n• ATV\n• AV 1 / AV 2\n• HDMI 1 / HDMI 2\n(في حال لم يفتح المدخل تلقائياً، استخدم زر SOURCE في ريموت JAC)." else "Supports CVTE_MSD338 / MStar / Android TV inputs:\n• ATV, AV 1, AV 2, HDMI 1, HDMI 2\n(Fallback: physical SOURCE key on JAC remote).") },
                        confirmButton = { TextButton(onClick = { activeDialog = null }) { Text("OK") } }
                    )
                    "store" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text(if (arabic) "المتجر الخفيف (TLS 1.2)" else "Lightweight Store (TLS 1.2)") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("★ F-Droid Classic (KitKat 4.4+, 11.4 MB)")
                                Text("• SmartTube armeabi-v7a (16.5 MB)")
                                Text("• Amaze File Manager (7.8 MB)")
                                Text("• AsserLauncher TV v1.0.1 (0.4 MB)")
                            }
                        },
                        confirmButton = { TextButton(onClick = { addLog("STORE", "Bootstrap F-Droid Classic queued"); activeDialog = null }) { Text(if (arabic) "تثبيت F-Droid" else "Install F-Droid") } },
                        dismissButton = { TextButton(onClick = { activeDialog = null }) { Text(if (arabic) "إغلاق" else "Close") } }
                    )
                    "pairing" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text(if (arabic) "ربط الهاتف (X-Account-Token)" else "Phone Pairing") },
                        text = {
                            Column {
                                Text(if (arabic) "اكتب نفس البريد في تطبيق Asser Remote على الهاتف لتوليد رمز SHA-256 محلياً." else "Enter the exact same email in Asser Remote on your phone to derive the local SHA-256 token.", fontSize = 12.sp)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = pairingEmail, onValueChange = { pairingEmail = it }, singleLine = true, label = { Text("Email") })
                            }
                        },
                        confirmButton = { TextButton(onClick = { addLog("PAIR", "Updated pairing email"); activeDialog = null }) { Text(if (arabic) "حفظ" else "Save") } }
                    )
                    "freeze" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text(if (arabic) "حجب اللانشر الأصلي" else "Freeze Stock Launcher") },
                        text = { Text(if (arabic) "تحذير (CVTE_MSD338): تأكد أن زر SOURCE يعمل قبل التجميد!\n\nأمر ADB عبر Wi-Fi:\nadb connect 192.168.1.x:5555 && adb shell pm disable-user --user 0 com.cvte.tv.launcher" else "Safety Warning (CVTE_MSD338): Verify your physical SOURCE key works first!\n\nADB Wi-Fi:\nadb connect 192.168.1.x:5555 && adb shell pm disable-user --user 0 com.cvte.tv.launcher") },
                        confirmButton = { TextButton(onClick = { activeDialog = null }) { Text(if (arabic) "إغلاق" else "Close") } }
                    )
                    "remote" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text("Asser Remote (:phone-remote)") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(onClick = { addLog("DPAD", "OK -> local_broadcast") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)) { Text("OK") }
                                    Button(onClick = { addLog("DPAD", "BACK -> accessibility") }, modifier = Modifier.weight(1f)) { Text(if (arabic) "رجوع" else "Back") }
                                    Button(onClick = { addLog("DPAD", "HOME -> intent") }, modifier = Modifier.weight(1f)) { Text(if (arabic) "الرئيسية" else "Home") }
                                }
                                OutlinedTextField(value = castUrl, onValueChange = { castUrl = it }, singleLine = true, label = { Text(if (arabic) "رابط بث (.mp4/.m3u8)" else "Cast URL") })
                                Button(onClick = { addLog("CAST", "Sent $castUrl"); Toast.makeText(ctx, "Cast dispatched", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (arabic) "بث على الشاشة" else "Cast to TV")
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { activeDialog = null }) { Text(if (arabic) "إغلاق" else "Close") } }
                    )
                    "logs" -> AlertDialog(
                        onDismissRequest = { activeDialog = null },
                        title = { Text(if (arabic) "السجل التشخيصي" else "Diagnostic Logs") },
                        text = {
                            LazyColumn(modifier = Modifier.height(220.dp)) {
                                items(logs) { line -> Text(line, fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                            }
                        },
                        confirmButton = { TextButton(onClick = { activeDialog = null }) { Text(if (arabic) "إغلاق" else "Close") } }
                    )
                }
            }
        }
    }
}

@Composable
private fun TopPillButton(text: String, color: Color, textColor: Color, tag: String, onClick: () -> Unit) {
    Surface(
        color = color,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Text(text, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, bg: Color, fg: Color, stroke: Color, tag: String, onClick: () -> Unit) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, stroke),
        modifier = Modifier
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = AccentBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DockTile(app: PreviewApp, arabic: Boolean, bg: Color, fg: Color, stroke: Color, onClick: () -> Unit) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, stroke),
        modifier = Modifier
            .width(106.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(app.accent.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(app.icon, contentDescription = app.labelEn, tint = app.accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (arabic) app.labelAr else app.labelEn,
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ControlTile(icon: ImageVector, label: String, bg: Color, fg: Color, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) AccentBlue.copy(alpha = 0.22f) else bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) AccentBlue else Color(0x28FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = if (active) AccentBlue else fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

private fun queryFreeRamMb(ctx: Context): Int {
    return try {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 128
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        (mi.availMem / (1024L * 1024L)).toInt()
    } catch (_: Throwable) {
        128
    }
}
