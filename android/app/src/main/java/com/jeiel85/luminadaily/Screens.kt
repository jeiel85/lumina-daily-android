package com.jeiel85.luminadaily

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.exceptions.GetCredentialCancellationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val Stock = Color(0xFFEFEAE0)
private val Ink = Color(0xFF1F1D21)
private val Faint = Color(0xFF6A6460)
private val Rule = Color(0xFFCFC7B9)
private val Seal = Color(0xFFA33B2B)

@Composable
fun App(store: Store) {
    val c = LocalContext.current
    var lang by remember { mutableStateOf(store.lang) }
    var place by rememberSaveable { mutableStateOf("page") }
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var large by remember { mutableStateOf(store.large) }
    val w = WORDS.getValue(lang)
    val scope = rememberCoroutineScope()
    var synced by remember { mutableIntStateOf(0) }     // 맞춘 뒤 그날의 장이 바뀌었을 수 있어 다시 읽는다

    suspend fun sync() {
        try { if (withContext(Dispatchers.IO) { Cloud.sync(store) }) Reminder.set(c); lang = store.lang; synced++; TodayWidget.refresh(c) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { Log.w("Lumina", "동기화하지 못했다. 다음에 켤 때 다시 한다", e) }
    }
    LaunchedEffect(Unit) { store.today(); if (Cloud.signedIn) sync() }
    // 앱을 켜 둔 채 자정을 넘기면 새 장으로
    LaunchedEffect(Unit) { var now = LocalDate.now().toEpochDay(); while (true) { delay(20_000); val d = LocalDate.now().toEpochDay(); if (d != now) { if (day == now) day = d; now = d } } }

    Sheet(lang) {
        run {
            when (place) {
                "page" -> {
                    BackHandler(day != LocalDate.now().toEpochDay()) { place = "shelf" }
                    PageScreen(store, w, lang, day, synced, large, { place = "shelf" }, { scope.launch { if (Cloud.signedIn) sync() } })
                }
                "shelf" -> { BackHandler { day = LocalDate.now().toEpochDay(); place = "page" }; Shelf(store, w, lang, { place = "settings" }, { day = LocalDate.now().toEpochDay(); place = "page" }) { day = it; place = "page" } }
                else -> { BackHandler { place = "shelf" }; Settings(store, w, { place = "shelf" }, { store.chosenLang = it; lang = store.lang; TodayWidget.refresh(c) }, large, { store.large = it; large = it }, ::sync) }
            }
        }
    }
}

/** 색과 글꼴. 바탕은 종이, 글은 잉크, 강조는 인주 하나뿐이다. */
@Composable
internal fun Sheet(lang: String, content: @Composable () -> Unit) {
    val c = LocalContext.current
    val regular = remember(lang) { FontFamily(Press.face(c, lang, false)) }; val bold = remember(lang) { FontFamily(Press.face(c, lang, true)) }
    MaterialTheme(lightColorScheme(primary = Ink, onPrimary = Stock, surface = Stock, onSurface = Ink, background = Stock, surfaceContainerLow = Stock, surfaceContainerHigh = Stock)) {
        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = regular, color = Ink, fontSize = 16.sp, lineHeight = 26.sp, lineBreak = LineBreak(LineBreak.Strategy.HighQuality, LineBreak.Strictness.Strict, LineBreak.WordBreak.Phrase)), LocalBold provides bold, content = content)
    }
}

internal val LocalBold = staticCompositionLocalOf<FontFamily> { FontFamily.Serif }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageScreen(store: Store, w: Words, lang: String, day: Long, synced: Int, large: Boolean, onShelf: () -> Unit, onKeep: () -> Unit) {
    val c = LocalContext.current; val density = LocalDensity.current; val haptic = LocalHapticFeedback.current; val scope = rememberCoroutineScope()
    val page = remember(day, synced) { store.today(day) }
    val date = LocalDate.ofEpochDay(day)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val open = remember(day) { Animatable(0f) }
    var base by remember { mutableStateOf(Light.now()) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }   // 손이 빛을 끈 거리
    var paper by remember { mutableStateOf<PaperView?>(null) }
    var kept by remember(page) { mutableStateOf(page.id in store.kept) }
    var note by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(!store.touchedLight) }
    val top = WindowInsets.safeDrawing.getTop(density); val bottom = WindowInsets.safeDrawing.getBottom(density)

    LaunchedEffect(paper, size, page, lang, large, top, bottom) {
        val v = paper ?: return@LaunchedEffect
        if (size.width == 0) return@LaunchedEffect
        val form = withContext(Dispatchers.Default) {
            Press.set(c, page, date, lang, Press.Form(size.width, size.height, density.density, top.toFloat(), bottom + 84 * density.density, large))
        }
        v.show(form)
        if (open.value < 1f) { delay(120); open.animateTo(1f, tween(2600, easing = LinearOutSlowInEasing)); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        if (!store.askedReminder && store.remindAt < 0 && store.seen.size >= 2) { store.askedReminder = true; ask = true }
    }
    LaunchedEffect(Unit) { while (true) { delay(60_000); base = Light.now() } }
    LaunchedEffect(paper) {
        val v = paper ?: return@LaunchedEffect
        snapshotFlow { Triple(base, pull.value, open.value) }.collect { (b, p, o) -> v.light(b.at(b.x + p.x, b.y + p.y), o) }
    }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner, paper) {
        val o = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { base = Light.now(); paper?.onResume() } else if (e == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) paper?.onPause()
        }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFB9B4AC)).onSizeChanged { size = it }) {
        AndroidView({ PaperView(it).also { v -> paper = v } }, Modifier.fillMaxSize()
            .semantics { contentDescription = page.plain(lang) + ". " + page.work.title[lang] + ", " + page.place[lang] }
            .pointerInput(Unit) {
                val home = spring<Offset>(dampingRatio = .82f, stiffness = 60f)
                detectDragGestures(onDragEnd = { scope.launch { pull.animateTo(Offset.Zero, home) }; store.touchedLight = true; hint = false },
                    onDragCancel = { scope.launch { pull.animateTo(Offset.Zero, home) } }) { e, d ->
                    e.consume(); scope.launch { pull.snapTo(pull.value + Offset(d.x / this@pointerInput.size.width, d.y / this@pointerInput.size.height) * 1.15f) }
                }
            })
        val night = base.lamp > .5f
        val ink = if (night) Color(0xFFE9D6B4) else Ink
        Column(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).widthIn(max = 704.dp).fillMaxWidth()) {
            if (hint && open.value >= 1f) Text(w.drag, Modifier.padding(start = 32.dp, bottom = 6.dp), color = ink.copy(alpha = .8f), fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Act(w.note, ink) { note = true }
                Act(if (kept) w.kept else w.keep, if (kept) (if (night) Color(0xFFF0A48F) else Seal) else ink) {
                    kept = !kept; store.keep(page.id, kept); haptic.performHapticFeedback(HapticFeedbackType.LongPress); onKeep()
                }
                Act(w.send, ink) {
                    scope.launch {
                        try { send(c, page, date, lang, w.sendAs) } catch (e: IllegalStateException) {
                            Log.w("Lumina", "그림을 찍지 못해 글로 보낸다", e)
                            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, page.lines(lang).joinToString("\n") + "\n\n" + page.work.title[lang] + ", " + page.place[lang]), w.send))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Act(w.shelf, ink, onShelf)
            }
        }
    }
    if (note) ModalBottomSheet({ note = false }, containerColor = Stock, scrimColor = Color.Black.copy(alpha = .25f), dragHandle = null, shape = androidx.compose.ui.graphics.RectangleShape) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(32.dp, 32.dp, 32.dp, 24.dp)) {
            // 문장에 덧붙일 말이 있으면 그것을, 책 이야기는 언제나 뒤에
            page.note?.let { Text(whole(it[lang]), fontSize = 18.sp, lineHeight = 32.sp); Spacer(Modifier.height(20.dp)) }
            Text(whole(page.work.about[lang]), fontSize = if (page.note == null) 18.sp else 15.sp, lineHeight = if (page.note == null) 32.sp else 26.sp)
            Spacer(Modifier.height(28.dp)); HorizontalDivider(color = Rule); Spacer(Modifier.height(18.dp))
            Text(page.source, fontSize = 15.sp, lineHeight = 25.sp, fontFamily = remember { FontFamily(Press.face(c, "ko", false)) })
            Spacer(Modifier.height(10.dp))
            Text("${page.work.title[lang]}, ${page.place[lang]}", fontSize = 14.sp, fontFamily = LocalBold.current)
            Text("${page.work.who[lang]}, ${page.work.era[lang]}", fontSize = 14.sp, color = Faint)
        }
    }
    if (ask) ReminderSheet(store, w) { ask = false }
}

@Composable
private fun Act(label: String, color: Color, onClick: () -> Unit) = Act(label, color, Modifier, onClick)

@Composable
private fun Act(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), Alignment.Center) {
        Text(label, color = color, fontSize = 15.sp, fontFamily = LocalBold.current, maxLines = 1)
    }
}

@Composable
private fun Head(title: String, w: Words, onBack: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 20.dp, top = 28.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 28.sp, lineHeight = 38.sp, fontFamily = LocalBold.current, modifier = Modifier.weight(1f)); extra(); Act(w.back, Ink, onBack)
    }
}

@Composable
internal fun Shelf(store: Store, w: Words, lang: String, onSettings: () -> Unit, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val book = Book.of(LocalContext.current)
    var only by rememberSaveable { mutableStateOf(false) }
    val kept = remember { store.kept }
    val today = LocalDate.now().toEpochDay()
    val rows = remember(only) { store.seen.filter { it.key <= today }.toSortedMap(reverseOrder()).mapNotNull { (d, id) -> book[id]?.let { d to it } }.filter { !only || it.second.id in kept } }
    var old by remember { mutableStateOf<List<OldLine>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (Cloud.signedIn) try { old = withContext(Dispatchers.IO) { Cloud.old() } } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("Lumina", "예전 기록을 읽지 못했다", e); Toast.makeText(store.context, w.failed, Toast.LENGTH_SHORT).show() }
    }
    val month = remember(lang) { DateTimeFormatter.ofPattern(when (lang) { "ko" -> "yyyy년 M월"; "en" -> "MMMM yyyy"; else -> "yyyy年M月" }, Press.locale(lang)) }
    val full = remember(lang) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Press.locale(lang)) }
    Box(Modifier.fillMaxSize().background(Stock), Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 704.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentPadding = PaddingValues(bottom = 40.dp)) {
            item { Head(w.shelf, w, onBack) { Act(w.settings, Ink, onSettings) } }
            item {
                Row(Modifier.padding(start = 20.dp, bottom = 6.dp)) {
                    for ((label, v) in listOf(w.all to false, w.kept to true)) Box(Modifier.heightIn(min = 48.dp).selectable(only == v, role = Role.Tab) { only = v }.padding(horizontal = 12.dp), Alignment.Center) {
                        Text(label, fontSize = 15.sp, fontFamily = LocalBold.current, color = if (only == v) Ink else Faint)
                    }
                }
            }
            if (rows.isEmpty()) item { Text(w.noneKept, Modifier.padding(32.dp), color = Faint) }
            var last = ""
            for ((d, p) in rows) {
                val date = LocalDate.ofEpochDay(d); val m = month.format(date)
                if (m != last) { last = m; item(key = "m$m") { Column { Text(m, Modifier.padding(32.dp, 22.dp, 32.dp, 8.dp), fontSize = 13.sp, color = Faint) ; HorizontalDivider(Modifier.padding(horizontal = 32.dp), color = Rule) } } }
                item(key = d) {
                    Row(Modifier.fillMaxWidth().clickable { onOpen(d) }.padding(32.dp, 16.dp)) {
                        Text(date.dayOfMonth.toString(), Modifier.width(64.dp), fontSize = 34.sp, lineHeight = 40.sp)
                        Column(Modifier.weight(1f)) {
                            Text(whole(p.plain(lang)), fontSize = 17.sp, lineHeight = 27.sp, fontFamily = LocalBold.current)
                            Text(p.work.title[lang], fontSize = 13.sp, color = Faint)
                        }
                        if (p.id in kept) Box(Modifier.padding(start = 12.dp, top = 9.dp).size(9.dp).background(Seal).semantics { contentDescription = w.kept })
                    }
                }
            }
            if (!only && old.isNotEmpty()) {
                item { Column(Modifier.padding(32.dp, 44.dp, 32.dp, 12.dp)) { Text(w.old, fontSize = 20.sp, fontFamily = LocalBold.current); Text(whole(w.oldWhy), fontSize = 13.sp, lineHeight = 21.sp, color = Faint); Spacer(Modifier.height(12.dp)); HorizontalDivider(color = Rule) } }
                items(old) { o -> Column(Modifier.padding(32.dp, 14.dp)) { Text(whole(o.text), fontSize = 16.sp); Text(listOfNotNull(o.author.ifBlank { null }, o.day?.let(full::format)).joinToString(", "), fontSize = 13.sp, color = Faint) } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSheet(store: Store, w: Words, onDone: () -> Unit) {
    val c = LocalContext.current
    val at = store.remindAt.takeIf { it >= 0 } ?: 480
    val state = rememberTimePickerState(at / 60, at % 60, android.text.format.DateFormat.is24HourFormat(c))
    fun save() { store.remindAt = state.hour * 60 + state.minute; store.askedReminder = true; Reminder.set(c); if (!Reminder.allowed(c)) Toast.makeText(c, w.denied, Toast.LENGTH_LONG).show(); onDone() }
    val permit = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { save() }
    ModalBottomSheet(onDone, containerColor = Stock, scrimColor = Color.Black.copy(alpha = .25f), dragHandle = null, shape = androidx.compose.ui.graphics.RectangleShape, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(32.dp, 32.dp, 32.dp, 20.dp)) {
            Text(w.remindAsk, fontSize = 22.sp, lineHeight = 32.sp, fontFamily = LocalBold.current); Spacer(Modifier.height(24.dp))
            TimeInput(state, colors = TimePickerDefaults.colors(timeSelectorSelectedContainerColor = Color(0xFFDDD5C6), timeSelectorUnselectedContainerColor = Color(0xFFE6E0D4), timeSelectorSelectedContentColor = Ink, timeSelectorUnselectedContentColor = Ink, periodSelectorSelectedContainerColor = Ink, periodSelectorSelectedContentColor = Stock))
            Row(Modifier.fillMaxWidth()) {
                Act(w.notNow, Faint, Modifier.offset(x = (-12).dp), onDone); Spacer(Modifier.weight(1f))
                Act(w.remindSet, Ink) { if (Build.VERSION.SDK_INT >= 33 && !Reminder.allowed(c)) permit.launch(Manifest.permission.POST_NOTIFICATIONS) else save() }
            }
        }
    }
}

@Composable
internal fun Settings(store: Store, w: Words, onBack: () -> Unit, onLang: (String?) -> Unit, large: Boolean, onLarge: (Boolean) -> Unit, sync: suspend () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var remind by remember { mutableIntStateOf(store.remindAt) }
    var pick by remember { mutableStateOf(false) }
    var langs by remember { mutableStateOf(false) }
    var mail by remember { mutableStateOf(Cloud.mail) }
    var busy by remember { mutableStateOf(false) }
    var erase by remember { mutableStateOf(false) }
    fun cloud(work: suspend (Activity) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { work(c as Activity) } catch (_: GetCredentialCancellationException) { /* 사람이 고르지 않고 닫았다 */ }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("Lumina", "계정 작업 실패", e); Toast.makeText(c, w.failed, Toast.LENGTH_LONG).show() }
            finally { mail = Cloud.mail; remind = store.remindAt; busy = false }
        }
    }
    Box(Modifier.fillMaxSize().background(Stock), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 704.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState())) {
            Head(w.settings, w, onBack)
            Item(w.remind, if (remind < 0) w.off else "%02d:%02d".format(remind / 60, remind % 60)) { if (remind < 0) pick = true else { store.remindAt = -1; remind = -1; Reminder.set(c) } }
            Item(w.lang, store.chosenLang?.let { NAMES.getValue(it) } ?: w.system) { langs = !langs }
            if (langs) for (l in listOf(null) + LANGS) Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(store.chosenLang == l, role = Role.RadioButton) { langs = false; onLang(l) }.padding(start = 56.dp), Alignment.CenterStart) {
                Text(l?.let { NAMES.getValue(it) } ?: w.system, color = if (store.chosenLang == l) Seal else Ink)
            }
            Row(Modifier.fillMaxWidth().toggleable(large, role = Role.Switch) { onLarge(it) }.padding(32.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.large, Modifier.weight(1f)); Switch(large, null, colors = SwitchDefaults.colors(uncheckedTrackColor = Stock, uncheckedBorderColor = Faint, uncheckedThumbColor = Faint))
            }
            HorizontalDivider(Modifier.padding(32.dp, 16.dp), color = Rule)
            if (mail == null) { Item(w.signIn, "") { cloud { a -> Cloud.signIn(a); sync() } }; Text(whole(w.signInWhy), Modifier.padding(horizontal = 32.dp), fontSize = 13.sp, lineHeight = 21.sp, color = Faint) }
            else { Item(w.account, mail!!, onClick = null); Item(w.signOut, "") { cloud { a -> Cloud.signOut(a) } }; Item(w.erase, "", Seal) { erase = true } }
            HorizontalDivider(Modifier.padding(32.dp, 16.dp), color = Rule)
            Item(w.privacy, "") { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://jeiel85.github.io/lumina-daily-android/privacy-policy.html"))) }
            Item(w.version, BuildConfig.VERSION_NAME, onClick = null)
            Column(Modifier.padding(32.dp, 12.dp, 32.dp, 48.dp)) { Text(w.sources); Text(whole(w.sourcesText), fontSize = 13.sp, lineHeight = 22.sp, color = Faint) }
        }
    }
    if (pick) ReminderSheet(store, w) { pick = false; remind = store.remindAt }
    if (erase) AlertDialog({ erase = false }, { Act(w.erase, Seal) { erase = false; cloud { a -> Cloud.erase(a); store.movedFrom = null } } }, dismissButton = { Act(w.cancel, Ink) { erase = false } },
        text = { Text(whole(w.eraseAsk)) }, containerColor = Stock, shape = androidx.compose.ui.graphics.RectangleShape)
}

/** 한글은 어절 안에서 줄이 끊기지 않게 글자 사이를 묶는다(U+2060). */
internal fun whole(s: String) = s.replace(Regex("(?<=[가-힣])(?=[가-힣.,?!)])"), "\u2060")

private val NAMES = mapOf("ko" to "한국어", "en" to "English", "ja" to "日本語", "zh" to "简体中文")

@Composable
private fun Item(name: String, value: String, color: Color = Ink, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(32.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), color = color); Text(value, color = Faint, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
