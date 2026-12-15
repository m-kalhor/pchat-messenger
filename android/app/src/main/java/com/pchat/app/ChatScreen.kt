package com.pchat.app

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.Delete
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowInsets as PlatformWindowInsets
import android.view.WindowInsetsAnimationControlListener
import android.view.WindowInsetsAnimationController
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.net.Uri
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.heightIn

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinishChatKeyboardOpening(input: MutableInteractionSource, enabled: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !enabled) return
    val focused by input.collectIsFocusedAsState()
    if (!focused) return

    val view = LocalView.current
    val density = LocalDensity.current
    val source = WindowInsets.imeAnimationSource
    val target = WindowInsets.imeAnimationTarget
    LaunchedEffect(view, density, source, target) {
        var pending: CancellationSignal? = null
        try {
            // Let the text field ask Android to open the keyboard as usual. Only shorten a show
            // transition that has started, so Back, hardware keyboards and other fields behave normally.
            snapshotFlow { source.getBottom(density) == 0 && target.getBottom(density) > 0 }
                .collect { opening ->
                    val controller = view.windowInsetsController
                    if (!opening || pending != null || controller == null || !view.hasWindowFocus()) return@collect
                    val signal = CancellationSignal()
                    pending = signal
                    controller.controlWindowInsetsAnimation(PlatformWindowInsets.Type.ime(), 0, null, signal,
                        object : WindowInsetsAnimationControlListener {
                            override fun onReady(animation: WindowInsetsAnimationController, types: Int) {
                                animation.finish(true)
                            }

                            override fun onFinished(animation: WindowInsetsAnimationController) { pending = null }

                            override fun onCancelled(animation: WindowInsetsAnimationController?) { pending = null }
                        })
                }
        } finally {
            pending?.cancel()
        }
    }
}

private fun openFile(ctx: Context, path: String, mime: String?) {
    try {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", File(path))
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime ?: "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(i)
    } catch (e: Exception) {
        Toast.makeText(ctx, "برنامه‌ای برای باز کردن این فایل پیدا نشد", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(convo: String, onBack: () -> Unit, onOpenUser: (String) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val ctxForToast = LocalContext.current
    val tick by Engine.tick.collectAsState()
    val users by Engine.users.collectAsState()
    val groups by Engine.groups.collectAsState()
    val typing by Engine.typing.collectAsState()
    val progress by Engine.progress.collectAsState()
    val failures by Engine.failures.collectAsState()
    val pins by Engine.pins.collectAsState()
    val receipts by Engine.receipts.collectAsState()
    val gtyping by Engine.gtyping.collectAsState()
    val hideSeen by Engine.hideSeen.collectAsState()
    var limit by remember(convo) { mutableStateOf(400) }
    var searching by remember(convo) { mutableStateOf(false) }
    var query by remember(convo) { mutableStateOf("") }
    val allMsgs = remember(tick, convo, limit) { Engine.db.messages(convo, limit) }
    val results = remember(tick, convo, query, searching) {
        if (searching && query.isNotBlank()) Engine.db.search(convo, query.trim()) else null
    }
    val msgs = results ?: allMsgs
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var text by remember(convo) { mutableStateOf(Prefs.draft(convo)) }
    var field by remember(convo) { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    var emojiOpen by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val inputFocus = remember { FocusRequester() }
    val inputTouch = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val connected by Engine.connected.collectAsState()
    val inputPressed by inputTouch.collectIsPressedAsState()
    LaunchedEffect(inputPressed) { if (inputPressed) emojiOpen = false }
    BackHandler(enabled = emojiOpen) { emojiOpen = false }
    var replyTo by remember { mutableStateOf<Msg?>(null) }
    var editing by remember(convo) { mutableStateOf<Msg?>(null) }
    val selected = remember(convo) { mutableStateListOf<Long>() }
    var forwarding by remember { mutableStateOf<List<Msg>?>(null) }
    var info by remember { mutableStateOf<Msg?>(null) }
    var deleteAll by remember { mutableStateOf<Msg?>(null) }
    var chatMenu by remember { mutableStateOf(false) }
    var clearChat by remember { mutableStateOf(false) }
    var deleteSel by remember { mutableStateOf(false) }
    BackHandler(enabled = selected.isNotEmpty()) { selected.clear() }
    BackHandler(enabled = editing != null) { editing = null; text = "" }
    var viewer by remember { mutableStateOf<Pair<String, Msg>?>(null) }
    val mediaActions = rememberMediaActions()
    var showKeys by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attachMenu by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var jumpTo by remember { mutableStateOf<Long?>(null) }
    var missed by remember { mutableStateOf(0) }
    var keyWarn by remember(tick, convo) { mutableStateOf(!Engine.isGroup(convo) && Engine.db.keyChanged(convo)) }
    val listState = rememberLazyListState()
    val isGroup = Engine.isGroup(convo)
    // 1.29: «پیام‌های ذخیره‌شده», scheduled messages, mentions of me
    val saved = Engine.isSaved(convo)
    val feats by Engine.feats.collectAsState()
    val schedAll by Engine.scheduled.collectAsState()
    val schedHere = remember(schedAll, convo) { Engine.scheduledIn(convo, schedAll) }
    var schedSheet by remember { mutableStateOf(false) }
    var schedPick by remember { mutableStateOf<Boolean?>(null) } // null = closed, else silent
    var sendMenu by remember { mutableStateOf(false) }
    val pendingMentions = remember(convo) { mutableStateListOf<Long>().apply { addAll(Engine.db.takeMentions(convo)) } }
    val startCall0 = rememberCallStarter()
    val gcalls = rememberGroupCallActions() // 1.19
    val gcfg by GroupCall.cfg.collectAsState()
    val gmic = rememberMic()
    // 1.7: a message request I have not accepted yet: no calls from here (and theirs do not ring)
    val startCall: (String, Boolean) -> Unit = { c, v ->
        val r = Engine.reqOf(c)
        if (r == "in" || r == "declined") Toast.makeText(ctxForToast, "اول درخواست را بپذیرید", Toast.LENGTH_SHORT).show() else startCall0(c, v)
    }
    // @username in a message: open that chat (a stranger is found first, then it is a message request)
    val openMention: (String) -> Unit = { name ->
        if (name == Engine.me) Unit
        else if (Engine.users.value.any { it.username == name && (it.dm || it.req != null) }) onOpenUser(name)
        else scope.launch {
            val (u, err) = Engine.findUser(name)
            if (u != null) onOpenUser(u) else Toast.makeText(ctxForToast, err ?: "پیدا نشد", Toast.LENGTH_LONG).show()
        }
    }
    val reqState = remember(users, convo) { Engine.reqOf(convo) }
    val incomingReqs by Engine.incomingRequests.collectAsState()
    val declinedReqs by Engine.declinedRequests.collectAsState()
    val atBottom by remember { derivedStateOf { listState.firstVisibleItemIndex <= 1 } }

    DisposableEffect(convo) {
        Engine.currentConvo = convo
        Engine.openConvo(convo)
        onDispose { Engine.currentConvo = null }
    }
    LaunchedEffect(tick) { Engine.markReadSilently(convo) }
    // 1.22: an effect sticker that came in plays once, when the chat is on screen
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, _ -> resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(tick, resumed, convo) {
        if (!resumed) return@LaunchedEffect
        // 1.22.2: taking the waiting effect and starting it is one step that is never cut off. Opening a chat changes
        // tick at once, which restarted this effect after takeFx had already marked the sticker played, so a sticker
        // that came while the chat was closed never played.
        withContext(NonCancellable + Dispatchers.IO) {
            val m = Engine.takeFx(convo)
            val k = m?.stk
            if (k != null && Prefs.stickerFx) StickerFx.start(k.id, m.id, mine = false)
        }
    }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    // the unsent text stays as a draft («پیش‌نویس» in the chat list)
    val draftNow by rememberUpdatedState(if (editing == null) text else null)
    LaunchedEffect(text, editing) { if (editing == null) { delay(400); Prefs.setDraft(convo, text) } }
    DisposableEffect(convo) { onDispose { draftNow?.let { Prefs.setDraft(convo, it) } } }

    val rowsList = remember(msgs) {
        val out = ArrayList<Any>()
        var lastDay = -1L
        for (m in msgs) {
            val d = U.dayKey(m.ts)
            if (d != lastDay) { out.add(U.dayLabel(m.ts)); lastDay = d }
            out.add(m)
        }
        out.reversed()
    }
    val lastId = allMsgs.lastOrNull()?.id
    LaunchedEffect(lastId) {
        val last = allMsgs.lastOrNull()
        if (last != null && (last.mine || listState.firstVisibleItemIndex <= 2)) listState.animateScrollToItem(0)
        else if (last != null && !last.mine && last.type != "call") missed++
    }
    LaunchedEffect(atBottom) { if (atBottom) missed = 0 }
    LaunchedEffect(jumpTo, rowsList.size) {
        val target = jumpTo ?: return@LaunchedEffect
        val idx = rowsList.indexOfFirst { it is Msg && it.id == target }
        if (idx >= 0) { listState.animateScrollToItem(idx); jumpTo = null }
        else if (limit < 100000 && results == null) limit = 100000
        else jumpTo = null
    }

    // ---- photos: from the gallery or the camera, then a preview with a «compress» switch (remembered) ----
    var pendingPhoto by remember { mutableStateOf<Uri?>(null) }
    var pendingCam by remember { mutableStateOf<File?>(null) } // temp camera file, deleted once sent/cancelled
    var camFile by remember { mutableStateOf<File?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { pendingCam = null; pendingPhoto = uri }
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = camFile
        camFile = null
        if (ok && f != null && f.length() > 0) { pendingCam = f; pendingPhoto = FileProvider.getUriForFile(ctxForToast, ctxForToast.packageName + ".fileprovider", f) }
        else f?.delete()
    }
    fun launchCamera() {
        val f = File(File(ctxForToast.filesDir, "media").also { it.mkdirs() }, "cam_${System.currentTimeMillis()}.jpg")
        camFile = f
        try {
            takePhoto.launch(FileProvider.getUriForFile(ctxForToast, ctxForToast.packageName + ".fileprovider", f))
        } catch (e: Exception) { camFile = null; f.delete(); error = "برنامهٔ دوربین پیدا نشد" }
    }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else error = "برای گرفتن عکس اجازهٔ دوربین لازم است"
    }
    fun openCamera() {
        if (ContextCompat.checkSelfPermission(ctxForToast, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            camPerm.launch(Manifest.permission.CAMERA)
        else launchCamera()
    }
    fun sendPhoto(uri: Uri, compress: Boolean) {
        val cam = pendingCam
        pendingPhoto = null; pendingCam = null
        scope.launch {
            sending = true
            error = Engine.sendUri(convo, uri, true, replyTo, compress)
            if (error == null) replyTo = null
            sending = false
            cam?.delete()
        }
    }
    pendingPhoto?.let { uri ->
        PhotoSendDialog(uri,
            onSend = { compress -> sendPhoto(uri, compress) },
            onCancel = { pendingPhoto = null; pendingCam?.delete(); pendingCam = null })
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            sending = true
            error = Engine.sendUri(convo, uri, false, replyTo)
            if (error == null) replyTo = null
            sending = false
        }
    }

    // ---- voice messages: hold the mic to record, release to send, slide sideways to cancel, up to lock ----
    var recorder by remember { mutableStateOf<VoiceRecorder?>(null) }
    var recLocked by remember { mutableStateOf(false) }
    var recElapsed by remember { mutableStateOf(0L) }
    var recDrag by remember { mutableStateOf(0f) }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        error = if (ok) "اجازه داده شد؛ برای ضبط، دکمهٔ میکروفون را نگه دارید" else "برای ضبط پیام صوتی اجازهٔ میکروفون لازم است"
    }
    LaunchedEffect(recorder) { while (recorder != null) { recElapsed = recorder?.elapsed() ?: 0L; delay(100) } }
    DisposableEffect(convo) { onDispose { recorder?.cancel(); recorder = null } }
    fun startRec(): Boolean {
        if (ContextCompat.checkSelfPermission(ctxForToast, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPerm.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }
        if (recorder != null) return false
        VoicePlayer.stop()
        val r = VoiceRecorder(ctxForToast, Engine.newRecordingFile())
        return try { r.start(); recorder = r; recLocked = false; recDrag = 0f; true } catch (e: Exception) {
            r.cancel(); error = "ضبط صدا شروع نشد"; false
        }
    }
    fun finishRec(send: Boolean) {
        val r = recorder ?: return
        recorder = null; recLocked = false; recDrag = 0f
        if (!send) { r.cancel(); return }
        val res = r.stop()
        if (res == null || res.first < 700) { r.file.delete(); return }
        Engine.sendVoice(convo, r.file, res.first, res.second, replyTo)
        replyTo = null
    }
    val onRecStart by rememberUpdatedState(::startRec)
    val endRec: (Int) -> Unit = { result -> if (result == 2) recLocked = true else finishRec(result == 1) }
    val onRecEnd by rememberUpdatedState(endRec)

    // ---- location: one point, after asking ----
    var locating by remember { mutableStateOf(false) }
    var locConfirm by remember { mutableStateOf<Loc?>(null) }
    fun fetchLocation() {
        locating = true
        scope.launch {
            val l = GeoLocation.current(ctxForToast)
            locating = false
            if (l == null) error = "موقعیت مکانی پیدا نشد؛ مکان (GPS) گوشی را روشن کنید و دوباره امتحان کنید" else locConfirm = l
        }
    }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) fetchLocation() else error = "اجازهٔ دسترسی به موقعیت مکانی داده نشد"
    }
    fun shareLocation() {
        val has = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(ctxForToast, it) == PackageManager.PERMISSION_GRANTED }
        if (has) fetchLocation() else locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    var reactFor by remember { mutableStateOf<Msg?>(null) }
    var reactorsOf by remember { mutableStateOf<Msg?>(null) }
    var seenBy by remember { mutableStateOf<Msg?>(null) }
    fun react(m: Msg, e: String?) { scope.launch { Engine.react(m, e)?.let { error = it } } }

    val peer = users.firstOrNull { it.username == convo }
    val group = groups.firstOrNull { it.key == convo }
    val groupTyping = remember(gtyping, now) { if (isGroup) Engine.typingIn(convo, now) else emptyList() }
    val subtitle = when {
        saved -> "یادداشت‌ها و پیام‌های نگه‌داشته، فقط برای شما"
        isGroup && groupTyping.isNotEmpty() ->
            (if (groupTyping.size == 1) Engine.nameOf(groupTyping[0]) else "${groupTyping.size} نفر") + " در حال نوشتن…"
        group?.isChan == true -> "📢 کانال · ${maxOf(group.count, group.members.size)} عضو"
        isGroup -> {
            val members = group?.members ?: emptyList()
            "${members.size} عضو، ${members.count { m -> users.firstOrNull { it.username == m }?.online == true }} آنلاین"
        }
        (typing[convo] ?: 0L) > now - 4000 -> "در حال نوشتن…"
        else -> U.lastSeen(peer)
    }
    var showProfile by remember { mutableStateOf(false) }
    var showGroupInfo by remember { mutableStateOf(false) } // 1.20
    var muteMenu by remember { mutableStateOf(false) }
    val notifTick by Prefs.notifTick.collectAsState()
    val muted = remember(notifTick, convo) { Prefs.isMuted(convo) }
    val canSend = saved || isGroup || peer == null || peer.dm || allMsgs.any { !it.mine }
    // 1.20: a user group where only admins write, or one the server admin froze
    val writeBlock = remember(group) { Engine.writeBlock(convo) }
    // 1.21: a channel on screen loads older posts once and refreshes its 👁 counts every 30 s
    val chan = group?.isChan == true
    val chanViews by Engine.chanViews.collectAsState()
    LaunchedEffect(convo, chan) {
        if (chan) { Engine.loadChannel(convo); while (true) { kotlinx.coroutines.delay(30_000); Engine.refreshViews(convo) } }
    }
    val modGroup = isGroup && group?.isUser == true
    val pinnedId = pins[convo]
    val pinnedMsg = remember(pinnedId, tick) { pinnedId?.let { Engine.db.get(it) } }

    SystemBars.HeaderShown()
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = Look.barColors(),
                navigationIcon = {
                    IconButton(onClick = { if (searching) { searching = false; query = "" } else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                title = {
                    if (searching) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            placeholder = { Text("جستجو در این گفتگو…") }, modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                                focusedBorderColor = Color.White.copy(alpha = 0.7f), unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                                focusedPlaceholderColor = Look.barSub, unfocusedPlaceholderColor = Look.barSub
                            )
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = !saved && (!isGroup || group?.isUser == true)) { if (isGroup) showGroupInfo = true else showProfile = true }) {
                            Avatar(convo, false, 40)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(Engine.titleOf(convo), fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                // 1.28: «در حال نوشتن» with three moving dots
                                if (subtitle.endsWith("در حال نوشتن…")) Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(subtitle.removeSuffix("…"), fontSize = 12.sp, color = Look.barSub, maxLines = 1)
                                    Spacer(Modifier.width(4.dp)); TypingDots(Color.White, 3)
                                } else Text(if (!connected) "در حال اتصال…" else subtitle, fontSize = 12.sp, color = Look.barSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                actions = {
                    if (searching) {
                        IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Default.Close, contentDescription = "بستن جستجو") }
                    } else {
                        IconButton(onClick = { searching = true }) { Icon(SIcons.search, contentDescription = "جستجو") }
                        // 1.19: group voice call (the admin turns it on per group in the panel)
                        if (isGroup && gcfg.on && groups.firstOrNull { it.key == convo }?.call == true) {
                            IconButton(onClick = { gcalls.groupCall(convo) }) { Icon(SIcons.call, contentDescription = "تماس گروهی") }
                            // 1.23: group video call (the admin turns it on in the panel)
                            if (gcfg.video) IconButton(onClick = { gcalls.groupCall(convo, true) }) { Icon(SIcons.video, contentDescription = "تماس تصویری گروهی") }
                        }
                        if (!isGroup && !saved) {
                            IconButton(onClick = { startCall(convo, false) }) { Icon(SIcons.call, contentDescription = "تماس صوتی") }
                            IconButton(onClick = { startCall(convo, true) }) { Icon(SIcons.video, contentDescription = "تماس تصویری") }
                        }
                        if (!saved) Box {
                            IconButton(onClick = { muteMenu = true }) { Icon(if (muted) SIcons.bellOff else SIcons.bell, contentDescription = if (muted) "بی‌صدا" else "اعلان") }
                            DropdownMenu(expanded = muteMenu, onDismissRequest = { muteMenu = false }) {
                                if (muted) DropdownMenuItem(text = { Text("روشن کردن اعلان") }, onClick = { muteMenu = false; Prefs.unmute(convo) })
                                DropdownMenuItem(text = { Text("بی‌صدا برای ۱ ساعت") }, onClick = { muteMenu = false; Prefs.mute(convo, 3600_000L) })
                                DropdownMenuItem(text = { Text("بی‌صدا برای ۸ ساعت") }, onClick = { muteMenu = false; Prefs.mute(convo, 8 * 3600_000L) })
                                DropdownMenuItem(text = { Text("بی‌صدا برای ۲ روز") }, onClick = { muteMenu = false; Prefs.mute(convo, 48 * 3600_000L) })
                                DropdownMenuItem(text = { Text("بی‌صدا برای همیشه") }, onClick = { muteMenu = false; Prefs.mute(convo, null) })
                            }
                        }
                        // 1.27: ⋮ › «امنیت» (was its own 🔒 button) and «حذف گفتگو»
                        Box {
                            IconButton(onClick = { chatMenu = true }) { Icon(SIcons.more, contentDescription = "گزینه‌ها") }
                            DropdownMenu(expanded = chatMenu, onDismissRequest = { chatMenu = false }) {
                                if (!saved) DropdownMenuItem(leadingIcon = { Icon(SIcons.shield, null) }, text = { Text("امنیت و اثرانگشت") }, onClick = { chatMenu = false; showKeys = true })
                                if (schedHere.isNotEmpty()) DropdownMenuItem(leadingIcon = { Icon(SIcons.schedule, null) }, text = { Text("پیام‌های زمان‌دار (${U.fa(schedHere.size)})") }, onClick = { chatMenu = false; schedSheet = true })
                                DropdownMenuItem(leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }, text = { Text("حذف گفتگو", color = MaterialTheme.colorScheme.error) }, onClick = { chatMenu = false; clearChat = true })
                            }
                        }
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().then(Look.chatBackground())) {
            if (!connected) ConnectingLine() // 1.28
            if (isGroup) GroupCallBar(convo) { id -> gmic { GroupCall.join(id) } }
            if (keyWarn) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "کلید امنیتی ${Engine.nameOf(convo)} تغییر کرده است (شاید گوشی یا برنامه را عوض کرده). اثرانگشت را با خود او تأیید کنید.",
                            fontSize = 13.sp, modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { Engine.db.clearKeyChanged(convo); keyWarn = false }) { Text("متوجه شدم") }
                    }
                }
            }
            if (reqState != null && !searching) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        if (reqState == "out") {
                            Text(
                                "درخواست پیام: ${Engine.nameOf(convo)} هنوز در مخاطبان شما نیست. تا وقتی بپذیرد، تا ۳ پیام متنی (بدون فایل) می‌شود فرستاد. تماس بعد از پذیرفتن ممکن است.",
                                fontSize = 13.sp
                            )
                        } else {
                            val calls = (incomingReqs + declinedReqs).firstOrNull { it.username == convo }?.calls ?: 0
                            Text(
                                "${Engine.nameOf(convo)} (@$convo) در مخاطبان شما نیست" + (if (reqState == "declined") " و این درخواست را رد کرده‌اید" else "") + "." +
                                    (if (calls > 0) " 📞 $calls تماس بی‌پاسخ." else "") + " با پاسخ دادن یا «پذیرفتن» به هم وصل می‌شوید.",
                                fontSize = 13.sp
                            )
                            var confirmBlock by remember { mutableStateOf(false) }
                            Row {
                                TextButton(onClick = { scope.launch { error = Engine.contactAction("respond", convo, true).first } }) { Text("پذیرفتن") }
                                if (reqState == "in") TextButton(onClick = { scope.launch { error = Engine.contactAction("respond", convo, false).first; if (error == null) onBack() } }) { Text("رد") }
                                TextButton(onClick = { confirmBlock = true }) { Text("مسدود", color = MaterialTheme.colorScheme.error) }
                            }
                            if (confirmBlock) AlertDialog(
                                onDismissRequest = { confirmBlock = false },
                                title = { Text("مسدود کردن") },
                                text = { Text("${Engine.nameOf(convo)} دیگر نمی‌تواند به شما پیام بدهد یا زنگ بزند. بعداً از «درخواست‌ها» می‌شود رفع مسدودی کرد.") },
                                confirmButton = { TextButton(onClick = { confirmBlock = false; scope.launch { error = Engine.contactAction("block", convo).first; if (error == null) onBack() } }) { Text("مسدود", color = MaterialTheme.colorScheme.error) } },
                                dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text("انصراف") } }
                            )
                        }
                    }
                }
            }
            if (pinnedId != null && !searching) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().clickable { jumpTo = pinnedId }) {
                    Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(34.dp).background(MaterialTheme.colorScheme.primary))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text("پیام سنجاق‌شده", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(pinnedMsg?.let { U.preview(it) } ?: "…", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { scope.launch { error = Engine.pinMessage(convo, null) } }) {
                            Icon(Icons.Default.Close, contentDescription = "برداشتن پین")
                        }
                    }
                }
            }
            // 1.29: messages of mine waiting to go out here
            if (schedHere.isNotEmpty() && !searching) {
                val failed = schedHere.count { it.failed != null }
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().clickable { schedSheet = true }) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (failed > 0) SIcons.error else SIcons.schedule, null, tint = if (failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${U.fa(schedHere.size)} پیام زمان‌دار" + (if (failed > 0) " · ${U.fa(failed)} ارسال نشد" else " · نزدیک‌ترین: " + U.faDigits(U.fullDate(schedHere.minOf { it.at }))),
                            fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text("مدیریت", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (results != null && results.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    // 1.28
                    Box(Modifier.padding(24.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))) {
                        EmptyState(SIcons.search, "چیزی پیدا نشد", "کلمهٔ دیگری را امتحان کنید.")
                    }
                }
            } else if (results == null && rowsList.isEmpty() && saved) {
                // 1.29: what «پیام‌های ذخیره‌شده» is for
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.padding(32.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 24.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(SIcons.bookmark, null, tint = Color.White, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(Engine.SAVED_TITLE, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• یادداشت، فایل و عکس برای خودتان بفرستید\n• پیام‌ها را با «فوروارد» یا «ذخیره» اینجا نگه دارید\n• روی همهٔ دستگاه‌هایتان هست و بعد از ۹۰ روز پاک نمی‌شود",
                            color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp
                        )
                    }
                }
            } else if (results == null && rowsList.isEmpty() && !isGroup && writeBlock == null && canSend) {
                // 1.28: a new chat with nobody's words yet: a card that offers to say hello with one tap
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.padding(32.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.22f))
                            .clickable { Ui.tick(haptic); Engine.sendText(convo, "سلام 👋", null) }.padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("هنوز پیامی نیست", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("برای شروع، یک سلام بفرستید", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Text("👋", fontSize = 64.sp)
                        Text("سلام بفرست", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            } else Box(Modifier.weight(1f).fillMaxWidth()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, LocalOpenMention provides openMention, LocalMediaActions provides mediaActions) {
                    LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true) {
                        items(rowsList.size, key = { i -> val x = rowsList[i]; if (x is Msg) x.id else "d$x" }) { i ->
                            val it = rowsList[i]
                            if (it is Msg) {
                                // 1.9: the tail goes on the last bubble of a run (the list is reversed: i - 1 is newer)
                                val newer = rowsList.getOrNull(i - 1)
                                val tail = !(newer is Msg && newer.mine == it.mine && newer.sender == it.sender && newer.type != "call")
                                // 1.28: messages in a run sit close together, a new sender starts with a little gap
                                val older = rowsList.getOrNull(i + 1)
                                val first = !(older is Msg && older.mine == it.mine && older.sender == it.sender && older.type != "call" && it.type != "call")
                                Box(Modifier.animateItem().flyIn(it)) { Bubble(first = first,
                                    m = it, group = isGroup && !chan, tail = tail,
                                    views = if (chan) Engine.viewsOf(it, chanViews) else -1,
                                    signer = if (chan && group?.sign == true && it.type != "call") Engine.nameOf(it.sender) else null, progress = progress[it.id], failure = failures[it.id],
                                    pinned = pinnedId == it.id, tick = if (chan) null else Engine.tickOf(it, receipts).also { hideSeen },
                                    onReact = { e -> react(it, e) }, onMoreReactions = { reactFor = it },
                                    onReactors = { reactorsOf = it }, onSeenBy = { seenBy = it },
                                    onImage = { p -> viewer = p to it },
                                    onReply = { replyTo = it },
                                    onPin = { scope.launch { error = Engine.pinMessage(convo, if (pinnedId == it.id) null else it.id) } },
                                    onRetry = { Engine.retry(it) },
                                    onDelete = { Engine.deleteLocal(it) },
                                    selecting = selected.isNotEmpty(), selected = it.id in selected,
                                    onSelect = { if (it.id in selected) selected.remove(it.id) else if ((it.id > 0 && it.status == 0) || it.type == "call") selected.add(it.id) },
                                    onEdit = { editing = it; replyTo = null; text = it.text; field = TextFieldValue(it.text, TextRange(it.text.length)) },
                                    onForward = { forwarding = listOf(it) },
                                    onSave = if (feats.saved && !saved && it.type != "call") ({ Engine.forward(listOf(it), listOf(Engine.me), false); Toast.makeText(ctxForToast, "در پیام‌های ذخیره‌شده نگه داشته شد", Toast.LENGTH_SHORT).show() }) else null,
                                    onInfo = { info = it },
                                    onDeleteAll = { deleteAll = it },
                                    canPin = !modGroup || group?.manages == true,
                                    modDelete = modGroup && group?.manages == true && !it.mine && it.type != "call"
                                ) }
                            } else {
                                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).animateItem(), contentAlignment = Alignment.Center) {
                                    Text(
                                        it.toString(), fontSize = 12.5.sp, color = Color.White, fontWeight = FontWeight.Medium,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF1E3228).copy(alpha = 0.38f)).padding(horizontal = 12.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                // 1.29: «@» jumps to the messages that mention me, oldest first
                if (pendingMentions.isNotEmpty() && results == null) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = if (!atBottom) 72.dp else 14.dp).size(48.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface).clickable {
                                val id = pendingMentions.removeAt(0)
                                jumpTo = id
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(SIcons.at, contentDescription = "منشن‌ها", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                        Box(
                            Modifier.align(Alignment.TopEnd).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp, vertical = 1.dp)
                        ) { Text(U.fa(pendingMentions.size), color = Color.White, fontSize = 11.sp) }
                    }
                }
                if (!atBottom && results == null) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(14.dp).size(48.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface).clickable {
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(SIcons.arrowDown, contentDescription = "پایین گفتگو", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                        if (missed > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp, vertical = 1.dp)
                            ) { Text(U.fa(missed), color = Color.White, fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (selected.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selected.clear() }) { Icon(Icons.Default.Close, contentDescription = "لغو انتخاب") }
                        Text("${U.fa(selected.size)} پیام انتخاب شد", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        val fw = allMsgs.filter { m -> m.id in selected && m.id > 0 && m.type != "call" }
                        if (fw.isNotEmpty()) TextButton(onClick = { forwarding = fw }) { Text("فوروارد") }
                        // 1.27: delete the selected messages / call lines from this device
                        TextButton(onClick = { deleteSel = true }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            if (sending || locating) {
                Text(if (locating) "در حال پیدا کردن موقعیت مکانی…" else "در حال آماده‌سازی فایل…", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).clickable { error = null })
            }
            editing?.let { e ->
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(34.dp).background(MaterialTheme.colorScheme.primary))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text("ویرایش پیام", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(e.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { editing = null; text = "" }) { Icon(Icons.Default.Close, contentDescription = "لغو ویرایش") }
                    }
                }
            }
            replyTo?.let { r ->
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(34.dp).background(MaterialTheme.colorScheme.primary))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text("پاسخ به ${Engine.nameOf(r.sender)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(U.preview(r), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTo = null }) { Icon(Icons.Default.Close, contentDescription = "لغو") }
                    }
                }
            }
            if (writeBlock != null) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        writeBlock, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(14.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            } else if (!canSend) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "شما اجازه‌ی شروع گفتگو با این کاربر را ندارید؛ فقط می‌توانید به پیام‌های او پاسخ دهید.",
                        fontSize = 13.sp, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            } else Surface(color = if (emojiOpen) MaterialTheme.colorScheme.surface else Color.Transparent, modifier = Modifier.fillMaxWidth()) {
              Column {
                // 1.29: «@» in a group offers its members
                val mq = if (isGroup && !chan && editing == null && recorder == null) mentionQuery(text) else null
                if (mq != null) MentionPopup(convo, mq) { u ->
                    val t = applyMention(text, u)
                    text = t; field = TextFieldValue(t, TextRange(t.length))
                }
                // 1.28: a floating round text field (emoji inside on the right, attach inside on the left) and a filled
                // round voice / send button that swaps between the two with a small animation
                Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                  val rec = recorder
                  // 1.13: send / voice button on the right (the start side in RTL), under a right thumb
                  val micMode = rec != null || (text.isBlank() && editing == null && reqState != "out")
                  val btnColor by animateColorAsState(if (rec != null) Color(0xFFE53935) else MaterialTheme.colorScheme.primary, label = "sendBg")
                  val sendSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                  if (rec != null && recLocked) {
                    Box(
                        Modifier.size(50.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                            .clickable { Ui.tick(haptic); finishRec(true) },
                        contentAlignment = Alignment.Center
                    ) { Icon(SIcons.send, contentDescription = "ارسال پیام صوتی", tint = Color.White, modifier = Modifier.size(22.dp)) } // 1.13: points right
                  } else if (micMode) {
                    Box(
                        Modifier.size(50.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                            .background(btnColor)
                            .pointerInput(convo) {
                                val cancelPx = 90.dp.toPx()
                                val lockPx = 70.dp.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    if (!onRecStart()) return@awaitEachGesture
                                    Ui.press(haptic)
                                    down.consume()
                                    var result = 1 // 1 = send, 0 = cancel, 2 = locked
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) { ch.consume(); break }
                                        val d = ch.position - down.position
                                        recDrag = d.x
                                        if (kotlin.math.abs(d.x) > cancelPx) { result = 0; break }
                                        if (-d.y > lockPx) { result = 2; break }
                                        ch.consume()
                                    }
                                    Ui.tick(haptic)
                                    onRecEnd(result)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val pulse by animateFloatAsState(if (rec != null) 1.15f else 1f, label = "micPulse")
                        Icon(SIcons.mic, contentDescription = "پیام صوتی", tint = Color.White, modifier = Modifier.size(24.dp).scale(pulse))
                    }
                  } else
                    Box(
                        // 1.30: the send key springs under the finger
                        Modifier.size(50.dp).springPress(sendSrc, 0.86f).shadow(3.dp, CircleShape).clip(CircleShape).background(btnColor)
                            .combinedClickable(interactionSource = sendSrc, indication = androidx.compose.material3.ripple(), enabled = text.isNotBlank(), onLongClick = {
                                // 1.29: hold the send key for «ارسال بی‌صدا» / «ارسال زمان‌دار»
                                if (editing == null && reqState != "out" && (!saved || feats.sched)) { Ui.press(haptic); sendMenu = true }
                            }) {
                                val t = text.trim()
                                val e = editing
                                if (e != null) {
                                    editing = null; text = ""
                                    if (t != e.text) scope.launch { error = Engine.editMessage(e, t) }
                                } else {
                                    val r = replyTo
                                    text = ""; replyTo = null
                                    Engine.sendText(convo, t, r)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        DropdownMenu(expanded = sendMenu, onDismissRequest = { sendMenu = false }) {
                            if (!saved) DropdownMenuItem(leadingIcon = { Icon(SIcons.bellOff, null) }, text = { Text("ارسال بی‌صدا") }, onClick = {
                                sendMenu = false
                                val t = text.trim(); val r = replyTo
                                if (t.isNotEmpty()) { text = ""; replyTo = null; Engine.sendText(convo, t, r, silent = true) }
                            })
                            if (feats.sched) DropdownMenuItem(leadingIcon = { Icon(SIcons.schedule, null) }, text = { Text(if (saved) "یادآوری در زمان دلخواه" else "ارسال زمان‌دار") }, onClick = { sendMenu = false; schedPick = false })
                            if (feats.sched && !saved) DropdownMenuItem(leadingIcon = { Icon(SIcons.clock, null) }, text = { Text("زمان‌دار و بی‌صدا") }, onClick = { sendMenu = false; schedPick = true })
                        }
                        // 1.28: the plane pops in when the first letter is typed
                        val pop = remember { Animatable(0.6f) }
                        LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
                        Icon(if (editing != null) SIcons.check else SIcons.send, contentDescription = "ارسال", tint = Color.White, modifier = Modifier.size(22.dp).scale(pop.value))
                    }
                  Spacer(Modifier.width(6.dp))
                  if (rec != null) {
                    // recording: elapsed time and how to cancel / lock
                    val blink by produceState(1f, rec) { while (true) { delay(500); value = if (value > 0.5f) 0.25f else 1f } }
                    Row(
                        Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE53935).copy(alpha = blink)))
                        Spacer(Modifier.width(8.dp))
                        Text(U.dur(recElapsed), fontSize = 16.sp)
                        Spacer(Modifier.weight(1f))
                        if (recLocked) TextButton(onClick = { finishRec(false) }) { Text("لغو", color = MaterialTheme.colorScheme.error) }
                        else Text(
                            "برای لغو به کنار بکشید · برای قفل بالا",
                            fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface.copy(alpha = (0.6f - kotlin.math.abs(recDrag) / 400f).coerceAtLeast(0.15f))
                        )
                    }
                  } else {
                    FinishChatKeyboardOpening(inputTouch, enabled = !emojiOpen)
                    TextField(
                        // keep the cursor/selection so emoji go where the cursor is; `text` stays the source of truth
                        value = if (field.text == text) field else TextFieldValue(text, TextRange(text.length)),
                        onValueChange = {
                            if (it.text.length <= 4000) {
                                if (it.text != text && it.text.isNotEmpty() && editing == null) Engine.sendTyping(convo)
                                field = it; text = it.text
                            }
                        },
                        placeholder = { Text("پیام") }, interactionSource = inputTouch,
                        shape = RoundedCornerShape(25.dp), maxLines = 5,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent
                        ),
                        leadingIcon = {
                            IconButton(onClick = {
                                if (emojiOpen) { emojiOpen = false; inputFocus.requestFocus(); keyboard?.show() }
                                else { keyboard?.hide(); emojiOpen = true }
                            }) {
                                Icon(if (emojiOpen) SIcons.keyboard else SIcons.smile, contentDescription = if (emojiOpen) "صفحه‌کلید" else "ایموجی و استیکر",
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                            }
                        },
                        trailingIcon = if (reqState == "out") null else ({
                            Box {
                                IconButton(onClick = { attachMenu = true }) {
                                    Icon(SIcons.attach, contentDescription = "پیوست", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), modifier = Modifier.rotate(45f))
                                }
                                DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }) {
                                    DropdownMenuItem(leadingIcon = { Icon(SIcons.image, null, tint = Color(0xFF2A73C9)) }, text = { Text("عکس از گالری") }, onClick = { attachMenu = false; pickImage.launch("image/*") })
                                    DropdownMenuItem(leadingIcon = { Icon(SIcons.camera, null, tint = Color(0xFFE5534B)) }, text = { Text("عکس با دوربین") }, onClick = { attachMenu = false; openCamera() })
                                    DropdownMenuItem(leadingIcon = { Icon(SIcons.file, null, tint = Color(0xFF7352C7)) }, text = { Text("فایل") }, onClick = { attachMenu = false; pickFile.launch("*/*") })
                                    DropdownMenuItem(leadingIcon = { Icon(SIcons.location, null, tint = Color(0xFF43A047)) }, text = { Text("موقعیت مکانی") }, onClick = { attachMenu = false; shareLocation() })
                                }
                            }
                        }),
                        modifier = Modifier.weight(1f).shadow(1.dp, RoundedCornerShape(25.dp)).focusRequester(inputFocus)
                    )
                  }
                }
                if (emojiOpen && recorder == null) EmojiStickerPanel(onEmoji = { e ->
                    val cur = if (field.text == text) field else TextFieldValue(text, TextRange(text.length))
                    val a = minOf(cur.selection.start, cur.selection.end).coerceIn(0, text.length)
                    val b = maxOf(cur.selection.start, cur.selection.end).coerceIn(0, text.length)
                    val t = text.substring(0, a) + e + text.substring(b)
                    if (t.length <= 4000) { text = t; field = TextFieldValue(t, TextRange(a + e.length)) }
                }, onSticker = { k, fx ->
                    // 1.10: a sticker goes out at once (like Telegram); a reply in progress goes with it
                    val r = replyTo
                    replyTo = null
                    Engine.sendSticker(convo, k, r, fx)
                    // 1.22: held = full-screen effect, played here at once (the other side plays it when they see it)
                    if (fx) { emojiOpen = false; if (Prefs.stickerFx) StickerFx.start(k.id, 0L, mine = true) }
                })
              }
            }
        }
    }
    StickerFxOverlay() // 1.22: the full-screen sticker effect, above everything in the chat
    }

    viewer?.let { (p, vm) -> ImageViewer(p, MediaSave.refOf(vm, p)) { viewer = null } }
    forwarding?.let { list ->
        ForwardDialog(list.size, onClose = { forwarding = null }) { targets, hide ->
            Engine.forward(list, targets, hide)
            forwarding = null
            selected.clear()
            if (targets.size == 1 && targets[0] != convo) Toast.makeText(ctxForToast, "فوروارد شد به ${Engine.titleOf(targets[0])}", Toast.LENGTH_SHORT).show()
        }
    }
    info?.let { MessageInfoDialog(it) { info = null } }
    if (schedSheet) ScheduledSheet(convo, onClose = { schedSheet = false })
    schedPick?.let { silent ->
        SchedulePickerDialog(feats.schedDays, null, if (saved) "یادآوری" else "ارسال زمان‌دار", onClose = { schedPick = null }) { at ->
            schedPick = null
            val t = text.trim(); val r = replyTo
            if (t.isNotEmpty()) scope.launch {
                val err = Engine.scheduleText(convo, t, r, at, silent)
                if (err == null) { text = ""; replyTo = null; Toast.makeText(ctxForToast, "برای " + U.faDigits(U.fullDate(at)) + " تنظیم شد", Toast.LENGTH_SHORT).show() }
                else error = err
            }
        }
    }
    if (clearChat) ClearChatDialog(convo, onClose = { clearChat = false }) { clearChat = false; onBack() }
    if (deleteSel) {
        val n = selected.size
        AlertDialog(
            onDismissRequest = { deleteSel = false },
            title = { Text("حذف ${U.fa(n)} مورد") },
            text = { Text("موارد انتخاب‌شده فقط از این دستگاه پاک می‌شوند.") },
            confirmButton = { TextButton(onClick = {
                deleteSel = false
                allMsgs.filter { m -> m.id in selected }.forEach { m -> Engine.deleteLocal(m) }
                selected.clear()
            }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteSel = false }) { Text("انصراف") } }
        )
    }
    deleteAll?.let { m ->
        AlertDialog(
            onDismissRequest = { deleteAll = null },
            title = { Text("حذف برای همه") },
            text = { Text("این پیام برای همهٔ اعضای گفتگو حذف می‌شود و برنمی‌گردد.") },
            confirmButton = { TextButton(onClick = { deleteAll = null; scope.launch { error = Engine.deleteForAll(m) } }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteAll = null }) { Text("انصراف") } }
        )
    }
    if (showProfile) ContactProfileDialog(convo) { showProfile = false }
    if (showGroupInfo) GroupInfoScreen(convo, onClose = { showGroupInfo = false }, onOpenUser = { u -> showGroupInfo = false; onOpenUser(u) }, onLeft = { showGroupInfo = false; onBack() })
    reactFor?.let { m -> ReactionPickerDialog(onClose = { reactFor = null }) { e -> reactFor = null; react(m, e) } }
    reactorsOf?.let { m ->
        val fresh = remember(tick, m.id) { Engine.db.get(m.id) ?: m }
        ReactorsDialog(fresh, onClose = { reactorsOf = null }) { reactorsOf = null; react(fresh, null) }
    }
    seenBy?.let { m -> SeenByDialog(m) { seenBy = null } }
    locConfirm?.let { l ->
        AlertDialog(
            onDismissRequest = { locConfirm = null },
            title = { Text("ارسال موقعیت مکانی") },
            text = {
                Text(
                    "موقعیت فعلی شما (" + GeoLocation.coords(l) + (if (l.acc > 0) "، دقت حدود ${l.acc} متر" else "") + ") برای " +
                        Engine.titleOf(convo) + " فرستاده شود؟ فقط همین یک نقطه، رمزنگاری‌شده، فرستاده می‌شود."
                )
            },
            confirmButton = { TextButton(onClick = { locConfirm = null; Engine.sendLocation(convo, l, replyTo); replyTo = null }) { Text("ارسال") } },
            dismissButton = { TextButton(onClick = { locConfirm = null }) { Text("انصراف") } }
        )
    }
    if (showKeys) KeysDialog(if (isGroup) (group?.members ?: users.map { it.username }).filter { it != Engine.me } else listOf(convo)) { showKeys = false }
}

@Composable
private fun ProgressBar(p: Float, modifier: Modifier = Modifier) {
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.Gray.copy(alpha = 0.3f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0.02f, 1f)).background(MaterialTheme.colorScheme.primary))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(
    m: Msg, group: Boolean, progress: Float?, tail: Boolean = true, failure: String?, pinned: Boolean, first: Boolean = true,
    onImage: (String) -> Unit, onReply: () -> Unit, onPin: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit,
    selecting: Boolean = false, selected: Boolean = false, onSelect: () -> Unit = {}, onEdit: () -> Unit = {},
    onForward: () -> Unit = {}, onInfo: () -> Unit = {}, onDeleteAll: () -> Unit = {}, onSave: (() -> Unit)? = null,
    /** "sent" / "delivered" / "seen" for my messages */
    tick: String? = null, onReact: (String?) -> Unit = {}, onMoreReactions: () -> Unit = {},
    onReactors: () -> Unit = {}, onSeenBy: () -> Unit = {},
    /** 1.20: in a user group only its owner/admins pin, and they may delete other people's messages */
    canPin: Boolean = true, modDelete: Boolean = false,
    /** 1.21: in a channel, how many members saw the post (-1 = not a channel) and the author's signature */
    views: Int = -1, signer: String? = null
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val dark = Look.dark()
    val bg = if (m.mine) (if (dark) Color(0xFF2B5278) else Color(0xFFEFFDDE)) else (if (dark) Color(0xFF182533) else Color.White)
    val fg = if (dark) Color(0xFFF5F5F5) else Color(0xFF111111)
    // 1.10.1: time and the "sent" tick are grey; delivered ✓ and seen ✓✓ are blue
    val sub = if (m.mine && !dark) Color(0xFF8A969F) else fg.copy(alpha = 0.55f)
    var menu by remember { mutableStateOf(false) }
    var touchAt by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var bubbleH by remember { mutableStateOf(0) }
    var playVideo by remember { mutableStateOf<String?>(null) }
    playVideo?.let { p -> VideoPlayerDialog(p, m.fileName, MediaSave.refOf(m, p)) { playVideo = null } }
    val textSize by Prefs.textSize.collectAsState()
    val autoAllowed = remember(m.id) { Prefs.autoDownloadAllowed(ctx) }
    val autoImage = m.type == "image" && m.localPath == null && m.fileId != null && m.size <= 25L * 1024 * 1024 && autoAllowed
    val autoVoice = m.type == "voice" && m.localPath == null && m.fileId != null && autoAllowed
    val tickBlue = if (dark) Color(0xFF72C8FF) else Color(0xFF2A9BF0)
    val reactable = m.id > 0 && m.status == 0 && m.type != "call" && m.text != LOCKED_TEXT
    val bigEmoji = remember(m.text, m.type, m.replyId) { (m.type == "text" && m.replyId == 0L && Emoji.onlyEmojiCount(m.text) > 0) || m.type == "sticker" }
    var showPack by remember { mutableStateOf<String?>(null) }
    showPack?.let { StickerPackDialog(it) { showPack = null } }
    val stickerGone by Stickers.gone.collectAsState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    LaunchedEffect(m.id, m.localPath) {
        if (autoImage || autoVoice) Engine.downloadMedia(m)
    }

    // 1.28: drag a message to the left to answer it (a short buzz when far enough; let go = reply)
    val swipe = remember(m.id) { Animatable(0f) }
    val canSwipe = !selecting && m.status == 0 && m.id > 0 && m.type != "call" && m.text != LOCKED_TEXT
    val trigger = with(density) { 60.dp.toPx() }
    val maxPull = with(density) { 84.dp.toPx() }
    Box(Modifier.fillMaxWidth()
        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
        .then(if (selecting) Modifier.clickable(onClick = onSelect) else Modifier)
        .pointerInput(m.id, canSwipe) {
            if (!canSwipe) return@pointerInput
            var armed = false
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (armed) onReply()
                    armed = false
                    scope.launch { swipe.animateTo(0f, spring(dampingRatio = 0.7f)) }
                },
                onDragCancel = { armed = false; scope.launch { swipe.animateTo(0f) } }
            ) { ch, d ->
                val v = (swipe.value + d).coerceIn(-maxPull, 0f)
                if (v != swipe.value) ch.consume()
                scope.launch { swipe.snapTo(v) }
                if (!armed && v <= -trigger) { armed = true; Ui.tick(haptic) } else if (armed && v > -trigger) armed = false
            }
        }
    ) {
    if (swipe.value < -4f) {
        val k = (-swipe.value / trigger).coerceIn(0f, 1f)
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(32.dp).scale(0.6f + 0.4f * k).alpha(k)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) { Icon(SIcons.reply, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
    }
    Row(
        Modifier.fillMaxWidth()
            .offset { IntOffset(swipe.value.roundToInt(), 0) }
            .padding(start = 4.dp, end = 4.dp, top = if (first) 5.dp else 1.dp, bottom = 1.dp),
        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start
    ) {
        Box {
            Surface(
                color = if (bigEmoji) Color.Transparent else bg,
                shape = if (bigEmoji) RoundedCornerShape(14.dp) else BubbleShape(m.mine, tail),
                shadowElevation = if (bigEmoji) 0.dp else 1.dp,
                // 1.30: the long-press menu opens where the finger is
                modifier = Modifier.widthIn(max = 300.dp)
                    .onSizeChanged { bubbleH = it.height }
                    .pointerInput(Unit) { awaitEachGesture { touchAt = awaitFirstDown(requireUnconsumed = false).position } }
                    .combinedClickable(
                    onClick = { if (selecting) onSelect() },
                    onLongClick = { if (selecting) onSelect() else { Ui.press(haptic); menu = true } }
                )
            ) {
                Column(Modifier.padding(start = if (m.mine || bigEmoji) 10.dp else 16.dp, end = if (m.mine && !bigEmoji) 16.dp else 10.dp, top = 6.dp, bottom = 6.dp)) {
                    if (group && !m.mine) {
                        Text(Engine.nameOf(m.sender), color = U.colorFor(m.sender), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    if (m.fwFrom != null) {
                        Text(
                            "فوروارد از " + (Engine.users.value.firstOrNull { it.username == m.fwFrom }?.displayName?.takeIf { it.isNotBlank() } ?: m.fwName?.takeIf { it.isNotBlank() } ?: m.fwFrom),
                            color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (m.replyId != 0L) {
                        Row(Modifier.padding(vertical = 3.dp).height(IntrinsicSize.Min)) {
                            Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                            Column(Modifier.padding(start = 6.dp)) {
                                Text(Engine.nameOf(m.replyUser ?: ""), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(m.replyText ?: "", color = sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    when (m.type) {
                        "image" -> {
                            ImageContent(m, progress, autoImage, onImage, onLong = { if (selecting) onSelect() else menu = true })
                            if (m.status == 1 && progress != null) ProgressBar(progress, Modifier.width(240.dp).padding(top = 4.dp))
                        }
                        "file" -> {
                            val ext = (m.fileName ?: "").substringAfterLast('.', "FILE")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                    Text(ext.take(4).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.padding(horizontal = 8.dp)) {
                                    Text(m.fileName ?: "file", color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 170.dp), fontSize = 14.sp)
                                    Text(U.size(m.size), color = sub, fontSize = 12.sp)
                                }
                                if (m.status == 0) {
                                    val waiting by Engine.waitingDownloads.collectAsState()
                                    if (progress != null) {
                                        Text(U.fa((progress * 100).toInt()) + "٪", color = sub, fontSize = 12.sp)
                                    } else if (m.id in waiting) {
                                        // 1.8: cut off by the network; continues by itself from where it stopped
                                        Text("⏸ ادامه بعد از اتصال", color = sub, fontSize = 12.sp, modifier = Modifier.clickable { Engine.resumeDownloads() })
                                    } else {
                                        // 1.7: videos play in Sepan's own player, no "open with…" menu
                                        val isVideo = (m.mime ?: "").startsWith("video/")
                                        TextButton(onClick = {
                                            scope.launch {
                                                val p = Engine.downloadMedia(m)
                                                if (p != null) { if (isVideo) playVideo = p else openFile(ctx, p, m.mime) }
                                                else Toast.makeText(ctx, if (m.id in Engine.waitingDownloads.value) "دریافت قطع شد؛ با برگشتن اینترنت خودش از همان‌جا ادامه می‌دهد" else "دریافت فایل ناموفق بود", Toast.LENGTH_SHORT).show()
                                            }
                                        }) { Text(if (isVideo) (if (m.localPath != null) "▶ پخش" else "▶ دانلود و پخش") else if (m.localPath != null) "باز کردن" else "دانلود") }
                                    }
                                }
                            }
                            if (progress != null) ProgressBar(progress, Modifier.fillMaxWidth().padding(top = 4.dp))
                        }
                        "voice" -> VoiceContent(m, progress, sub)
                        "location" -> m.loc?.let { LocationContent(it, fg, sub) } ?: Text(m.text, color = fg, fontSize = textSize.sp)
                        "sticker" -> if (m.stk != null) StickerContent(m) else Text(m.text, color = fg, fontSize = textSize.sp)
                        "call" -> Text(m.text, color = sub, fontSize = 14.sp)
                        else -> if (bigEmoji) BigEmoji(m.text, m.id, textSize * 2) else MentionText(m.text, fg, textSize.sp, LocalOpenMention.current)
                    }
                    val rx = remember(m.reactions) { Engine.reactionsOf(m) }
                    if (rx.isNotEmpty()) {
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for ((e, us) in rx) {
                                val mineR = Engine.me in us
                                Box(
                                    Modifier.clip(RoundedCornerShape(12.dp))
                                        .background(if (mineR) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .clickable(enabled = !selecting) { onReactors() }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) { Text(e + if (us.size > 1) " ${U.fa(us.size)}" else "", fontSize = 14.sp, color = if (mineR) Color.White else fg) }
                            }
                        }
                    }
                    if (m.status == 2) {
                        Text(failure ?: "ارسال نشد", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        TextButton(onClick = onRetry) { Text("تلاش دوباره") }
                    }
                    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                        if (pinned) Icon(SIcons.pin, null, tint = sub, modifier = Modifier.size(12.dp).padding(end = 2.dp))
                        if (signer != null) Text("$signer · ", color = sub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                        if (views >= 0 && m.id > 0) {
                            Icon(SIcons.eye, null, tint = sub, modifier = Modifier.size(13.dp).padding(end = 2.dp))
                            Text(U.fa(views) + " · ", color = sub, fontSize = 11.sp)
                        }
                        if (m.edited > 0) {
                            val sameDay = U.dayKey(m.edited) == U.dayKey(m.ts)
                            Text("ویرایش‌شده " + (if (sameDay) "" else U.day(m.edited) + " ") + U.time(m.edited) + " · ", color = sub, fontSize = 11.sp)
                        }
                        Text(U.time(m.ts), color = sub, fontSize = 11.sp)
                        if (m.mine && m.type != "call") {
                            // 1.28: real tick icons (same colours: grey sent, blue delivered and seen)
                            val tm = Modifier.padding(start = 3.dp).size(15.dp)
                            when (m.status) {
                                1 -> Icon(SIcons.clock, "در حال ارسال", tint = sub, modifier = Modifier.padding(start = 3.dp).size(12.dp))
                                2 -> Icon(SIcons.error, "ارسال نشد", tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 3.dp).size(13.dp))
                                else -> when (tick) {
                                    "seen" -> Icon(SIcons.doneAll, "دیده شد", tint = tickBlue, modifier = tm)
                                    "delivered" -> Icon(SIcons.check, "رسید", tint = tickBlue, modifier = tm)
                                    else -> Icon(SIcons.check, "فرستاده شد", tint = sub, modifier = tm)
                                }
                            }
                        }
                    }
                }
            }
            // 1.27: a call line can be selected and deleted (it lives only on this device)
            val menuAt = with(LocalDensity.current) { DpOffset(touchAt.x.toDp(), (touchAt.y - bubbleH).toDp()) }
            if (m.type == "call") DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, offset = menuAt) {
                DropdownMenuItem(text = { Text("انتخاب") }, onClick = { menu = false; onSelect() })
                DropdownMenuItem(text = { Text("حذف") }, onClick = { menu = false; onDelete() })
            } else DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, offset = menuAt) {
                if (reactable) {
                    val myR = m.reactions[Engine.me]
                    Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (e in Engine.QUICK_REACTIONS) {
                            Box(
                                Modifier.clip(CircleShape).background(if (e == myR) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { menu = false; onReact(if (e == myR) null else e) }.size(40.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(e, fontSize = 22.sp) }
                        }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { menu = false; onMoreReactions() }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "واکنش‌های بیشتر") }
                    }
                }
                if (m.status == 0) DropdownMenuItem(text = { Text("پاسخ") }, onClick = { menu = false; onReply() })
                if (Engine.canEdit(m)) DropdownMenuItem(text = { Text("ویرایش") }, onClick = { menu = false; onEdit() })
                if (m.status == 0 && m.id > 0) DropdownMenuItem(text = { Text("فوروارد") }, onClick = { menu = false; onForward() })
                // 1.29
                if (onSave != null && m.status == 0 && m.id > 0) DropdownMenuItem(text = { Text("ذخیره در پیام‌های ذخیره‌شده") }, onClick = { menu = false; onSave() })
                if (m.status == 0 && m.id > 0) DropdownMenuItem(text = { Text("انتخاب") }, onClick = { menu = false; onSelect() })
                if (m.status == 0 && m.fileId != null && m.type in MEDIA_TYPES) {
                    val media = LocalMediaActions.current
                    val galleryOk = m.type == "image" || MediaSave.isGalleryType(m.mime)
                    if (media != null) {
                        if (galleryOk) DropdownMenuItem(text = { Text("ذخیره در گالری") }, onClick = { menu = false; media.withMsg(m) { media.gallery(it) } })
                        DropdownMenuItem(text = { Text("ذخیره در…") }, onClick = { menu = false; media.withMsg(m) { media.saveAs(it) } })
                        DropdownMenuItem(text = { Text("اشتراک‌گذاری") }, onClick = { menu = false; media.withMsg(m) { media.share(it) } })
                    }
                }
                if (m.type == "text") DropdownMenuItem(text = { Text("کپی") }, onClick = { menu = false; clipboard.setText(AnnotatedString(m.text)) })
                m.stk?.let { k ->
                    DropdownMenuItem(text = { Text(if (Stickers.isFav(k.id)) "برداشتن از علاقه‌مندی‌ها" else "⭐ افزودن به علاقه‌مندی‌ها") }, onClick = {
                        menu = false
                        val fav = Stickers.toggleFav(k)
                        Toast.makeText(ctx, if (fav) "به علاقه‌مندی‌ها اضافه شد ⭐" else "از علاقه‌مندی‌ها برداشته شد", Toast.LENGTH_SHORT).show()
                    })
                    if (k.id !in stickerGone) DropdownMenuItem(text = { Text("🎭 نمایش پک") }, onClick = { menu = false; showPack = k.p })
                }
                if (m.id > 0) DropdownMenuItem(text = { Text("اطلاعات پیام") }, onClick = { menu = false; onInfo() })
                if (group && m.mine && m.id > 0 && m.status == 0) DropdownMenuItem(text = { Text("دیده شده توسط…") }, onClick = { menu = false; onSeenBy() })
                if (canPin && m.status == 0 && m.id > 0) DropdownMenuItem(text = { Text(if (pinned) "برداشتن پین" else "پین کردن") }, onClick = { menu = false; onPin() })
                if (m.status == 2) DropdownMenuItem(text = { Text("تلاش دوباره") }, onClick = { menu = false; onRetry() })
                if ((m.mine || modDelete) && m.status == 0 && m.id > 0) DropdownMenuItem(
                    text = { Text(if (m.mine) "حذف برای همه" else "حذف برای همه (مدیر گروه)", color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDeleteAll() }
                )
                DropdownMenuItem(
                    text = { Text(if (m.status != 0) "لغو ارسال" else "حذف (فقط برای من)") },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
    }
}

/** Play button, waveform (tap to jump) and length of a voice message. */
@Composable
private fun VoiceContent(m: Msg, progress: Float?, sub: Color) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ps by VoicePlayer.state.collectAsState()
    val current = ps.id == m.id
    val playing = current && ps.playing
    val total = if (current && ps.dur > 0) ps.dur else m.dur
    val frac = if (current && total > 0) (ps.pos.toFloat() / total).coerceIn(0f, 1f) else 0f
    val accent = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(accent).clickable {
                val p = m.localPath
                if (p != null && File(p).exists()) VoicePlayer.toggle(m.id, p)
                else if (progress == null && m.fileId != null) scope.launch {
                    val path = Engine.downloadMedia(m)
                    if (path != null) VoicePlayer.toggle(m.id, path)
                    else Toast.makeText(ctx, "دریافت پیام صوتی ناموفق بود؛ دوباره بزنید", Toast.LENGTH_SHORT).show()
                }
            },
            contentAlignment = Alignment.Center
        ) {
            if (progress != null && m.localPath == null) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(if (playing) SIcons.pause else SIcons.play, contentDescription = if (playing) "توقف" else "پخش", tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column(Modifier.padding(start = 8.dp)) {
            val bars = if (m.wave.isNotEmpty()) m.wave else List(50) { 3 }
            Canvas(
                Modifier.width(160.dp).height(30.dp).pointerInput(m.id) {
                    detectTapGestures { o -> VoicePlayer.seek(m.id, o.x / size.width) }
                }
            ) {
                val n = bars.size
                val w = size.width / n
                val bw = (w * 0.62f).coerceAtLeast(1.5f)
                val minH = 2.dp.toPx()
                for (i in 0 until n) {
                    val h = maxOf(minH, bars[i] / 31f * size.height)
                    drawRoundRect(
                        color = if ((i + 0.5f) / n <= frac) accent else sub.copy(alpha = 0.45f),
                        topLeft = Offset(i * w + (w - bw) / 2, (size.height - h) / 2),
                        size = Size(bw, h), cornerRadius = CornerRadius(bw / 2, bw / 2)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(U.dur(if (current && ps.pos > 0) ps.pos else total), color = sub, fontSize = 11.sp)
                Spacer(Modifier.width(8.dp))
                // playback speed 1x -> 1.5x -> 2x (remembered for the next voice messages)
                val rate by VoicePlayer.rate.collectAsState()
                Text(
                    when (rate) { 1.5f -> "1.5×"; 2f -> "2×"; else -> "1×" },
                    color = if (rate != 1f) accent else sub, fontSize = 11.sp, fontWeight = if (rate != 1f) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, if (rate != 1f) accent else sub.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .clickable { VoicePlayer.cycleRate() }.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/** A shared location: tap opens it in the phone's map app (no map picture, so no request leaves the phone). */
@Composable
private fun LocationContent(l: Loc, fg: Color, sub: Color) {
    val ctx = LocalContext.current
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable { GeoLocation.openMap(ctx, l) }.padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFE53935)), contentAlignment = Alignment.Center) { Icon(SIcons.location, null, tint = Color.White) }
        Column(Modifier.padding(horizontal = 10.dp)) {
            Text("موقعیت مکانی", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(GeoLocation.coords(l) + if (l.acc > 0) " · ±${l.acc} م" else "", color = sub, fontSize = 12.sp)
            Text("باز کردن در نقشه", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageContent(m: Msg, progress: Float?, auto: Boolean, onImage: (String) -> Unit, onLong: () -> Unit) {
    val scope = rememberCoroutineScope()
    val bmp by produceState<ImageBitmap?>(null, m.localPath) {
        value = m.localPath?.let { p -> withContext(Dispatchers.IO) { decodeSampled(p, 900) } }
    }
    val ratio = if (m.w > 0 && m.h > 0) (m.w.toFloat() / m.h).coerceIn(0.5f, 2f) else 1f
    Box(
        Modifier.width(240.dp).aspectRatio(ratio).clip(RoundedCornerShape(12.dp))
            .background(if (bmp == null) shimmer() else SolidColor(Color.Transparent))
            // 1.12: a long press opens the message menu (reply, forward, save…), like every other message
            .combinedClickable(onLongClick = onLong) {
                if (m.localPath != null) onImage(m.localPath)
                else if (!auto && m.fileId != null && progress == null) scope.launch { Engine.downloadMedia(m) }
            },
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        // 1.28: the photo fades in; while it is on its way a shimmer and a ring that fills up
        val shown by animateFloatAsState(if (b != null) 1f else 0f, tween(250), label = "imgIn")
        if (b != null) Image(b, contentDescription = null, modifier = Modifier.fillMaxSize().alpha(shown), contentScale = ContentScale.Crop)
        else if (m.localPath == null && !auto && progress == null) Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(SIcons.download, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(U.size(m.size), color = Color.White, fontSize = 13.sp)
        }
        else Box(Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
            if (progress != null) {
                CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(40.dp), strokeWidth = 3.dp, color = Color.White, trackColor = Color.White.copy(alpha = 0.25f))
                Text(U.fa((progress * 100).toInt()) + "٪", fontSize = 10.sp, color = Color.White)
            } else CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp, color = Color.White)
        }
    }
}

/** Save / share actions of the open chat (1.12); hoisted so the pickers' results survive bubbles scrolling away. */
val LocalMediaActions = staticCompositionLocalOf<MediaActions?> { null }
private val MEDIA_TYPES = setOf("image", "file", "voice")

@Composable
fun ImageViewer(path: String, ref: MediaRef, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableStateOf(1f) }
        var off by remember { mutableStateOf(Offset.Zero) }
        val bmp by produceState<ImageBitmap?>(null, path) { value = withContext(Dispatchers.IO) { decodeSampled(path, 2000) } }
        Box(
            Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    off = if (scale > 1f) off + pan else Offset.Zero
                }
            },
            contentAlignment = Alignment.Center
        ) {
            val b = bmp
            if (b != null) {
                Image(
                    b, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = off.x, translationY = off.y)
                )
            } else CircularProgressIndicator(color = Color.White)
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                Icon(Icons.Default.Close, contentDescription = "بستن", tint = Color.White)
            }
            // 1.12: ⋮ = save to gallery, save to…, share
            MediaMoreMenu(ref, Modifier.align(Alignment.TopStart).padding(16.dp))
        }
    }
}

/** Opens the chat of an @username tapped in a message (set by ChatScreen). */
val LocalOpenMention = staticCompositionLocalOf<(String) -> Unit> { {} }
private val MENTION = Regex("@([A-Za-z0-9_]{2,20})(?![A-Za-z0-9_])")

/** Message text with tappable @usernames (1.7). */
@Composable
fun MentionText(text: String, color: Color, size: TextUnit, onMention: (String) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val open by rememberUpdatedState(onMention)
    val annotated = remember(text, accent) {
        buildAnnotatedString {
            var i = 0
            for (mm in MENTION.findAll(text)) {
                val start = mm.range.first
                // not an e-mail address (name@host)
                if (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_' || text[start - 1] == '.')) continue
                append(text.substring(i, start))
                val name = mm.groupValues[1].lowercase()
                withLink(LinkAnnotation.Clickable("u:$name", TextLinkStyles(SpanStyle(color = accent))) { open(name) }) { append(mm.value) }
                i = mm.range.last + 1
            }
            append(text.substring(i))
        }
    }
    Text(annotated, color = color, fontSize = size, style = TextStyle(textDirection = TextDirection.Content))
}


/** Preview of a photo about to be sent, with a «compress» switch whose last value is remembered. */
@Composable
private fun PhotoSendDialog(uri: Uri, onSend: (Boolean) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var compress by remember { mutableStateOf(Engine.prefs.getBoolean("photo_compress", true)) }
    val img by produceState<ImageBitmap?>(null, uri) { value = withContext(Dispatchers.IO) { previewOf(ctx, uri, 900) } }
    val size = remember(uri) { U.fileSize(ctx, uri) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("ارسال عکس") },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 360.dp), contentAlignment = Alignment.Center) {
                    val b = img
                    if (b != null) Image(b, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(8.dp)))
                    else CircularProgressIndicator()
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clickable { compress = !compress }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("فشرده‌سازی", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (compress) "حجم کمتر، کیفیت مناسب چت" else "عکس اصلی" + (if (size > 0) " (" + U.size(size) + ")" else ""),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Switch(checked = compress, onCheckedChange = { compress = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { Engine.prefs.edit().putBoolean("photo_compress", compress).apply(); onSend(compress) }) { Text("ارسال") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("انصراف") } }
    )
}
