package com.pchat.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/** User preferences from the Settings screen, kept in the app's SharedPreferences. */
object Prefs {
    const val THEME_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2
    const val AUTO_ALWAYS = 0
    const val AUTO_WIFI = 1
    const val AUTO_NEVER = 2
    const val MUTE_FOREVER = Long.MAX_VALUE

    val textSizes = listOf(14, 16, 18, 20)
    val theme = MutableStateFlow(THEME_SYSTEM)
    /** message text size in sp (16 = normal) */
    val textSize = MutableStateFlow(16)
    /** bumps whenever a notification / mute setting changes, so screens can recompose */
    val notifTick = MutableStateFlow(0)

    private val p get() = Engine.prefs

    fun load() {
        theme.value = p.getInt("theme", THEME_SYSTEM)
        textSize.value = p.getInt("text_size", 16)
        wallpaper.value = p.getBoolean("wallpaper", true)
        // 1.30: the old on/off switch becomes «doodles» (on) or «plain» (off)
        wallStyle.value = p.getInt("wall_style", if (wallpaper.value) WALL_DOODLE else WALL_PLAIN).coerceIn(0, WALL_PLAIN)
        black.value = p.getBoolean("black", false)
        diagText.value = p.getBoolean("diag_text", true)
        callRoute.value = p.getString("call_route", "auto") ?: "auto"
        routePanel.value = p.getBoolean("route_panel", true)
        accent.value = p.getInt("accent", 0).coerceIn(0, Look.accents.size - 1)
    }

    /** 1.28: the app's main colour (bars, buttons, badges): an index into Look.accents, 0 = Sepan blue */
    val accent = MutableStateFlow(0)
    fun setAccent(v: Int) { p.edit().putInt("accent", v).apply(); accent.value = v }

    fun setTheme(v: Int) { p.edit().putInt("theme", v).apply(); theme.value = v }
    fun setTextSize(v: Int) { p.edit().putInt("text_size", v).apply(); textSize.value = v }

    // ---- 1.9 ----
    /** the Bluetooth permission (Android 12+) was asked once already */
    var btAsked: Boolean
        get() = p.getBoolean("bt_asked", false)
        set(v) { p.edit().putBoolean("bt_asked", v).apply() }
    /** chat background: true = the patterned wallpaper (default), false = plain */
    val wallpaper = MutableStateFlow(true)
    fun setWallpaper(v: Boolean) { p.edit().putBoolean("wallpaper", v).apply(); wallpaper.value = v }
    // ---- 1.30 ----
    const val WALL_DOODLE = 0 // the Sepan doodles on green-blue (default); 1..5 = the other presets in Look.walls
    const val WALL_PHOTO = 6
    const val WALL_PLAIN = 7
    /** the chat background: a preset, the user's own photo, or plain */
    val wallStyle = MutableStateFlow(WALL_DOODLE)
    fun setWallStyle(v: Int) {
        p.edit().putInt("wall_style", v).putBoolean("wallpaper", v != WALL_PLAIN).apply()
        wallStyle.value = v; wallpaper.value = v != WALL_PLAIN
    }
    /** bumps when the user's own wallpaper photo is replaced, so the chat screen reloads it */
    val wallPhotoVer = MutableStateFlow(0)
    /** pure black instead of dark blue-grey in dark mode (saves battery on OLED screens); off by default */
    val black = MutableStateFlow(false)
    fun setBlack(v: Boolean) { p.edit().putBoolean("black", v).apply(); black.value = v }
    /** the admins' ping / route text over the call (1.7 diagnostics) is shown */
    val diagText = MutableStateFlow(true)
    fun setDiagText(v: Boolean) { p.edit().putBoolean("diag_text", v).apply(); diagText.value = v }
    /** 1.26: on a phone call or another messenger's call, a Sepan caller sees «busy» (and may wait) instead of a ring */
    var showBusy: Boolean
        get() = p.getBoolean("show_busy", true)
        set(v) { p.edit().putBoolean("show_busy", v).apply() }
    /** 1.15: the call path every call switches to once connected (auto = none); see CallManager.ROUTE_NAMES */
    val callRoute = MutableStateFlow("auto")
    fun setCallRoute(v: String) { p.edit().putString("call_route", v).apply(); callRoute.value = v }
    /** 1.15: the 🔀 path panel in calls is shown (the button toggles it, like the ping eye) */
    val routePanel = MutableStateFlow(true)
    fun setRoutePanel(v: Boolean) { p.edit().putBoolean("route_panel", v).apply(); routePanel.value = v }

    // ---- notifications ----
    var notifyPrivate: Boolean
        get() = p.getBoolean("notif_dm", true)
        set(v) { p.edit().putBoolean("notif_dm", v).apply(); notifTick.value++ }
    var notifyGroups: Boolean
        get() = p.getBoolean("notif_group", true)
        set(v) { p.edit().putBoolean("notif_group", v).apply(); notifTick.value++ }
    /** 1.29: a mention of me (or an answer to my message) notifies even in a muted group */
    var mentionAlways: Boolean
        get() = p.getBoolean("notif_mention", true)
        set(v) { p.edit().putBoolean("notif_mention", v).apply(); notifTick.value++ }
    /** 1.22: show the full-screen effect of stickers sent by holding them */
    var stickerFx: Boolean
        get() = p.getBoolean("sticker_fx", true)
        set(v) { p.edit().putBoolean("sticker_fx", v).apply(); notifTick.value++ }
    var sound: Boolean
        get() = p.getBoolean("notif_sound", true)
        set(v) { p.edit().putBoolean("notif_sound", v).apply(); notifTick.value++ }
    var vibrate: Boolean
        get() = p.getBoolean("notif_vibrate", true)
        set(v) { p.edit().putBoolean("notif_vibrate", v).apply(); notifTick.value++ }

    /** Muted until this time (ms); 0 = not muted. */
    fun mutedUntil(convo: String): Long = p.getLong("mute_$convo", 0L)
    fun isMuted(convo: String): Boolean = mutedUntil(convo) > System.currentTimeMillis()
    fun mute(convo: String, forMs: Long?) {
        val until = if (forMs == null) MUTE_FOREVER else System.currentTimeMillis() + forMs
        p.edit().putLong("mute_$convo", until).apply(); notifTick.value++
    }
    fun unmute(convo: String) { p.edit().remove("mute_$convo").apply(); notifTick.value++ }

    fun shouldNotify(convo: String, group: Boolean): Boolean =
        (if (group) notifyGroups else notifyPrivate) && !isMuted(convo)

    /**
     * Channel matching the sound / vibration switches. Android fixes a channel's sound once it is created,
     * so each combination has its own channel; the default one (sound + vibration) is the original "msgs".
     */
    fun messageChannel(ctx: Context): String {
        val id = when {
            sound && vibrate -> Engine.CH_MSG
            sound -> "msgs_sound"
            vibrate -> "msgs_vibrate"
            else -> "msgs_quiet"
        }
        if (Build.VERSION.SDK_INT >= 26 && id != Engine.CH_MSG) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(id) == null) {
                val ch = NotificationChannel(id, "پیام‌ها" + when (id) { "msgs_sound" -> " (بدون لرزش)"; "msgs_vibrate" -> " (بی‌صدا)"; else -> " (بی‌صدا و بدون لرزش)" },
                    NotificationManager.IMPORTANCE_HIGH)
                if (sound) ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
                else ch.setSound(null, null)
                ch.enableVibration(vibrate)
                if (!vibrate) ch.vibrationPattern = longArrayOf(0)
                nm.createNotificationChannel(ch)
            }
        }
        return id
    }

    // ---- data and storage ----
    var autoDownload: Int
        get() = p.getInt("auto_dl", AUTO_ALWAYS)
        set(v) { p.edit().putInt("auto_dl", v).apply(); notifTick.value++ }

    fun autoDownloadAllowed(ctx: Context): Boolean = when (autoDownload) {
        AUTO_NEVER -> false
        AUTO_WIFI -> {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }
        else -> true
    }

    // ---- chat list: pinned chats and drafts (belong to the account, cleared on logout) ----
    const val MAX_PINNED = 5
    /** bumps when pins or drafts change */
    val chatTick = MutableStateFlow(0)

    fun pinnedChats(): List<String> = (p.getString("pinned_chats", "") ?: "").split('\n').filter { it.isNotEmpty() }

    /** Pins / unpins a chat at the top of the list. Returns false when 5 are pinned already. */
    fun togglePinned(convo: String): Boolean {
        val l = pinnedChats()
        val n = when {
            convo in l -> l - convo
            l.size >= MAX_PINNED -> return false
            else -> l + convo
        }
        p.edit().putString("pinned_chats", n.joinToString("\n")).apply()
        chatTick.value++
        return true
    }

    fun draft(convo: String): String = p.getString("draft_$convo", "") ?: ""
    fun setDraft(convo: String, text: String) {
        if (draft(convo) == text || (text.isBlank() && draft(convo).isEmpty())) return
        p.edit().apply { if (text.isBlank()) remove("draft_$convo") else putString("draft_$convo", text) }.apply()
        chatTick.value++
    }

    fun clearChatPrefs() {
        val e = p.edit()
        p.all.keys.filter { it.startsWith("draft_") }.forEach { e.remove(it) }
        e.remove("pinned_chats").apply()
        chatTick.value++
    }

    fun dirSize(f: File): Long = if (f.isDirectory) (f.listFiles()?.sumOf { dirSize(it) } ?: 0L) else f.length()
}
