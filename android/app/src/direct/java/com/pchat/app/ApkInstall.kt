package com.pchat.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest

/**
 * 1.9 (moved here in 1.28.1, 1.31 rewritten): installs a downloaded APK. Direct build only; the Café Bazaar
 * build has no install permission and updates through Bazaar.
 *
 * 1.31: the file is checked first (complete, same package, newer, signed with Sepan's key) and handed to
 * Android with a PackageInstaller session instead of the old «open APK» screen: Android shows one
 * «به‌روزرسانی» confirmation and installs in place.
 */
object ApkInstall {
    const val SUPPORTED = true

    /** Android 8+ asks once per app for "install unknown apps"; true when it is already allowed. */
    fun canInstall(ctx: Context): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
    }

    @Suppress("DEPRECATION")
    private val sigFlags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    /** SHA-256 of every signing certificate of [p] (empty when Android did not report them). */
    @Suppress("DEPRECATION")
    private fun certs(p: PackageInfo?): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) p?.signingInfo?.let {
            if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
        } else p?.signatures
        val md = MessageDigest.getInstance("SHA-256")
        return sigs.orEmpty().filterNotNull().map { md.digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }.toSet()
    }

    /** null when [f] may be installed, else a short reason (Persian) to show. */
    fun verify(ctx: Context, f: File): String? {
        val pm = ctx.packageManager
        val apk = try { pm.getPackageArchiveInfo(f.path, sigFlags) } catch (e: Exception) { null }
            ?: return "فایل دانلودشده ناقص است؛ دوباره دانلود کنید"
        if (apk.packageName != ctx.packageName) return "این فایل مال ${BuildConfig.APP_NAME} نیست"
        if (PackageInfoCompat.getLongVersionCode(apk) <= Updater.installedCode(ctx)) return "این نسخه از نسخهٔ نصب‌شده تازه‌تر نیست"
        val theirs = certs(apk)
        val mine = certs(try { pm.getPackageInfo(ctx.packageName, sigFlags) } catch (e: Exception) { null })
        // When Android reports both, they must share the key; Android itself refuses a different key anyway.
        if (theirs.isNotEmpty() && mine.isNotEmpty() && theirs.intersect(mine).isEmpty()) return "امضای فایل با امضای ${BuildConfig.APP_NAME} یکی نیست"
        return null
    }

    /** Checks [f] and starts the install; throws with a reason when it cannot. */
    fun install(ctx: Context, f: File) {
        verify(ctx, f)?.let { throw IllegalStateException(it) }
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(f.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { s ->
                s.openWrite("sepan.apk", 0, f.length()).use { out ->
                    f.inputStream().use { it.copyTo(out, 256 * 1024) }
                    s.fsync(out)
                }
                val i = Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName)
                val fl = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                s.commit(PendingIntent.getBroadcast(ctx, 7705, i, fl).intentSender)
            }
        } catch (e: Exception) {
            try { installer.abandonSession(id) } catch (x: Exception) { }
            throw e
        }
    }
}

/** 1.31: Android's answers about the install session: show its confirmation screen, or say why it failed. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (val st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                try { confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } catch (e: Exception) { }
            }
            PackageInstaller.STATUS_SUCCESS -> { }
            PackageInstaller.STATUS_FAILURE_ABORTED -> { } // the person pressed «لغو»; the offer stays in Settings
            else -> {
                val why = when (st) {
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "فضای خالی گوشی کافی نیست"
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "این نسخه روی این گوشی نصب نمی‌شود"
                    else -> "نصب انجام نشد"
                }
                Updater.installFailed(ctx)
                Toast.makeText(ctx, why, Toast.LENGTH_LONG).show()
            }
        }
    }
}
