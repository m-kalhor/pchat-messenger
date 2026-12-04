package com.pchat.app

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A newer APK on the server, or (1.28.1, Bazaar build) a newer version on Café Bazaar ([store] = its page). */
data class AppUpdate(val code: Long, val name: String, val size: Long, val notes: List<String> = emptyList(), val store: String? = null,
                     /** 1.31, Bazaar build: Bazaar already downloaded it, only the install is left */
                     val downloaded: Boolean = false)

/**
 * 1.9: in-app updates. The server reads the version of the APK the admin uploaded (/api/app/version);
 * a newer one is offered when the app opens (never forced: «بعداً» hides it until the app is opened
 * again) and from Settings. The APK is downloaded inside the app and handed to Android's installer.
 */
object Updater {
    /** download progress 0..1 while downloading, else null */
    val progress = MutableStateFlow<Float?>(null)

    /** 1.10.2: the update the app offers on screen; «بعداً» hides that version until the app is started again. */
    val offer = MutableStateFlow<AppUpdate?>(null)
    @Volatile var dismissed = 0L

    /**
     * 1.10.2: checks the server (on every (re)connection, so also right after a server upgrade, and when the
     * admin uploads a new APK). A newer version is offered on screen when the app is open; otherwise one
     * notification «نسخهٔ تازهٔ سپن آمده است» is shown, once per version.
     */
    suspend fun checkAndNotify(ctx: Context, visible: Boolean) {
        val u = check(ctx) ?: return
        offer.value = u
        // 1.31: on Wi-Fi the direct build fetches the APK in the background and says «آماده نصب» once it is here
        if (autoDownload(ctx, u)) return
        if (visible) return
        notifyUpdate(ctx, u, ready = readyFile(ctx, u) != null)
    }

    private fun notifyUpdate(ctx: Context, u: AppUpdate, ready: Boolean) {
        val prefs = Engine.prefs
        // 1.31: own keys for Bazaar and for «دانلود شد»: one notification of each kind per version
        val key = if (u.store != null) "update_notified_bz" else if (ready) "update_notified_ready" else "update_notified"
        if (prefs.getLong(key, 0L) >= u.code) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val i = Intent(ctx, MainActivity::class.java).putExtra("update", true)
            .apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pi = PendingIntent.getActivity(ctx, 7704, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val v = if (u.name.isNotBlank()) "نسخهٔ ${u.name}" else "نسخهٔ تازه"
        val body = when {
            u.store != null && u.downloaded -> "$v را کافه‌بازار دانلود کرده است. برای نصب بزنید."
            u.store != null -> "$v در کافه‌بازار آمده است. برای به‌روزرسانی از بازار بزنید."
            ready -> "$v دانلود شد. برای نصب بزنید."
            else -> "$v آماده است. برای به‌روزرسانی بزنید."
        } + " پیام‌ها و تنظیمات پاک نمی‌شوند."
        val n = NotificationCompat.Builder(ctx, Prefs.messageChannel(ctx))
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("⬆️ نسخهٔ تازهٔ ${BuildConfig.APP_NAME} آمده است")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(7704, n) } catch (e: SecurityException) { return }
        prefs.edit().putLong(key, u.code).apply()
    }

    /**
     * The app was opened from the update notification: show the offer again even if «بعداً» was pressed.
     * 1.31, Bazaar build: goes straight to Bazaar's update (or install) screen.
     */
    fun showAgain(act: Context) {
        dismissed = 0L
        try { NotificationManagerCompat.from(Engine.app).cancel(7704) } catch (e: Exception) { }
        Engine.scope.launch {
            val u = check(Engine.app) ?: return@launch
            offer.value = u
            if (u.store != null) withContext(Dispatchers.Main) {
                if (StoreUpdate.open(act, u.downloaded, u.store) || openStore(act, u.store)) { dismissed = u.code; offer.value = null }
            }
        }
    }

    fun installedCode(ctx: Context): Long = try {
        PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    } catch (e: Exception) { 0L }

    fun installedName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    /** 1.28.1: the Café Bazaar build updates only through Bazaar. */
    val fromBazaar get() = BuildConfig.STORE == "bazaar"
    const val BAZAAR_PAGE = "https://cafebazaar.ir/app/com.pchat.app"

    /** "1.28.1" -> 1028001 (0 when unreadable), to compare version names and to remember a dismissed one. */
    fun nameCode(v: String): Long {
        val p = v.trim().split('.')
        if (p.isEmpty() || p.size > 4 || p.any { it.isEmpty() || it.length > 3 || !it.all(Char::isDigit) }) return 0L
        return (p + List(4 - p.size) { "0" }).take(3).fold(0L) { a, x -> a * 1000 + x.toLong() }
    }

    /** The newer version on the server (or on Bazaar), or null (none, older, or the server cannot be reached). */
    suspend fun check(ctx: Context): AppUpdate? = withContext(Dispatchers.IO) {
        if (fromBazaar) return@withContext checkBazaar(ctx)
        try {
            val o = Api.appVersion()
            if (o.isNull("code")) return@withContext null
            val code = o.getLong("code")
            val na = o.optJSONArray("notes")
            val notes = if (na == null) emptyList() else (0 until na.length()).map { na.optString(it) }.filter { it.isNotBlank() }
            if (code > installedCode(ctx)) AppUpdate(code, o.optString("name", code.toString()), o.optLong("size", 0L), notes) else null
        } catch (e: Exception) { null }
    }

    /**
     * 1.31, Bazaar build: asks the Bazaar app on the phone first (its official update service: newer version
     * there, or already downloaded by Bazaar); when Bazaar cannot answer, the version our server read from
     * the Bazaar web page. Our server also gives the version name and its «تازه‌ها» lines.
     */
    private suspend fun checkBazaar(ctx: Context): AppUpdate? {
        val srv: Triple<String, List<String>, String>? = try {
            val o = Api.appVersion("bazaar")
            val name = if (o.isNull("name")) "" else o.optString("name")
            val na = o.optJSONArray("notes")
            val notes: List<String> = if (na == null) emptyList() else (0 until na.length()).map { na.optString(it) }.filter { it.isNotBlank() }
            Triple(name, notes, o.optString("url").ifBlank { BAZAAR_PAGE })
        } catch (e: Exception) { null }
        val mine = nameCode(installedName(ctx))
        val srvNewer = srv != null && nameCode(srv.first) > 0 && nameCode(srv.first) > mine
        val st = try { StoreUpdate.check(ctx) } catch (e: Exception) { null }
        if (st != null && !st.available) return null
        if (st == null && !srvNewer) return null
        // the code only tells versions apart for «بعداً» and «one notification per version»
        val code = installedCode(ctx) + 1
        return AppUpdate(code, if (srvNewer) srv!!.first else "", 0L, if (srvNewer) srv!!.second else emptyList(),
            srv?.third ?: BAZAAR_PAGE, downloaded = st?.downloaded == true)
    }

    private fun apkFile(ctx: Context) = File(File(ctx.filesDir, "media"), "sepan-update.apk")
    private fun partFile(ctx: Context) = File(File(ctx.filesDir, "media"), "sepan-update.part")

    /** 1.31: the APK of [u] when it is already downloaded and complete. */
    fun readyFile(ctx: Context, u: AppUpdate): File? {
        if (u.store != null) return null
        val f = apkFile(ctx)
        return f.takeIf { it.isFile && Engine.prefs.getLong("update_ready", 0L) == u.code && (u.size <= 0 || it.length() == u.size) }
    }

    private val downloading = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Downloads the APK of [u] (1.31: continues an interrupted download of the same version); returns the
     * file or throws. [bg]: in the background, with a progress notification.
     */
    suspend fun download(ctx: Context, u: AppUpdate, bg: Boolean = false): File = withContext(Dispatchers.IO) {
        readyFile(ctx, u)?.let { return@withContext it }
        if (!downloading.compareAndSet(false, true)) throw IllegalStateException("busy")
        val part = partFile(ctx)
        part.parentFile?.mkdirs()
        val prefs = Engine.prefs
        if (prefs.getLong("update_part", 0L) != u.code) { part.delete(); prefs.edit().putLong("update_part", u.code).apply() }
        progress.value = 0f
        var shown = -1
        try {
            Api.downloadApk(part) { done, total ->
                if (total > 0) {
                    val p = done.toFloat() / total
                    progress.value = p
                    val pc = (p * 100).toInt()
                    if (bg && pc != shown && pc % 5 == 0) { shown = pc; progressNote(ctx, u, pc) }
                }
            }
            if (u.size > 0 && part.length() != u.size) { part.delete(); throw java.io.IOException("size") }
            val f = apkFile(ctx)
            f.delete()
            if (!part.renameTo(f)) throw java.io.IOException("rename")
            prefs.edit().putLong("update_ready", u.code).apply()
            f
        } finally {
            progress.value = null
            downloading.set(false)
            if (bg) try { NotificationManagerCompat.from(ctx).cancel(7706) } catch (e: Exception) { }
        }
    }

    private fun progressNote(ctx: Context, u: AppUpdate, pc: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(ctx, Prefs.messageChannel(ctx))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("دانلود نسخهٔ ${u.name} ${BuildConfig.APP_NAME}")
            .setProgress(100, pc, false)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(7706, n) } catch (e: SecurityException) { }
    }

    /** True on Wi-Fi or another unmetered network. */
    private fun unmetered(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        cm.activeNetwork != null && !cm.isActiveNetworkMetered
    } catch (e: Exception) { false }

    /**
     * 1.31 (direct build): on Wi-Fi, downloads [u] in the background; once it is complete the offer shows
     * «نصب» and, when the app is not on screen, one notification says it is ready. True when it started.
     */
    private fun autoDownload(ctx: Context, u: AppUpdate): Boolean {
        if (fromBazaar || !ApkInstall.SUPPORTED || readyFile(ctx, u) != null || downloading.get() || !unmetered(ctx)) return false
        Engine.scope.launch {
            try {
                download(ctx, u, bg = true)
                offer.value = u
                if (!Engine.appVisible) notifyUpdate(ctx, u, ready = true)
            } catch (e: Exception) { } // tried again on the next connection; the dialog can still download it
        }
        return true
    }

    /** 1.31: right after an update: «سپن به‌روز شد»; a tap opens the app (Android does not let it open itself). */
    fun updatedNote(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val i = Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pi = PendingIntent.getActivity(ctx, 7707, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, Prefs.messageChannel(ctx))
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("${BuildConfig.APP_NAME} به نسخهٔ ${installedName(ctx)} به‌روز شد")
            .setContentText("برای باز کردن بزنید.")
            .setAutoCancel(true).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(pi)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(7704, n) } catch (e: SecurityException) { }
    }

    /** 1.31: Android refused the install; the file is fetched again next time. */
    fun installFailed(ctx: Context) {
        try { apkFile(ctx).delete() } catch (e: Exception) { }
        Engine.prefs.edit().remove("update_ready").apply()
    }

    fun canInstall(ctx: Context): Boolean = ApkInstall.canInstall(ctx)
    fun openInstallPermission(ctx: Context) = ApkInstall.openInstallPermission(ctx)
    fun install(ctx: Context, f: File) = ApkInstall.install(ctx, f)

    /** 1.28.1: opens Sepan's page in the Café Bazaar app, else the same page in a browser. */
    fun openStore(ctx: Context, page: String?): Boolean {
        val tries = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=" + ctx.packageName)).setPackage("com.farsitel.bazaar"),
            Intent(Intent.ACTION_VIEW, Uri.parse(page?.takeIf { it.startsWith("https://") } ?: BAZAAR_PAGE)),
        )
        for (i in tries) {
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (e: Exception) { }
        }
        return false
    }

    /** 1.22.1: «تازه‌های این نسخه», shown once after an update: (version name, lines). */
    val whatsNew = MutableStateFlow<Pair<String, List<String>>?>(null)

    /** Fetches the notes of the installed version the first time it runs (marked seen once the server answered). */
    suspend fun checkWhatsNew(ctx: Context) = withContext(Dispatchers.IO) {
        val code = installedCode(ctx)
        if (code <= 0L || Engine.prefs.getLong("notes_seen", 0L) >= code) return@withContext
        val name = installedName(ctx)
        val notes = try { Api.appNotes(name) } catch (e: Exception) { return@withContext } // retried next start
        Engine.prefs.edit().putLong("notes_seen", code).apply()
        if (notes.isNotEmpty()) whatsNew.value = name to notes
    }

    /** Removes a downloaded APK once that version (or a newer one) runs; 1.31 keeps one still waiting to be installed. */
    fun cleanup(ctx: Context) {
        val ready = Engine.prefs.getLong("update_ready", 0L)
        if (ready > installedCode(ctx)) return
        try { apkFile(ctx).delete(); partFile(ctx).delete() } catch (e: Exception) { }
        Engine.prefs.edit().remove("update_ready").remove("update_part").apply()
    }
}

/** The update offer: «دانلود» downloads and opens the installer, «بعداً» just closes it. */
@Composable
fun UpdateDialog(u: AppUpdate, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prog by Updater.progress.collectAsState()
    var file by remember(u) { mutableStateOf(Updater.readyFile(ctx, u)) }
    var err by remember { mutableStateOf<String?>(null) }
    val busy = prog != null
    // 1.31: a download running in the background finished while the dialog is open
    androidx.compose.runtime.LaunchedEffect(prog) { if (prog == null && file == null) file = Updater.readyFile(ctx, u) }
    if (u.store != null) { BazaarUpdateDialog(u, onClose); return }
    val install = {
        val f = file
        if (f != null) {
            if (!Updater.canInstall(ctx)) {
                Toast.makeText(ctx, "اجازهٔ «نصب برنامه‌های ناشناس» را برای ${BuildConfig.APP_NAME} روشن کنید و برگردید، بعد «نصب» را بزنید", Toast.LENGTH_LONG).show()
                Updater.openInstallPermission(ctx)
            } else {
                try { Updater.install(ctx, f) } catch (e: Exception) {
                    err = (e as? IllegalStateException)?.message ?: "صفحهٔ نصب باز نشد"
                    if (e is IllegalStateException) { Updater.installFailed(ctx); file = null }
                }
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("نسخهٔ تازهٔ ${BuildConfig.APP_NAME}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نسخهٔ ${u.name} آماده است" + (if (u.size > 0) " (${U.size(u.size)})" else "") + ". نسخهٔ فعلی شما ${Updater.installedName(ctx)} است.", fontSize = 14.sp)
                if (u.notes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("تازه‌ها و اصلاح‌ها:", fontSize = 13.sp)
                    for (n in u.notes) Text("• $n", fontSize = 13.sp)
                }
                Text("پیام‌ها و تنظیمات شما با به‌روزرسانی پاک نمی‌شوند.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                prog?.let {
                    LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth())
                    Text("${(it * 100).toInt()}٪", fontSize = 12.sp)
                }
                if (file != null && !busy) Text("دانلود شده است. «نصب» را بزنید؛ اندروید یک بار تأیید می‌خواهد.", fontSize = 13.sp)
                err?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (file != null) TextButton(onClick = install) { Text("نصب") }
            else TextButton(enabled = !busy, onClick = {
                err = null
                scope.launch {
                    try { file = Updater.download(ctx, u); install() } catch (e: Exception) { err = "دانلود نشد؛ اتصال را بررسی کنید و دوباره بزنید (از همان‌جا ادامه می‌دهد)" }
                }
            }) { Text("دانلود") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("بعداً") } }
    )
}

/** 1.22.1: the short list of what is new / fixed in the version that was just installed. */
@Composable
fun WhatsNewDialog(name: String, notes: List<String>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تازه‌های نسخهٔ $name") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { for (n in notes) Text("• $n", fontSize = 14.sp) } },
        confirmButton = { TextButton(onClick = onClose) { Text("باشه") } }
    )
}

/** 1.9: Settings › «رمز ورود»: the current password (or an SMS code), then the new one twice. */
@Composable
fun ChangePasswordDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cur by remember { mutableStateOf("") }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    @Composable
    fun field(v: String, label: String, on: (String) -> Unit) = OutlinedTextField(
        value = v, onValueChange = on, singleLine = true, label = { Text(label) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
    )
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("تغییر رمز ورود") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                field(cur, "رمز فعلی یا کد پیامکی") { cur = it }
                TextButton(enabled = !sent, onClick = {
                    sent = true
                    scope.launch {
                        val e = Engine.reauthSms()
                        Toast.makeText(ctx, e ?: "کد تأیید به موبایل شما پیامک شد", Toast.LENGTH_LONG).show()
                        if (e != null) sent = false
                    }
                }) { Text("رمز فعلی را نمی‌دانم: ارسال کد پیامکی", fontSize = 13.sp) }
                field(p1, "رمز تازه (دست‌کم ۸ نویسه)") { p1 = it }
                field(p2, "تکرار رمز تازه") { p2 = it }
                Text("بعد از تغییر، دستگاه‌های دیگرتان از حساب خارج می‌شوند و باید با رمز تازه وارد شوند.", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                msg?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                msg = when {
                    cur.isEmpty() -> "رمز فعلی را وارد کنید"
                    p1.length < 8 -> "رمز تازه باید دست‌کم ۸ نویسه باشد"
                    p1 != p2 -> "رمز تازه و تکرار آن یکی نیستند"
                    else -> null
                }
                if (msg == null) {
                    busy = true
                    scope.launch {
                        msg = Engine.changePassword(cur, p1)
                        busy = false
                        if (msg == null) {
                            Toast.makeText(ctx, "رمز ورود عوض شد؛ دستگاه‌های دیگرتان از حساب خارج شدند", Toast.LENGTH_LONG).show()
                            onClose()
                        }
                    }
                }
            }) { Text("تغییر رمز") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("انصراف") } }
    )
}

/** 1.28.1 (Bazaar build): the newer version is on Café Bazaar; «به‌روزرسانی از بازار» opens it there. */
@Composable
private fun BazaarUpdateDialog(u: AppUpdate, onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("نسخهٔ تازهٔ ${BuildConfig.APP_NAME}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val v = if (u.name.isNotBlank()) "نسخهٔ ${u.name}" else "نسخهٔ تازه‌ای"
                Text(
                    (if (u.downloaded) "$v را کافه‌بازار دانلود کرده است و فقط نصب مانده." else "$v در کافه‌بازار آمده است.") +
                        " نسخهٔ فعلی شما ${Updater.installedName(ctx)} است.", fontSize = 14.sp)
                if (u.notes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("تازه‌ها و اصلاح‌ها:", fontSize = 13.sp)
                    for (n in u.notes) Text("• $n", fontSize = 13.sp)
                }
                Text("پیام‌ها و تنظیمات شما با به‌روزرسانی پاک نمی‌شوند.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (StoreUpdate.open(ctx, u.downloaded, u.store ?: Updater.BAZAAR_PAGE) || Updater.openStore(ctx, u.store)) onClose()
                else Toast.makeText(ctx, "کافه‌بازار باز نشد", Toast.LENGTH_SHORT).show()
            }) { Text(if (u.downloaded) "نصب از بازار" else "به‌روزرسانی از بازار") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("بعداً") } }
    )
}
