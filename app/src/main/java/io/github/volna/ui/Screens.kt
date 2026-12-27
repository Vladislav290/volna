package io.github.volna.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.volna.Book
import io.github.volna.core.*
import io.github.volna.phone.Feel

/** What the screens ask of the page. */
interface Hands { fun tab(t: Tab); fun open(url: String); fun back(): Boolean; fun again(); fun forget(); fun share(url: String); fun network(): Boolean }

class Deck(val book: Book, val feel: Feel, private val hands: Hands) {
    var url by mutableStateOf("https://www.tiktok.com/foryou"); private set
    var tab by mutableStateOf(Tab.FEED); private set
    var part by mutableIntStateOf(0)
    var broken by mutableStateOf(false)
    var plays by mutableStateOf(false); private set
    var seeking by mutableStateOf(false)
    var settings by mutableStateOf(false)
    var trouble by mutableStateOf<String?>(null)
    var cut by mutableIntStateOf(0)
    val full get() = Shield.full(url)

    fun at(u: String) { url = u; Shield.tab(u)?.let { tab = it } }
    fun loading(p: Int) { if (p < 100) broken = false; part = p }
    fun broke() { broken = true; part = 100; plays = false }
    fun said(w: String) { when (w) { "play" -> plays = true; "rest" -> plays = false; "slide" -> feel.tick(); "heart" -> feel.heart(); "tap" -> feel.tap() } }
    fun go(t: Tab) { feel.tap(); seeking = false; settings = false; tab = t; hands.tab(t) }
    fun make() { feel.tap(); hands.open("https://www.tiktok.com/tiktokstudio/upload?from=webapp&tab=video") }
    fun find(words: String) { if (words.isBlank()) return; feel.tap(); seeking = false; tab = Tab.FIND; hands.open(Shield.search(words)) }
    fun again() { feel.tap(); broken = false; part = 0; hands.again() }
    fun share() { feel.tap(); hands.share(url.substringBefore('?')) }
    fun forget() { feel.go(); settings = false; hands.forget() }
    fun welcome(login: Boolean) { feel.go(); book.set { it.copy(welcomed = true) }; hands.open("https://www.tiktok.com" + if (login) "/login" else "/foryou") }
    fun back(): Boolean { if (settings) { settings = false; return true }; if (seeking) { seeking = false; return true }; return hands.back() }
    fun why() = if (hands.network()) tr("TikTok не ответил. Попробуй ещё раз, проверь VPN или DNS‑фильтр.", "TikTok did not answer. Try again, check the VPN or the DNS filter.") else tr("Нет интернета", "No internet")
}

private val BAR = 60.dp

@Composable
fun VolnaScreens(d: Deck, page: @Composable (Modifier) -> Unit) {
    val s = MaterialTheme.colorScheme; val p by d.book.prefs.collectAsState()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (p.welcomed) Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            if (!d.full) Top(d)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                page(Modifier.fillMaxSize())
                if (d.full && !d.broken) Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) { Soft(Icons.Rounded.Search, tr("Поиск", "Search")) { d.feel.tap(); d.seeking = true }; Soft(Icons.Rounded.MoreVert, tr("Настройки", "Settings")) { d.feel.tap(); d.settings = true } }
                if (d.broken) Lost(d)
                if (d.part < 100 && !d.broken) LinearProgressIndicator({ d.part / 100f }, Modifier.fillMaxWidth().align(Alignment.TopCenter).height(3.dp))
            }
            if (!WindowInsets.isImeVisibleNow()) Bar(d)
        }
        AnimatedVisibility(d.seeking, enter = fadeIn(), exit = fadeOut()) { Seek(d) }
        AnimatedVisibility(d.settings, enter = fadeIn() + slideInVertically { it / 10 }, exit = fadeOut() + slideOutVertically { it / 10 }) { SettingsScreen(d, p) }
        if (!p.welcomed) Welcome(d)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WindowInsets.Companion.isImeVisibleNow() = WindowInsets.isImeVisible

@Composable
private fun Soft(icon: ImageVector, name: String, tap: () -> Unit) = Box(Modifier.press(name, sink = 0.88f, onClick = tap).size(48.dp).padding(4.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)), Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), Color.White) }

@Composable
private fun Top(d: Deck) = Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    IconButton({ d.feel.tick(); d.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Назад", "Back"), tint = Color.White) }
    Row(Modifier.weight(1f).padding(horizontal = 4.dp).press(tr("Поиск", "Search")) { d.feel.tap(); d.seeking = true }.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).height(42.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary); Text(tr("Искать в TikTok", "Search TikTok"), Modifier.padding(start = 10.dp), MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    IconButton({ d.go(Tab.INBOX) }) { Icon(Icons.Rounded.MailOutline, tr("Сообщения", "Messages"), tint = Color.White) }
    IconButton({ d.share() }) { Icon(Icons.Rounded.Share, tr("Поделиться", "Share"), tint = Color.White) }
    IconButton({ d.feel.tap(); d.settings = true }) { Icon(Icons.Rounded.MoreVert, tr("Настройки", "Settings"), tint = Color.White) }
}

@Composable
private fun Bar(d: Deck) {
    val s = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(Color.Black).navigationBarsPadding().height(BAR), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        @Composable fun Door(t: Tab, on: ImageVector, off: ImageVector, name: String) { val now = d.tab == t
            Column(Modifier.weight(1f).press(name) { d.go(t) }, horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.size(50.dp, 28.dp).clip(CircleShape).background(if (now) s.primary.copy(alpha = 0.26f) else Color.Transparent), Alignment.Center) { Icon(if (now) on else off, null, tint = Color.White.copy(alpha = if (now) 1f else 0.72f)) }; Text(name, color = Color.White.copy(alpha = if (now) 1f else 0.7f), style = MaterialTheme.typography.labelSmall, maxLines = 1) } }
        Door(Tab.FEED, Icons.Rounded.Home, Icons.Outlined.Home, tr("Лента", "For you")); Door(Tab.FOLLOWING, Icons.Rounded.People, Icons.Outlined.PeopleOutline, tr("Подписки", "Following"))
        Box(Modifier.press(tr("Опубликовать видео", "Post a video"), sink = 0.88f) { d.make() }.size(50.dp, 38.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(s.primary, s.tertiary))), Alignment.Center) { Icon(Icons.Rounded.Add, null, Modifier.size(26.dp), s.onPrimary) }
        Door(Tab.FIND, Icons.Rounded.Explore, Icons.Outlined.Explore, tr("Обзор", "Explore")); Door(Tab.ME, Icons.Rounded.Person, Icons.Outlined.PersonOutline, tr("Профиль", "Profile"))
    }
}

@Composable
private fun Lost(d: Deck) = Column(Modifier.fillMaxSize().background(Color.Black).padding(36.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    Icon(Icons.Rounded.CloudOff, null, Modifier.size(56.dp), MaterialTheme.colorScheme.primary); Text(d.why(), Modifier.padding(vertical = 20.dp), Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Button({ d.again() }, Modifier.height(50.dp)) { Text(tr("Обновить", "Try again")) }
}

@Composable
private fun Seek(d: Deck) {
    val s = MaterialTheme.colorScheme; var text by remember { mutableStateOf("") }; val focus = remember { FocusRequester() }; LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)).clickable(remember { MutableInteractionSource() }, null) { d.seeking = false }.statusBarsPadding()) {
        Row(Modifier.padding(12.dp, 8.dp).clip(CircleShape).background(s.surfaceContainerHigh).height(58.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = s.primary)
            Box(Modifier.weight(1f).padding(horizontal = 14.dp)) { if (text.isEmpty()) Text(tr("Видео, люди, музыка", "Videos, people, music"), color = s.onSurfaceVariant); BasicTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = tr("Что искать", "What to look for") }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = s.onSurface), cursorBrush = SolidColor(s.primary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { d.find(text) })) }
            IconButton({ d.feel.tick(); if (text.isEmpty()) d.seeking = false else text = "" }) { Icon(Icons.Rounded.Close, tr("Закрыть", "Close"), tint = s.onSurface) }
        }
    }
}

@Composable
private fun SettingsScreen(d: Deck, p: Prefs) {
    val s = MaterialTheme.colorScheme; val set = d.book::set; var ask by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(s.background).clickable(remember { MutableInteractionSource() }, null) {}.statusBarsPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) { IconButton({ d.feel.tick(); d.settings = false }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Закрыть настройки", "Close settings")) }; Text(tr("Настройки", "Settings"), style = MaterialTheme.typography.headlineSmall) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).navigationBarsPadding().padding(bottom = 30.dp)) {
            Group(tr("Приватность", "Privacy")) {
                Flip(Icons.Rounded.Shield, tr("Резать счётчики", "Cut the counters"), tr("С запуска отрезано запросов: ${d.cut}", "Requests cut since the start: ${d.cut}"), p.shield) { v -> set { it.copy(shield = v) } }
                Item(Icons.Rounded.LocationOff, tr("Без камеры, микрофона и геолокации", "No camera, microphone or location"), tr("У приложения нет этих разрешений, страница получить их не может", "The app does not hold these permissions, so the page cannot get them"))
                Item(Icons.Rounded.Info, tr("Что TikTok всё равно видит", "What TikTok still sees"), tr("Твой IP‑адрес, аккаунт, лайки и какие видео загружались. Его защита от ботов тоже снимает отпечаток браузера: без неё лента не работает.", "Your IP address, account, likes and which videos were loaded. Its protection against bots also takes a fingerprint of the browser: the feed does not work without it."))
                Item(Icons.Rounded.DeleteSweep, tr("Выйти и стереть всё", "Sign out and erase everything"), tr("Куки, вход и данные сайта на этом телефоне", "Cookies, sign-in and site data on this phone"), tint = s.error, onClick = { d.feel.tap(); ask = true })
            }
            Group(tr("Цвет", "Colour")) { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(s.surfaceContainer).horizontalScroll(rememberScrollState()).padding(12.dp, 8.dp), Arrangement.spacedBy(8.dp)) { for ((x, name) in listOf(-1 to "Material You", 5 to tr("Роза", "Rose"), 38 to tr("Коралл", "Coral"), 82 to tr("Солнце", "Sun"), 142 to tr("Лес", "Forest"), 172 to tr("Море", "Sea"), 258 to tr("Синий", "Blue"), 300 to tr("Фиалка", "Violet"))) FilterChip(x == p.hue, { d.feel.tap(); set { it.copy(hue = x) } }, { Text(name) }, shape = CircleShape) } }
            Group(tr("Отклик", "Feedback")) { Flip(Icons.Rounded.Vibration, tr("Вибрация", "Haptics"), null, p.haptics) { v -> set { it.copy(haptics = v) } }; Flip(Icons.Rounded.MusicNote, tr("Звуки кнопок", "Button sounds"), null, p.sounds) { v -> set { it.copy(sounds = v) } } }
            Group(tr("О приложении", "About")) { Item(Icons.Rounded.Public, "Volna", tr("Неофициальная оболочка сайта tiktok.com, с компанией TikTok не связана", "An unofficial shell of tiktok.com, not connected with the company TikTok")) }
        }
    }
    if (ask) AlertDialog({ ask = false }, title = { Text(tr("Стереть всё?", "Erase everything?")) }, text = { Text(tr("Придётся войти в TikTok заново. Сам аккаунт останется.", "You will have to sign in to TikTok again. The account itself stays.")) }, confirmButton = { TextButton({ ask = false; d.forget() }) { Text(tr("Стереть", "Erase")) } }, dismissButton = { TextButton({ ask = false }) { Text(tr("Отмена", "Cancel")) } })
}

@Composable
private fun Welcome(d: Deck) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(s.primaryContainer, s.background, s.background))).systemBarsPadding().padding(28.dp), Arrangement.Bottom) {
        Text("Volna", style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold, brush = Brush.linearGradient(listOf(s.primary, s.tertiary))))
        Text(tr("TikTok без лишних счётчиков", "TikTok without the extra counters"), Modifier.padding(top = 4.dp, bottom = 26.dp), style = MaterialTheme.typography.headlineSmall)
        for ((i, t) in listOf(Icons.Rounded.SwipeVertical to tr("Настоящая лента, комментарии и профили", "The real feed, comments and profiles"), Icons.Rounded.Shield to tr("Счётчики TikTok отрезаны", "The counters of TikTok are cut off"), Icons.Rounded.Lock to tr("Пароль вводишь на странице TikTok, Volna его не хранит", "You type the password on the page of TikTok, Volna does not keep it"))) Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(i, null, tint = s.primary); Text(t, Modifier.padding(start = 18.dp), style = MaterialTheme.typography.bodyLarge) }
        Text(tr("Входи по телефону, почте или имени. Google внутри приложений вход запрещает.", "Sign in by phone, email or name. Google forbids signing in inside apps."), Modifier.padding(top = 12.dp), s.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Button({ d.welcome(true) }, Modifier.fillMaxWidth().padding(top = 22.dp).height(56.dp)) { Text(tr("Войти в TikTok", "Sign in to TikTok"), style = MaterialTheme.typography.titleMedium) }
        TextButton({ d.welcome(false) }, Modifier.fillMaxWidth().padding(top = 6.dp).height(50.dp)) { Text(tr("Сначала посмотреть", "Look around first")) }
    }
}