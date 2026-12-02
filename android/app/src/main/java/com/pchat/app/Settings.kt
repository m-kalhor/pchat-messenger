package com.pchat.app

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val BIO_MAX = 70

/** Telegram-style settings: profile on top, then grouped sections. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    val users by Engine.users.collectAsState()
    val self = users.firstOrNull { it.username == Engine.me }
    var name by remember(self?.displayName) { mutableStateOf(self?.displayName ?: "") }
    var bio by remember(self?.bio) { mutableStateOf(self?.bio ?: "") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var photoMenu by remember { mutableStateOf(false) }
    var showKeys by remember { mutableStateOf(false) }
    var showPhoto by remember { mutableStateOf(false) }
    val notifTick by Prefs.notifTick.collectAsState()
    var showLock by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showDevCode by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    val backedUp by Engine.keyBackedUp.collectAsState()
    var lockOn by remember { mutableStateOf(AppLock.enabled) }
    var confirmClear by remember { mutableStateOf(false) }
    var usage by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(confirmClear) { if (!confirmClear) usage = withContext(Dispatchers.IO) { Engine.storageUsage() } }
    val hasPhoto = (self?.avatarVer ?: 0) > 0
    val changed = name.trim() != (self?.displayName ?: "") || bio.trim() != (self?.bio ?: "")
    val ctx = androidx.compose.ui.platform.LocalContext.current

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true; msg = null
            scope.launch { msg = Engine.saveAvatar(uri) ?: "عکس پروفایل به‌روز شد"; busy = false }
        }
    }

    SystemBars.HeaderShown()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = Look.barColors(),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") } },
                title = { Text("تنظیمات", fontWeight = FontWeight.Bold) }
            )
        }
    ) { pad ->
        // 1.28: the settings sit in round cards on a soft background, each section with its own coloured icon
        Column(Modifier.padding(pad).fillMaxSize().background(Polish.ground()).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ---- profile header ----
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Box(Modifier.clip(CircleShape).clickable(enabled = !busy) { photoMenu = true }) { Avatar(Engine.me, false, 104) }
                    DropdownMenu(expanded = photoMenu, onDismissRequest = { photoMenu = false }) {
                        DropdownMenuItem(text = { Text(if (hasPhoto) "تغییر عکس" else "انتخاب عکس") }, onClick = { photoMenu = false; pick.launch("image/*") })
                        if (hasPhoto) {
                            DropdownMenuItem(text = { Text("نمایش عکس") }, onClick = { photoMenu = false; showPhoto = true })
                            DropdownMenuItem(text = { Text("حذف عکس") }, onClick = {
                                photoMenu = false; busy = true; msg = null
                                scope.launch { msg = Engine.removeAvatar() ?: "عکس پروفایل حذف شد"; busy = false }
                            })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(Engine.nameOf(Engine.me), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("@" + Engine.me, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                TextButton(onClick = { photoMenu = true }, enabled = !busy) { Text(if (hasPhoto) "تغییر عکس پروفایل" else "افزودن عکس پروفایل") }
                if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                msg?.let { Text(it, fontSize = 13.sp) }
            }

            // ---- account ----
            SettingsCard("حساب", SIcons.person, Color(0xFF2A73C9)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { if (it.length <= 40) name = it }, singleLine = true,
                    label = { Text("نام نمایشی") }, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio, onValueChange = { bio = it.replace('\n', ' ').take(BIO_MAX) }, maxLines = 3,
                    label = { Text("بایو") }, placeholder = { Text("چند کلمه دربارهٔ خودتان") },
                    supportingText = { Text("${BIO_MAX - bio.length}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = changed && !busy,
                    onClick = {
                        busy = true; msg = null
                        scope.launch { msg = Engine.saveProfile(name, bio) ?: "ذخیره شد"; busy = false }
                    },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("ذخیره") }
            }

            // ---- stickers (1.10) ----
            }
            SettingsCard("استیکر", SIcons.smile, Color(0xFFF5A623)) {
            SettingRow("استیکرهای من", "ساختن پک از عکس‌ها، افزودن فایل یا zip، مرتب‌کردن") { showStickers = true }
            SwitchRow("نمایش افکت استیکر", "استیکری که با نگه‌داشتن فرستاده شود، تمام‌صفحه می‌آید", Prefs.stickerFx.also { notifTick }) { Prefs.stickerFx = it }

            // ---- notifications ----
            }
            SettingsCard("اعلان‌ها", SIcons.bell, Color(0xFFE5534B)) {
            SwitchRow("پیام‌های خصوصی", "نمایش اعلان برای گفتگوهای خصوصی", Prefs.notifyPrivate.also { notifTick }) { Prefs.notifyPrivate = it }
            SwitchRow("گروه‌ها", "نمایش اعلان برای پیام‌های گروه", Prefs.notifyGroups.also { notifTick }) { Prefs.notifyGroups = it }
            // 1.29
            SwitchRow("منشن در گروه بی‌صدا", "وقتی کسی شما را با @ صدا بزند یا به پیامتان پاسخ دهد، حتی در گروه بی‌صدا اعلان بیاید", Prefs.mentionAlways.also { notifTick }) { Prefs.mentionAlways = it }
            SwitchRow("صدا", null, Prefs.sound.also { notifTick }) { Prefs.sound = it }
            SwitchRow("لرزش", null, Prefs.vibrate.also { notifTick }) { Prefs.vibrate = it }
            Text("برای بی‌صدا کردن یک گفتگو، دکمهٔ زنگوله بالای همان گفتگو را بزنید.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))

            // ---- chat list (1.29) ----
            }
            SettingsCard("فهرست گفتگوها", SIcons.folder, Color(0xFF2A73C9)) {
            val hideTabs by ChatList.hideTabs.collectAsState()
            var showFolders by remember { mutableStateOf(false) }
            if (showFolders) FoldersDialog(onClose = { showFolders = false })
            SettingRow("پوشه‌های گفتگو", "ساختن، مرتب‌کردن و حذف پوشه‌ها") { showFolders = true }
            SwitchRow("نمایش زبانه‌ها", "«همه، خصوصی، گروه‌ها، کانال‌ها، نخوانده» و پوشه‌های شما بالای فهرست", !hideTabs) { ChatList.setHideTabs(!it) }

            // ---- calls ----
            }
            SettingsCard("تماس", SIcons.call, Color(0xFF43A047)) {
            // 1.26: a Sepan caller sees «busy» (and may wait) while I'm on a phone call or another messenger's call
            var showBusy by remember { mutableStateOf(Prefs.showBusy) }
            SwitchRow("نمایش «در حال مکالمه»", "وقتی با تلفن یا پیام‌رسان دیگری صحبت می‌کنید، تماس‌گیرندهٔ ${BuildConfig.APP_NAME} به‌جای زنگ خوردن می‌بیند که مشغولید و می‌تواند منتظر بماند", showBusy) { Prefs.showBusy = it; showBusy = it }
            // 1.15: only users the admin allowed to choose the call path
            val canRoute by Engine.callRoute.collectAsState()
            if (canRoute) {
                Text("مسیر پیش‌فرض تماس: تماس با این مسیر برقرار می‌شود (اگر طرف مقابل هم نسخهٔ تازه داشته باشد). در خود تماس هم با دکمهٔ مسیر عوض می‌شود.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                val cr by Prefs.callRoute.collectAsState()
                for ((k, label) in CallManager.ROUTE_NAMES) RadioRow(label, cr == k) { Prefs.setCallRoute(k) }
            }

            // ---- appearance ----
            }
            SettingsCard("ظاهر", SIcons.palette, Color(0xFF8E6CD8)) {
            val theme by Prefs.theme.collectAsState()
            for ((v, label) in listOf(Prefs.THEME_SYSTEM to "مطابق تنظیمات گوشی", Prefs.THEME_LIGHT to "روشن", Prefs.THEME_DARK to "تیره")) {
                RadioRow(label, theme == v) { Prefs.setTheme(v) }
            }
            // 1.28: the app's main colour
            val acc by Prefs.accent.collectAsState()
            Text("رنگ اصلی برنامه", fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((i, a) in Look.accents.withIndex()) {
                    val c = if (Look.dark()) a.dark else a.light
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable { Prefs.setAccent(i) }, contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(34.dp).then(if (i == acc) Modifier.border(2.dp, c, CircleShape).padding(4.dp) else Modifier).clip(CircleShape).background(c),
                            contentAlignment = Alignment.Center
                        ) { if (i == acc) Icon(SIcons.check, a.name, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }
            }
            // 1.30: pure black for OLED screens (only in dark mode)
            val black by Prefs.black.collectAsState()
            SwitchRow("سیاه کامل در حالت تیره", "برای صفحه‌های OLED؛ باتری کمتری مصرف می‌شود", black) { Prefs.setBlack(it) }
            // 1.30: the chat background: six presets, a photo from the gallery, or plain
            WallpaperPicker()
            val textSize by Prefs.textSize.collectAsState()
            Text("اندازهٔ متن پیام‌ها", fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
            Row(Modifier.padding(horizontal = 12.dp)) {
                for ((i, sz) in Prefs.textSizes.withIndex()) {
                    TextButton(onClick = { Prefs.setTextSize(sz) }) {
                        Text(listOf("کوچک", "معمولی", "بزرگ", "خیلی بزرگ")[i], fontSize = (sz - 2).sp,
                            fontWeight = if (sz == textSize) FontWeight.Bold else FontWeight.Normal,
                            color = if (sz == textSize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Text("نمونهٔ متن پیام با این اندازه", fontSize = textSize.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

            // ---- privacy and security ----
            }
            SettingsCard("حریم خصوصی و امنیت", SIcons.lock, Color(0xFF2A73C9)) {
            val hideSeen by Engine.hideSeen.collectAsState()
            val hideLast by Engine.hideLastSeen.collectAsState()
            SwitchRow(
                "نمایش «دیده شد» (دو تیک آبی)",
                "اگر خاموش کنید، دیگران نمی‌بینند پیامشان را خوانده‌اید و شما هم «دیده شد» آن‌ها را نمی‌بینید. فقط گفتگوهای خصوصی؛ در گروه همیشه نمایش داده می‌شود.",
                !hideSeen
            ) { v -> scope.launch { Engine.setPrivacy(!v, hideLast)?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() } } }
            SwitchRow(
                "نمایش آنلاین و آخرین بازدید",
                "اگر خاموش کنید، دیگران فقط «اخیراً آنلاین بوده» می‌بینند و شما هم آخرین بازدید دیگران را نمی‌بینید.",
                !hideLast
            ) { v -> scope.launch { Engine.setPrivacy(hideSeen, !v)?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() } } }
            val findable by Engine.findable.collectAsState()
            SwitchRow(
                "پیدا شدن با شمارهٔ موبایل",
                "کسانی که شمارهٔ شما را دارند می‌توانند شما را در ${BuildConfig.APP_NAME} پیدا کنند و درخواست ارتباط بفرستند. شماره‌تان به هیچ‌کس نشان داده نمی‌شود.",
                findable
            ) { v -> scope.launch { Engine.setFindable(v)?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() } } }
            val allowReq by Engine.allowRequests.collectAsState()
            val reqOn by Engine.requestsOn.collectAsState()
            SwitchRow(
                "پیام از کسانی که در مخاطبانم نیستند",
                if (reqOn) "هر کس نام کاربری شما را بداند می‌تواند تا ۳ پیام متنی بفرستد؛ پیامش در «درخواست‌های پیام» می‌ماند تا قبول یا رد کنید."
                else "مدیر سرور فعلاً درخواست پیام را برای همه بسته است.",
                allowReq && reqOn
            ) { v -> if (reqOn) scope.launch { Engine.setAllowRequests(v)?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_SHORT).show() } } }
            SettingRow("رمز ورود", "رمزی که با نام کاربری وارد می‌شوید · تغییر") { showPassword = true }
            SettingRow("قفل برنامه", if (lockOn) "روشن" else "خاموش") { showLock = true }
            SettingRow("اثرانگشت کلیدها", "مقایسهٔ کلید امنیتی با مخاطبان") { showKeys = true }
            SettingRow("رمز کلید", when (backedUp) {
                false -> "تنظیم نشده · برای تنظیم بزنید"
                else -> "کلید رمزنگاری روی سرور با این رمز قفل است · تغییر"
            }, color = if (backedUp == false) MaterialTheme.colorScheme.error else Color.Unspecified) { showBackup = true }
            SettingRow("ورود دستگاه تازه", "کد یک‌بارمصرف برای ورود روی گوشی یا مرورگر دیگر، بدون پیامک و حتی بدون اینترنت") { showDevCode = true }

            // ---- data and storage ----
            }
            SettingsCard("داده و حافظه", SIcons.data, Color(0xFF16A085)) {
            Text("دانلود خودکار عکس‌ها و پیام‌های صوتی", fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            val auto = Prefs.autoDownload.also { notifTick }
            for ((v, label) in listOf(Prefs.AUTO_ALWAYS to "همیشه", Prefs.AUTO_WIFI to "فقط با وای‌فای", Prefs.AUTO_NEVER to "هرگز (با ضربه دانلود شود)")) {
                RadioRow(label, auto == v) { Prefs.autoDownload = v }
            }
            SettingRow("فضای استفاده‌شده", (usage?.let { U.size(it) } ?: "در حال محاسبه…") + " · پاک کردن فایل‌های ذخیره‌شده") { confirmClear = true }

            // ---- 1.9: in-app update ----
            }
            SettingsCard("دربارهٔ ${BuildConfig.APP_NAME}", SIcons.info, Color(0xFF607D8B)) {
            SettingRow("به‌روزرسانی برنامه", "نسخهٔ فعلی: " + Updater.installedName(ctx) + (if (checking) " · در حال بررسی…" else " · بررسی نسخهٔ تازه")) {
                if (!checking) {
                    checking = true
                    scope.launch {
                        val u = Updater.check(ctx)
                        checking = false
                        if (u != null) update = u
                        else android.widget.Toast.makeText(ctx, "آخرین نسخه را دارید", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }

            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)) {
                SettingRow("خروج از حساب", null, color = MaterialTheme.colorScheme.error, onClick = onLogout)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (showKeys) KeysDialog(users.map { it.username }.filter { it != Engine.me }) { showKeys = false }
    if (showPhoto) PhotoDialog(Engine.me) { showPhoto = false }
    if (showLock) LockSettingsDialog { showLock = false; lockOn = AppLock.enabled }
    if (showBackup) KeyPasswordDialog { showBackup = false }
    if (showDevCode) DeviceCodeDialog { showDevCode = false }
    if (showPassword) ChangePasswordDialog { showPassword = false }
    if (showStickers) StickerManager { showStickers = false }
    update?.let { u -> UpdateDialog(u) { update = null } }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("پاک کردن فایل‌ها") },
        text = { Text("عکس‌ها و فایل‌های ذخیره‌شده روی این گوشی پاک می‌شوند تا فضا آزاد شود. پیام‌ها می‌مانند و هر فایل با باز کردنش دوباره از سرور دریافت می‌شود (تا وقتی سرور آن را نگه دارد).") },
        confirmButton = { TextButton(onClick = { scope.launch { Engine.clearMedia(); confirmClear = false } }) { Text("پاک کن", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("انصراف") } }
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle, trailing = { Switch(checked = checked, onCheckedChange = onChange) }) { onChange(!checked) }
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 15.sp)
    }
}

/** Turn the app lock on/off, change the PIN, pick when it locks and whether the fingerprint may unlock it. */
@Composable
fun LockSettingsDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(AppLock.enabled) }
    var settingPin by remember { mutableStateOf(!AppLock.enabled) }
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var timeout by remember { mutableStateOf(AppLock.timeoutMs) }
    var bio by remember { mutableStateOf(AppLock.useBiometric) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("قفل برنامه") },
        confirmButton = { TextButton(onClick = onClose) { Text("بستن") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (settingPin) {
                    Text(if (enabled) "رمز تازه را وارد کنید" else "یک رمز ۴ تا ۶ رقمی انتخاب کنید. هر بار که برنامه باز شود، این رمز پرسیده می‌شود.", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    PinField(pin1, "رمز") { pin1 = it }
                    Spacer(Modifier.height(6.dp))
                    PinField(pin2, "تکرار رمز") { pin2 = it }
                    Row {
                        TextButton(onClick = {
                            msg = when {
                                pin1.length < 4 -> "رمز باید دست‌کم ۴ رقم باشد"
                                pin1 != pin2 -> "رمز و تکرار آن یکی نیستند"
                                else -> { AppLock.setPin(pin1); enabled = true; settingPin = false; pin1 = ""; pin2 = ""; "قفل برنامه روشن شد" }
                            }
                        }) { Text("ذخیرهٔ رمز") }
                        if (enabled) TextButton(onClick = { settingPin = false; pin1 = ""; pin2 = "" }) { Text("انصراف") }
                    }
                } else {
                    Text("قفل برنامه روشن است.", fontSize = 14.sp)
                    Text("قفل شود بعد از:", fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                    for ((v, label) in listOf(0L to "فوراً", 60_000L to "۱ دقیقه", 5 * 60_000L to "۵ دقیقه", 3600_000L to "۱ ساعت")) {
                        RadioRow(label, timeout == v) { timeout = v; AppLock.timeoutMs = v }
                    }
                    if (AppLock.biometricAvailable(ctx)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("باز کردن با اثرانگشت", fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = bio, onCheckedChange = { bio = it; AppLock.useBiometric = it })
                        }
                    }
                    Row {
                        TextButton(onClick = { settingPin = true; msg = null }) { Text("تغییر رمز") }
                        TextButton(onClick = { AppLock.disable(); enabled = false; settingPin = true; msg = "قفل برنامه خاموش شد" }) {
                            Text("خاموش کردن قفل", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                msg?.let { Text(it, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
                Text("اگر رمز را فراموش کنید، باید برنامه را پاک کنید و دوباره وارد شوید.", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp))
            }
        }
    )
}

@Composable
private fun PinField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(6)) }, singleLine = true,
        label = { Text(label) }, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth()
    )
}

/** 1.30: «پس‌زمینهٔ گفتگو»: small previews of the presets, the user's own photo, and plain */
@Composable
fun WallpaperPicker() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val style by Prefs.wallStyle.collectAsState()
    val dark = Look.dark()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Look.saveWallPhoto(ctx, uri) }
            if (ok) { Prefs.wallPhotoVer.value++; Prefs.setWallStyle(Prefs.WALL_PHOTO) }
            else android.widget.Toast.makeText(ctx, "این عکس خوانده نشد", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    Text("پس‌زمینهٔ گفتگو", fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable fun Thumb(sel: Boolean, label: String, onClick: () -> Unit, paint: Modifier, content: @Composable () -> Unit = {}) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(width = 54.dp, height = 78.dp).clip(RoundedCornerShape(14.dp)).then(paint)
                        .then(if (sel) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center
                ) {
                    content()
                    if (sel) Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(SIcons.check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                Text(label, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
        }
        for ((i, w) in Look.walls.withIndex()) {
            Thumb(style == i, w.name, { Prefs.setWallStyle(i) }, Modifier.background(Brush.linearGradient(if (dark) w.dark else w.light))) {
                Icon(SIcons.chat, null, tint = if (dark) w.darkInk.copy(alpha = 0.5f) else w.lightInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
            }
        }
        Thumb(style == Prefs.WALL_PHOTO, "عکس", { pickPhoto.launch("image/*") }, Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))) {
            if (style != Prefs.WALL_PHOTO) Icon(SIcons.image, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Thumb(style == Prefs.WALL_PLAIN, "ساده", { Prefs.setWallStyle(Prefs.WALL_PLAIN) }, Modifier.background(if (dark) Color(0xFF0E1621) else Color(0xFFE6EBEE)))
    }
}

/** 1.28: one settings section: a round card with a coloured icon and the section name on top */
@Composable
fun SettingsCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).padding(bottom = 6.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        content()
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingRow(title: String, subtitle: String?, color: Color = Color.Unspecified, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        trailing?.invoke()
    }
}

/** A contact's profile: large photo, name, username, bio. */
@Composable
fun ContactProfileDialog(user: String, onClose: () -> Unit) {
    val users by Engine.users.collectAsState()
    val u = users.firstOrNull { it.username == user }
    val scope = rememberCoroutineScope()
    var showPhoto by remember { mutableStateOf(false) }
    var confirmCut by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("بستن") } },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clip(CircleShape).clickable(enabled = (u?.avatarVer ?: 0) > 0) { showPhoto = true }) { Avatar(user, false, 120) }
                Spacer(Modifier.height(12.dp))
                Text(Engine.nameOf(user), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("@$user", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                if (u != null) Text(U.lastSeen(u), fontSize = 13.sp, color = if (u.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                val bio = u?.bio
                if (!bio.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(bio, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Text("بایو", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                }
                if (u?.dm == true) {
                    Spacer(Modifier.height(14.dp))
                    if (confirmCut) {
                        Text("اتصال با ${Engine.nameOf(user)} قطع شود؟ دیگر نمی‌توانید به هم پیام خصوصی بدهید، مگر با درخواست اتصال تازه.", fontSize = 13.sp, textAlign = TextAlign.Center)
                        Row {
                            TextButton(enabled = !busy, onClick = {
                                busy = true
                                scope.launch { val (err, _) = Engine.contactAction("remove", user); busy = false; if (err == null) onClose() else msg = err }
                            }) { Text("بله، قطع شود", color = MaterialTheme.colorScheme.error) }
                            TextButton(onClick = { confirmCut = false }) { Text("انصراف") }
                        }
                    } else {
                        TextButton(onClick = { confirmCut = true }) { Text("قطع اتصال", color = MaterialTheme.colorScheme.error) }
                    }
                    msg?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    )
    if (showPhoto) PhotoDialog(user) { showPhoto = false }
}

/** The profile photo at full width. */
@Composable
fun PhotoDialog(user: String, onClose: () -> Unit) {
    val users by Engine.users.collectAsState()
    val ver = users.firstOrNull { it.username == user }?.avatarVer ?: 0
    val bmp by produceState<ImageBitmap?>(null, user, ver) { value = if (ver > 0) Engine.avatarBitmap(user, ver) else null }
    Dialog(onDismissRequest = onClose) {
        Box(Modifier.fillMaxWidth().clickable(onClick = onClose).background(Color.Black), contentAlignment = Alignment.Center) {
            bmp?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
                ?: CircularProgressIndicator(Modifier.padding(40.dp))
        }
    }
}
