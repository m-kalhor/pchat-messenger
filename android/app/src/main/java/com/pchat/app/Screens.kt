package com.pchat.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import android.widget.Toast
import android.Manifest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

@Composable
fun Avatar(name: String, online: Boolean, size: Int = 48) {
    val group = Engine.isGroup(name)
    val users by Engine.users.collectAsState()
    val groups by Engine.groups.collectAsState()
    // 1.20: a group a user made can have its own photo
    val g = if (group) groups.firstOrNull { it.key == name } else null
    val ver = if (group) (g?.avatarVer ?: 0) else (users.firstOrNull { it.username == name }?.avatarVer ?: 0)
    val bmp by produceState<ImageBitmap?>(null, name, ver) {
        value = if (ver <= 0) null else if (g != null) Engine.groupAvatarBitmap(g.id, ver) else Engine.avatarBitmap(name, ver)
    }
    // 1.29: «پیام‌های ذخیره‌شده» shows a bookmark
    if (Engine.isSaved(name)) {
        Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(SIcons.bookmark, null, tint = Color.White, modifier = Modifier.size((size * 0.48).dp))
        }
        return
    }
    Box(Modifier.size(size.dp)) {
        Box(
            // 1.30: a soft two-tone gradient instead of one flat colour
            Modifier.size(size.dp).clip(CircleShape).background(
                (if (group) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f).compositeOver(Color.White) else U.colorFor(name)).let { c ->
                    Brush.linearGradient(listOf(c.copy(alpha = 0.78f).compositeOver(Color.White), c, c.copy(alpha = 0.82f).compositeOver(Color.Black)))
                }),
            contentAlignment = Alignment.Center
        ) {
            val b = bmp
            if (b != null) {
                Image(b, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                // 1.28: simple icons for groups and channels (were 👥 📢)
                if (group) Icon(if (g?.isChan == true) SIcons.campaign else SIcons.group, null, tint = Color.White, modifier = Modifier.size((size * 0.5).dp))
                else Text(Engine.nameOf(name).take(1).uppercase(), color = Color.White, fontSize = (size * 0.42).sp, fontWeight = FontWeight.Bold)
            }
        }
        if (online) {
            Box(
                Modifier.align(Alignment.BottomEnd).size((size * 0.28).dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface).padding(2.dp).clip(CircleShape).background(Color(0xFF4CD964))
            )
        }
    }
}

/**
 * Sign-in by mobile number: an SMS code, or (SMS down / no internet) a code from another signed-in
 * device of the user or from the admin. Username + password stays as a second way while the admin allows it.
 */
@Composable
fun LoginScreen() {
    val scope = rememberCoroutineScope()
    var cfgSms by remember { mutableStateOf(true) }
    var cfgPassword by remember { mutableStateOf(true) }
    var cfgSignup by remember { mutableStateOf(false) }
    var signupStep by remember { mutableStateOf(false) }
    var newUser by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var byPassword by remember { mutableStateOf(false) }
    var codeStep by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    // 1.17: country picker + the national number without its leading 0; the server gets "+98912…"
    var country by remember { mutableStateOf(Countries.guess(ctx)) }
    var pickCountry by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    val full = Countries.join(country, phone)
    val shown = "\u200E" + full
    var code by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        Engine.authConfig()?.let { c ->
            cfgSms = c.optBoolean("sms", true)
            cfgPassword = c.optBoolean("password", true)
            cfgSignup = c.optBoolean("signup", false)
            if (!cfgSms) { codeStep = true; info = "کد ۶ رقمی را که روی دستگاه دیگرتان (تنظیمات › ورود دستگاه تازه) یا از مدیر گرفته‌اید وارد کنید." }
        }
    }
    LaunchedEffect(wait) { if (wait > 0) { delay(1000); wait-- } }

    fun sendSms() {
        if (phone.isBlank()) { error = "شمارهٔ موبایل را وارد کنید"; return }
        if (!Countries.valid(country, phone)) { error = "شمارهٔ موبایل درست نیست؛ شماره را بدون ۰ اول بنویسید"; return }
        if (!full.startsWith("+98")) {
            // the SMS line is Iranian: a foreign number signs in with a code from another device or the admin
            codeStep = true; error = null
            info = "پیامک ورود فعلاً فقط برای شماره‌های ایران فرستاده می‌شود. کد ورود را از دستگاه دیگرتان (تنظیمات › ورود دستگاه تازه) یا از مدیر بگیرید و این‌جا وارد کنید."
            return
        }
        busy = true; error = null
        scope.launch {
            val (err, w) = Engine.requestSms(full)
            busy = false
            when {
                err == null -> { codeStep = true; wait = w; info = "کد ورود به $shown پیامک شد." }
                w > 0 -> { codeStep = true; wait = w; error = err }
                err == SMS_DOWN -> { codeStep = true; error = err }
                else -> error = err
            }
        }
    }
    val link: @Composable (String, () -> Unit) -> Unit = { text, onClick ->
        TextButton(onClick = { error = null; onClick() }, enabled = !busy) { Text(text, fontSize = 14.sp) }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Text("✉", color = Color.White, fontSize = 44.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text(if (signupStep) "ساخت حساب تازه" else "ورود به ${BuildConfig.APP_NAME}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                signupStep -> "شمارهٔ $shown تأیید شد. یک نام کاربری برای خودتان انتخاب کنید."
                byPassword -> "نام کاربری و رمز را مدیر سرور به شما داده است"
                cfgSignup -> "با شمارهٔ موبایل وارد شوید؛ اگر حساب ندارید، همین‌جا ساخته می‌شود"
                else -> "با شمارهٔ موبایلی که مدیر برای شما ثبت کرده"
            },
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(24.dp))
        if (signupStep) {
            OutlinedTextField(
                value = newUser, onValueChange = { v -> newUser = v.trim().lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(20) },
                singleLine = true, label = { Text("نام کاربری (انگلیسی)") },
                supportingText = { Text("حروف انگلیسی، عدد و _ ، ۲ تا ۲۰ نویسه") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newName, onValueChange = { newName = it.take(40) }, singleLine = true, label = { Text("نام نمایشی") },
                modifier = Modifier.fillMaxWidth()
            )
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        error = Engine.signup(newUser, newName.trim().ifEmpty { newUser })
                        busy = false
                    }
                },
                enabled = !busy && newUser.length >= 2 && !newUser.all { it.isDigit() },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("ساخت حساب")
            }
            Spacer(Modifier.height(8.dp))
            link("انصراف") { signupStep = false; codeStep = false; code = ""; info = null }
            Spacer(Modifier.height(24.dp))
            return@Column
        }
        if (byPassword) {
            OutlinedTextField(
                value = user, onValueChange = { user = it }, singleLine = true, label = { Text("نام کاربری") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pass, onValueChange = { pass = it }, singleLine = true, label = { Text("رمز عبور") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedButton(
                onClick = { pickCountry = true }, enabled = !busy && !codeStep,
                modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(6.dp)
            ) {
                Text(country.flag, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(country.name, fontSize = 15.sp, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                Text("\u200E+" + country.dial + "  ▾", fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(10.dp))
            // the number reads left to right, after the country code, like on the phone's dialler
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = phone, onValueChange = { phone = Countries.clean(it) }, singleLine = true, enabled = !codeStep,
                    label = { Text("شمارهٔ موبایل") },
                    prefix = { if (!phone.startsWith("+")) Text("+" + country.dial + " ") },
                    placeholder = { Text(if (country.dial == "98") "912 345 6789" else "") },
                    supportingText = { Text("شماره را بدون ۰ اول بنویسید") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (pickCountry) CountryPicker(onPick = { country = it; pickCountry = false; error = null }, onClose = { pickCountry = false })
            if (codeStep) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(8) }, singleLine = true, label = { Text("کد") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            info?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            }
        }
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        val sendStep = !byPassword && !codeStep
        Button(
            onClick = {
                if (sendStep) sendSms()
                else {
                    busy = true; error = null
                    scope.launch {
                        val r = if (byPassword) Engine.login(user, pass) else Engine.codeLogin(full, code)
                        if (r == SIGNUP) { signupStep = true; error = null; info = null } else error = r
                        busy = false
                    }
                }
            },
            enabled = !busy && when {
                byPassword -> user.isNotBlank() && pass.isNotEmpty()
                sendStep -> phone.isNotBlank()
                else -> phone.isNotBlank() && code.length >= 5
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (sendStep) "ارسال کد پیامکی" else "ورود")
        }
        Spacer(Modifier.height(8.dp))
        if (!byPassword) {
            if (codeStep && cfgSms) {
                TextButton(onClick = { sendSms() }, enabled = !busy && wait <= 0) {
                    Text(if (wait > 0) "ارسال دوباره ($wait)" else "ارسال دوباره", fontSize = 14.sp)
                }
                link("پیامک نرسید؟") {
                    info = "اگر پیامک نمی‌رسد، روی دستگاه دیگری که واردش هستید «تنظیمات › ورود دستگاه تازه» را بزنید و کد ۶ رقمی آن را همین‌جا وارد کنید، یا از مدیر سرور «کد ورود» بخواهید."
                }
                link("تغییر شماره") { codeStep = false; code = ""; info = null }
            }
            if (!codeStep) link("کد را دارم (از دستگاه دیگر یا مدیر)") {
                codeStep = true
                info = "کد ۶ رقمی را که روی دستگاه دیگرتان (تنظیمات › ورود دستگاه تازه) یا از مدیر گرفته‌اید وارد کنید."
            }
            if (cfgPassword) link("ورود با نام کاربری و رمز") { byPassword = true }
        } else if (cfgSms || !cfgPassword) {
            link("ورود با شمارهٔ موبایل") { byPassword = false }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatListScreen(onOpen: (String) -> Unit, onSettings: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick by Engine.tick.collectAsState()
    val users by Engine.users.collectAsState()
    val connected by Engine.connected.collectAsState()
    val chatTick by Prefs.chatTick.collectAsState()
    val receipts by Engine.receipts.collectAsState()
    val hideSeen by Engine.hideSeen.collectAsState()
    val typing by Engine.typing.collectAsState()
    val gtyping by Engine.gtyping.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(typing, gtyping) { now = System.currentTimeMillis(); delay(4600); now = System.currentTimeMillis() }
    val pinned = remember(chatTick) { Prefs.pinnedChats() }
    val allRows = remember(tick, users, pinned) {
        val all = Engine.summaries()
        pinned.mapNotNull { p -> all.firstOrNull { it.convo == p } } + all.filter { it.convo !in pinned }
    }
    // 1.29: folders (tabs) and the archive
    val folders by ChatList.folders.collectAsState()
    val archived by ChatList.archived.collectAsState()
    val hideTabs by ChatList.hideTabs.collectAsState()
    val feats by Engine.feats.collectAsState()
    var tabKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("all") }
    var showArchive by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = showArchive) { showArchive = false }
    var foldersDlg by remember { mutableStateOf(false) }
    var folderFor by remember { mutableStateOf<String?>(null) }
    if (foldersDlg) FoldersDialog(onClose = { foldersDlg = false })
    folderFor?.let { c -> FolderPickDialog(c, onClose = { folderFor = null }) }
    val chatTabs = remember(folders) { ChatList.tabs() }
    val curTab = chatTabs.firstOrNull { it.key == tabKey } ?: ChatTab.All
    val active = remember(allRows, archived) { allRows.filter { it.convo !in archived } }
    val archRows = remember(allRows, archived) { allRows.filter { it.convo in archived } }
    val rows = if (showArchive) archRows else if (hideTabs) active else active.filter { ChatList.inTab(curTab, it) }
    var rowMenu by remember { mutableStateOf<String?>(null) }
    var clearFor by remember { mutableStateOf<String?>(null) }
    clearFor?.let { c -> ClearChatDialog(c, onClose = { clearFor = null }) { clearFor = null } }
    var menu by remember { mutableStateOf(false) }
    var addContact by remember { mutableStateOf(false) }
    var showRequests by remember { mutableStateOf(false) }
    // 1.20: groups users make themselves
    val ug by Engine.ugCfg.collectAsState()
    var newGroup by remember { mutableStateOf(false) }
    var newChan by remember { mutableStateOf(false) }
    var joinGroup by remember { mutableStateOf(false) }
    val incoming by Engine.incomingRequests.collectAsState()
    // 1.19: «گفتگوها» / «تماس‌ها» tabs, and a green 📞 on groups with a running call
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    val grooms by GroupCall.rooms.collectAsState()

    // 1.17: members among the phone's contacts. Asked once after sign-in, then kept up to date by itself.
    val phoneMatches by Engine.phoneMatches.collectAsState()
    var askContacts by remember { mutableStateOf(false) }
    var contactsGranted by remember { mutableStateOf(Engine.hasContactsPermission()) }
    var opening by remember { mutableStateOf(false) }
    val contactsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        contactsGranted = ok
        if (ok) scope.launch { Engine.syncContacts(force = true) }
    }
    LaunchedEffect(Unit) {
        Engine.syncContacts()
        if (!Engine.hasContactsPermission() && !Engine.contactsAsked) { delay(1500); askContacts = true }
    }
    /** Opens the chat with a member from the contacts (a stranger first goes through a message request). */
    fun openMember(u: String) {
        if (opening) return
        opening = true
        scope.launch {
            val (name, err) = Engine.findUser(u)
            opening = false
            if (name != null) onOpen(name) else if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_SHORT).show()
        }
    }

    // 1.28: the «new chat» sheet behind the round ✏ button (the same choices the ⋮ menu had)
    var newSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val unreadChats = remember(active, chatTick) { active.count { it.unread > 0 && !Prefs.isMuted(it.convo) } }
    val listState = rememberLazyListState()
    // 1.30: «به بایگانی رفت · برگرداندن» after a swipe; the cards' entrance on the app's first open; the big title that folds away
    val snack = remember { SnackbarHostState() }
    val intro = remember { !Polish.introPlayed }
    LaunchedEffect(Unit) { delay(900); Polish.introPlayed = true }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val still = remember { Ui.reduceMotion(ctx) }
    // 1.30: switching tabs slides the list in from the side of the new tab
    val tabShift = remember { Animatable(0f) }
    val tabFade = remember { Animatable(1f) }
    val listSlide = with(LocalDensity.current) { 56.dp.toPx() }

    SystemBars.HeaderShown()
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        containerColor = Polish.ground(),
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
          Column(Modifier.graphicsLayer {
              // a soft shadow under the bar once the list has scrolled under it
              shadowElevation = if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) 6.dp.toPx() else 0f
          }) {
            MediumTopAppBar(
                colors = Look.barColors(), scrollBehavior = bar,
                navigationIcon = {
                    if (showArchive) IconButton(onClick = { showArchive = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                title = {
                    Column {
                        Text(if (showArchive) "بایگانی" else "${BuildConfig.APP_NAME}", fontWeight = FontWeight.Bold)
                        Text(if (!connected) "در حال اتصال…" else if (showArchive) "${U.fa(archRows.size)} گفتگو" else "متصل", fontSize = 12.sp, color = Look.barSub)
                    }
                },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(SIcons.more, contentDescription = "منو") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(leadingIcon = { Icon(SIcons.inbox, null) }, text = { Text("درخواست‌ها" + if (incoming.isNotEmpty()) " (${U.fa(incoming.size)})" else "") }, onClick = { menu = false; showRequests = true })
                        // 1.29
                        if (feats.saved) DropdownMenuItem(leadingIcon = { Icon(SIcons.bookmark, null) }, text = { Text(Engine.SAVED_TITLE) }, onClick = { menu = false; onOpen(Engine.me) })
                        DropdownMenuItem(leadingIcon = { Icon(SIcons.folder, null) }, text = { Text("پوشه‌های گفتگو") }, onClick = { menu = false; foldersDlg = true })
                        DropdownMenuItem(leadingIcon = { Icon(SIcons.archive, null) }, text = { Text("بایگانی" + if (archRows.isNotEmpty()) " (${U.fa(archRows.size)})" else "") }, onClick = { menu = false; showArchive = true })
                        DropdownMenuItem(leadingIcon = { Icon(SIcons.logout, null) }, text = { Text("خروج از حساب") }, onClick = { menu = false; onLogout() })
                    }
                }
            )
            // 1.28: a thin moving line while connecting, readable without reading
            if (!connected) ConnectingLine()
            // 1.29: «همه / خصوصی / گروه‌ها / کانال‌ها / نخوانده» and my own folders
            if (tab == 0 && !showArchive && !hideTabs) ChatTabsRow(chatTabs, curTab, active, chatTick, onPick = {
                if (it.key == tabKey) scope.launch { listState.animateScrollToItem(0) }
                else if (!still) {
                    val from = chatTabs.indexOfFirst { t -> t.key == tabKey }
                    val to = chatTabs.indexOf(it)
                    // RTL: a tab further along the strip is further left, so its list comes in from the left
                    val dir = if (to > from) -1f else 1f
                    scope.launch { tabShift.snapTo(dir * listSlide); tabFade.snapTo(0f); launch { tabFade.animateTo(1f, tween(200)) }; tabShift.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) }
                }
                tabKey = it.key
            }, onEdit = { foldersDlg = true })
          }
        },
        floatingActionButton = {
            val fabSrc = remember { MutableInteractionSource() }
            // 1.30: the button springs when pressed and then grows into the «new chat» sheet
            if (tab == 0) AnimatedVisibility(!newSheet, enter = scaleIn(tween(180)) + fadeIn(tween(120)), exit = scaleOut(tween(160), targetScale = 0.6f) + fadeOut(tween(120))) {
                FloatingActionButton(
                    onClick = { Ui.tick(haptic); newSheet = true }, interactionSource = fabSrc, modifier = Modifier.springPress(fabSrc, 0.88f),
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White, shape = RoundedCornerShape(18.dp)
                ) { Icon(SIcons.edit, contentDescription = "گفتگوی تازه") }
            }
        },
        bottomBar = {
            // 1.28: chats / calls / settings under the thumb (were tabs at the top and a menu item)
            // 1.30: rounded top with a soft shadow over the cards; the chosen icon hops
            val navShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, modifier = Modifier
                .graphicsLayer { shadowElevation = 10.dp.toPx(); shape = navShape; clip = true; spotShadowColor = Color(0xFF1E3C64).copy(alpha = 0.25f) }) {
                NavigationBarItem(selected = tab == 0, onClick = { if (tab == 0) scope.launch { listState.animateScrollToItem(0) }; tab = 0 }, label = { Text("گفتگوها") }, icon = {
                    BadgedBox(badge = { if (unreadChats > 0) Badge { Text(U.fa(unreadChats)) } }) { Icon(SIcons.chat, null, Modifier.hopWhen(tab == 0)) }
                })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, label = { Text("تماس‌ها") }, icon = {
                    BadgedBox(badge = { if (grooms.isNotEmpty()) Badge(containerColor = Color(0xFF43A047)) }) { Icon(SIcons.call, null, Modifier.hopWhen(tab == 1)) }
                })
                NavigationBarItem(selected = false, onClick = { onSettings() }, label = { Text("تنظیمات") }, icon = { Icon(SIcons.gear, null) })
            }
        }
    ) { pad ->
      Column(Modifier.padding(pad).fillMaxSize()) {
        if (tab == 1) CallsTab(onOpen)
        // 1.28: grey placeholder rows on a fresh sign-in until the list arrives; a friendly empty screen when there is nothing yet
        else if (allRows.isEmpty() && !connected) SkeletonRows()
        else LazyColumn(Modifier.fillMaxSize().graphicsLayer { translationX = tabShift.value; alpha = tabFade.value }, state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp)) {
            // 1.29: the archive as one row at the top of «همه»
            if (!showArchive && (hideTabs || curTab == ChatTab.All) && archRows.isNotEmpty()) item(key = "archive") {
                val unreadArch = archRows.count { it.unread > 0 }
                val aSrc = remember { MutableInteractionSource() }
                Column(Modifier.animateItem()) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().raisedCard(aSrc).clickable(interactionSource = aSrc, indication = ripple()) { showArchive = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                            Icon(SIcons.archive, null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("بایگانی", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(archRows.take(4).joinToString("، ") { Engine.titleOf(it.convo) }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        if (unreadArch > 0) Box(
                            Modifier.padding(start = 8.dp).height(22.dp).widthIn(min = 22.dp).clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)).padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(U.fa(unreadArch), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            if (incoming.isNotEmpty() && !showArchive) item(key = "requests") {
                val rqSrc = remember { MutableInteractionSource() }
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().raisedCard(rqSrc, tinted = true)
                        .clickable(interactionSource = rqSrc, indication = ripple()) { showRequests = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(SIcons.inbox, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("${U.fa(incoming.size)} درخواست پیام / ارتباط تازه", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("مشاهده", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            if (rows.isEmpty() && allRows.isNotEmpty()) item(key = "empty_tab") {
                Text(if (showArchive) "بایگانی خالی است" else if (curTab is ChatTab.Custom) "این پوشه هنوز گفتگویی ندارد. با نگه داشتن انگشت روی هر گفتگو آن را به پوشه بیفزایید." else "گفتگویی در این بخش نیست",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth().padding(32.dp))
            }
            if (allRows.isEmpty()) item(key = "empty") {
                EmptyState(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clip(Polish.cardShape).background(Polish.cardBrush()),
                    icon = SIcons.chat, title = "هنوز گفتگویی ندارید",
                    text = "مخاطبان گوشی‌تان که ${BuildConfig.APP_NAME} دارند پایین همین صفحه می‌آیند. یا با دکمهٔ ✏ به کسی پیام بدهید.",
                    action = "گفتگوی تازه", onAction = { newSheet = true }
                )
            }
            itemsIndexed(rows, key = { _, r -> r.convo }) { idx, r ->
              Box(Modifier.animateItem().riseIn(idx, intro)) {
                val online = users.firstOrNull { it.username == r.convo }?.online ?: false
                val isPinned = r.convo in pinned
                val draft = remember(chatTick, r.convo) { Prefs.draft(r.convo) }
                val group = Engine.isGroup(r.convo)
                val typers = if (group) Engine.typingIn(r.convo, now) else emptyList()
                val typingNow = if (group) typers.isNotEmpty() else now - (typing[r.convo] ?: 0L) < 4500
                val mutedRow = remember(chatTick, r.convo) { Prefs.isMuted(r.convo) }
                val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                val src = remember { MutableInteractionSource() }
                // 1.30: where the finger went down (the long-press menu opens there) and where the card is (the chat grows out of it)
                val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                var touch by remember { mutableStateOf(Offset.Zero) }
                val inArch = r.convo in archived
                // 1.30: swipe the card: to the left = archive (or back out of the archive), to the right = pin
                val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                    when (v) {
                        SwipeToDismissBoxValue.StartToEnd -> {
                            Ui.tick(haptic)
                            ChatList.setArchived(r.convo, !inArch)
                            scope.launch {
                                val res = snack.showSnackbar(if (inArch) "از بایگانی بیرون آمد" else "به بایگانی رفت", actionLabel = "برگرداندن", duration = SnackbarDuration.Short)
                                if (res == SnackbarResult.ActionPerformed) ChatList.setArchived(r.convo, inArch)
                            }
                        }
                        SwipeToDismissBoxValue.EndToStart -> {
                            Ui.tick(haptic)
                            if (!Prefs.togglePinned(r.convo)) Toast.makeText(ctx, "حداکثر ${Prefs.MAX_PINNED} گفتگو را می‌شود سنجاق کرد", Toast.LENGTH_SHORT).show()
                        }
                        else -> {}
                    }
                    false // the card always slides back; the action already happened
                }, positionalThreshold = { it * 0.32f })
                SwipeToDismissBox(
                    state = swipe,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    backgroundContent = {
                        val dir = swipe.dismissDirection
                        val arch = dir == SwipeToDismissBoxValue.StartToEnd
                        val bg = if (arch) Color(0xFF6B7A8C) else MaterialTheme.colorScheme.primary
                        Box(
                            Modifier.fillMaxSize().clip(Polish.cardShape).background(if (dir == SwipeToDismissBoxValue.Settled) Color.Transparent else bg).padding(horizontal = 22.dp),
                            contentAlignment = if (arch) Alignment.CenterStart else Alignment.CenterEnd
                        ) {
                            if (dir != SwipeToDismissBoxValue.Settled) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (arch) (if (inArch) SIcons.unarchive else SIcons.archive) else SIcons.pin, null, tint = Color.White)
                                Text(if (arch) (if (inArch) "بیرون از بایگانی" else "بایگانی") else (if (isPinned) "برداشتن سنجاق" else "سنجاق"), color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                ) {
                Row(
                    Modifier.fillMaxWidth()
                        .onPlaced { coords[0] = it }
                        .pointerInput(Unit) { awaitEachGesture { touch = awaitFirstDown(requireUnconsumed = false).position } }
                        .raisedCard(src, tinted = isPinned)
                        .combinedClickable(interactionSource = src, indication = ripple(), onClick = {
                            coords[0]?.let { Ui.openFrom(it) }
                            onOpen(r.convo)
                        }, onLongClick = { Ui.press(haptic); rowMenu = r.convo })
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(r.convo, online, 52)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (group && grooms.values.any { it.group == r.convo }) {
                                Icon(SIcons.call, null, tint = Color(0xFF2E7D32), modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp))
                            }
                            Text(Engine.titleOf(r.convo), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (mutedRow) { Icon(SIcons.bellOff, null, tint = dim.copy(alpha = 0.45f), modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
                            val last = r.last
                            val t = last?.let { Engine.tickOf(it, receipts).also { hideSeen } }
                            if (t != null) Icon(
                                if (t == "seen") SIcons.doneAll else SIcons.check, null, modifier = Modifier.size(16.dp).padding(end = 2.dp),
                                tint = if (t == "sent") MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary
                            )
                            last?.let {
                                Text(U.listTime(it.ts), fontSize = 12.sp,
                                    color = if (r.unread > 0 && !mutedRow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    fontWeight = if (r.unread > 0 && !mutedRow) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when {
                                typingNow -> Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (group) (if (typers.size == 1) Engine.nameOf(typers[0]) else "${U.fa(typers.size)} نفر") + " در حال نوشتن" else "در حال نوشتن",
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(4.dp)); TypingDots(MaterialTheme.colorScheme.primary)
                                }
                                draft.isNotBlank() -> Row(Modifier.weight(1f)) {
                                    Text("پیش‌نویس: ", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                                    Text(draft.replace('\n', ' '), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = dim)
                                }
                                else -> {
                                    // 1.30: a small icon instead of 🖼 🎤 📍 📎 at the start of the preview
                                    val lm = r.last
                                    val who = lm?.let { if (group && !it.mine && !Engine.isChan(it.convo)) Engine.nameOf(it.sender) + ": " else if (it.mine) "شما: " else "" } ?: ""
                                    PreviewLine(who, lm, "هنوز پیامی نیست", dim, 14.sp, Modifier.weight(1f))
                                }
                            }
                            if (r.mentions > 0) Box(
                                Modifier.padding(start = 8.dp).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) { Icon(SIcons.at, "منشن", tint = Color.White, modifier = Modifier.size(15.dp)) }
                            if (isPinned && r.unread == 0) Icon(SIcons.pin, null, tint = dim.copy(alpha = 0.5f), modifier = Modifier.padding(start = 6.dp).size(16.dp))
                            if (r.unread > 0) {
                                Box(
                                    Modifier.padding(start = 8.dp).pulseOnIncrease(r.unread).height(22.dp).widthIn(min = 22.dp).clip(RoundedCornerShape(11.dp))
                                        .background(if (mutedRow) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(U.fa(r.unread), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                }
                // 1.30: the menu opens where the finger is, and grows out of that point
                val dens = LocalDensity.current
                val cw = coords[0]?.size?.width ?: 0
                val ch = coords[0]?.size?.height ?: 0
                DropdownMenu(expanded = rowMenu == r.convo, onDismissRequest = { rowMenu = null },
                    offset = with(dens) { DpOffset((cw - touch.x).coerceAtLeast(0f).toDp() + 10.dp, (touch.y - ch).toDp()) }) {
                    DropdownMenuItem(leadingIcon = { Icon(SIcons.pin, null) }, text = { Text(if (isPinned) "برداشتن سنجاق" else "سنجاق به بالای فهرست") }, onClick = {
                        rowMenu = null
                        if (!Prefs.togglePinned(r.convo)) Toast.makeText(ctx, "حداکثر ${Prefs.MAX_PINNED} گفتگو را می‌شود سنجاق کرد", Toast.LENGTH_SHORT).show()
                    })
                    // 1.29: archive and folders
                    DropdownMenuItem(leadingIcon = { Icon(if (inArch) SIcons.unarchive else SIcons.archive, null) }, text = { Text(if (inArch) "خارج کردن از بایگانی" else "بایگانی") }, onClick = {
                        rowMenu = null; ChatList.setArchived(r.convo, !inArch)
                    })
                    DropdownMenuItem(leadingIcon = { Icon(SIcons.folder, null) }, text = { Text("افزودن به پوشه") }, onClick = { rowMenu = null; folderFor = r.convo })
                    // 1.27
                    DropdownMenuItem(leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }, text = { Text("حذف گفتگو", color = MaterialTheme.colorScheme.error) }, onClick = { rowMenu = null; clearFor = r.convo })
                }
              }
            }
            // 1.17: «مخاطبان گوشی در سپن»: members in the phone's contacts who have no chat here yet
            val inList = allRows.map { it.convo }.toSet()
            val extra = phoneMatches.filter { it.username !in inList }
            if (!showArchive && (extra.isNotEmpty() || !contactsGranted)) item(key = "phone_contacts_header") {
                Text(
                    "مخاطبان گوشی در ${BuildConfig.APP_NAME}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)
                )
            }
            if (!contactsGranted && !showArchive) item(key = "phone_contacts_ask") {
                val cpSrc = remember { MutableInteractionSource() }
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().raisedCard(cpSrc)
                        .clickable(interactionSource = cpSrc, indication = ripple()) { contactsPerm.launch(Manifest.permission.READ_CONTACTS) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(SIcons.person, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("ببینید کدام مخاطبان گوشی‌تان ${BuildConfig.APP_NAME} دارند", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("اجازه", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            items(if (showArchive) emptyList() else extra, key = { "pc:" + it.username }) { f ->
                val pSrc = remember { MutableInteractionSource() }
                Column {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().raisedCard(pSrc)
                            .clickable(enabled = !opening, interactionSource = pSrc, indication = ripple()) { openMember(f.username) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(f.username, users.firstOrNull { it.username == f.username }?.online ?: false, 52)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name ?: f.displayName ?: f.username, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@" + f.username + " · \u200E" + f.phone, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        Text(if (f.connected) "گفتگو" else "پیام", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(key = "fab_room") { Spacer(Modifier.height(84.dp)) }
        }
      }
    }
    // 1.30: the ✏ button grows into the «new chat» sheet from its own corner (was a separate sheet sliding up)
    androidx.activity.compose.BackHandler(enabled = newSheet) { newSheet = false }
    AnimatedVisibility(newSheet, enter = fadeIn(tween(200)), exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { newSheet = false })
    }
    val sheetOrigin = TransformOrigin(0.1f, 0.92f) // where the round button sits (bottom left in RTL)
    AnimatedVisibility(newSheet, modifier = Modifier.align(Alignment.BottomCenter),
        enter = scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.12f, transformOrigin = sheetOrigin) + fadeIn(tween(140)),
        exit = scaleOut(tween(220, easing = FastOutSlowInEasing), targetScale = 0.12f, transformOrigin = sheetOrigin) + fadeOut(tween(180, delayMillis = 40))) {
        @Composable fun SheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onClick: () -> Unit) {
            Row(
                Modifier.fillMaxWidth().clickable { newSheet = false; onClick() }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (sub != null) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .navigationBarsPadding().padding(top = 10.dp, bottom = 16.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))
            Text("گفتگوی تازه", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            SheetRow(SIcons.person, "پیام به @نام‌کاربری", "یا افزودن مخاطب با نام کاربری") { addContact = true }
            if (ug.on) SheetRow(SIcons.group, "گروه تازه", if (ug.limit > 0) "${U.fa(ug.owned)} از ${U.fa(ug.limit)}" else null) { newGroup = true }
            if (ug.chanOn) SheetRow(SIcons.campaign, "کانال تازه", if (ug.limit > 0) "${U.fa(ug.owned)} از ${U.fa(ug.limit)}" else null) { newChan = true }
            if (ug.on || ug.chanOn) SheetRow(SIcons.link, "پیوستن با لینک دعوت", null) { joinGroup = true }
        }
    }
    } // Box
    if (askContacts) AlertDialog(
        onDismissRequest = { askContacts = false; Engine.contactsAsked = true },
        title = { Text("مخاطبان شما در ${BuildConfig.APP_NAME}") },
        text = { Text("${BuildConfig.APP_NAME} می‌تواند ببیند کدام‌یک از مخاطبان گوشی‌تان ${BuildConfig.APP_NAME} را نصب کرده‌اند تا آن‌ها را این‌جا ببینید. شماره‌ها فقط روی سرور مقایسه می‌شوند و نگه داشته نمی‌شوند.", fontSize = 14.sp) },
        confirmButton = { TextButton(onClick = { askContacts = false; Engine.contactsAsked = true; contactsPerm.launch(Manifest.permission.READ_CONTACTS) }) { Text("اجازه می‌دهم") } },
        dismissButton = { TextButton(onClick = { askContacts = false; Engine.contactsAsked = true }) { Text("بعداً") } }
    )
    if (addContact) AddContactDialog(onClose = { addContact = false }, onOpen = onOpen)
    if (newGroup) NewGroupDialog(onClose = { newGroup = false }, onOpen = onOpen)
    if (newChan) NewGroupDialog(onClose = { newChan = false }, onOpen = onOpen, chan = true)
    if (joinGroup) JoinGroupDialog(null, onClose = { joinGroup = false }, onOpen = onOpen)
    if (showRequests) RequestsDialog(onClose = { showRequests = false }, onOpen = onOpen)
}

/** Shows key fingerprints so users can verify each other out-of-band (protects against a malicious server swapping keys). */
@Composable
fun KeysDialog(contacts: List<String>, onClose: () -> Unit) {
    val users by Engine.users.collectAsState()
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("بستن") } },
        title = { Text("اثرانگشت امنیتی") },
        text = {
            LazyColumn {
                item {
                  Column {
                    Text(
                        "برای مطمئن شدن از اینکه پیام‌ها فقط بین شما و طرف مقابل رمزگشایی می‌شوند، اثرانگشت‌ها را حضوری یا از طریق یک راه مطمئن دیگر مقایسه کنید. هر دو باید دقیقاً یکی ببینید.",
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("اثرانگشت شما (${Engine.me})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(Crypto.fingerprint(Engine.identity!!.pubB64), fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    Spacer(Modifier.height(10.dp))
                  }
                }
                items(contacts) { c ->
                  Column {
                    val pub = users.firstOrNull { it.username == c }?.pubkey
                    Text(Engine.nameOf(c) + (if (Engine.nameOf(c) != c) " ($c)" else ""), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        if (pub != null) Crypto.fingerprint(pub) else "هنوز وارد نشده",
                        fontSize = 14.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                    Spacer(Modifier.height(10.dp))
                  }
                }
            }
        }
    )
}

/**
 * 1.29: the scrolling strip of chat tabs with each tab's unread count. Long press = edit folders.
 * 1.30: the blue pill behind the chosen tab slides over to the newly chosen one; tabs sit on the list's ground.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatTabsRow(tabs: List<ChatTab>, cur: ChatTab, rows: List<ConvoSummary>, chatTick: Int, onPick: (ChatTab) -> Unit, onEdit: () -> Unit) {
    val spots = remember { androidx.compose.runtime.mutableStateMapOf<String, Pair<Float, Float>>() }
    val pillX = remember { Animatable(0f) }
    val pillW = remember { Animatable(0f) }
    val ready = remember { mutableStateOf(false) }
    val target = spots[cur.key]
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        if (!ready.value) { pillX.snapTo(t.first); pillW.snapTo(t.second); ready.value = true }
        else {
            launch { pillX.animateTo(t.first, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f)) }
            pillW.animateTo(t.second, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f))
        }
    }
    val pill = MaterialTheme.colorScheme.primary
    val chip = if (Look.dark()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else Color.White
    val scroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().background(Polish.ground()).horizontalScroll(scroll).padding(horizontal = 8.dp, vertical = 7.dp)
            .drawBehind {
                if (ready.value) drawRoundRect(pill, topLeft = Offset(pillX.value, 0f), size = androidx.compose.ui.geometry.Size(pillW.value, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { t ->
            val sel = t.key == cur.key
            val n = remember(rows, chatTick, t.key) { rows.count { ChatList.inTab(t, it) && it.unread > 0 && !Prefs.isMuted(it.convo) } }
            val fg by androidx.compose.animation.animateColorAsState(if (sel) Color.White else MaterialTheme.colorScheme.onSurface, tween(200), label = "tabFg")
            val src = remember { MutableInteractionSource() }
            Row(
                Modifier.onPlaced { c -> spots[t.key] = c.positionInParent().x to c.size.width.toFloat() }
                    .springPress(src, 0.94f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (sel && ready.value) Color.Transparent else if (sel) pill else chip)
                    .combinedClickable(interactionSource = src, indication = ripple(), onClick = { onPick(t) }, onLongClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(ChatList.tabName(t), fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = fg, maxLines = 1)
                if (n > 0 && t != ChatTab.Unread) {
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.clip(RoundedCornerShape(9.dp)).background(if (sel) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primary).padding(horizontal = 5.dp)) {
                        Text(U.fa(n), fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Box(Modifier.clip(CircleShape).clickable { onEdit() }.padding(6.dp)) {
            Icon(SIcons.edit, "ویرایش پوشه‌ها", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
        }
    }
}
