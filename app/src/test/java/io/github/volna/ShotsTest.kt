package io.github.volna

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.volna.core.*
import io.github.volna.phone.Feel
import io.github.volna.ui.*
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private class Play : Hands {
    val log = ArrayList<String>(); var net = true; var deep = false
    override fun tab(t: Tab) { log += t.name }; override fun open(url: String) { log += url }; override fun back(): Boolean = deep.also { deep = false }
    override fun again() { log += "again" }; override fun forget() { log += "forget" }; override fun share(url: String) { log += "share $url" }; override fun network() = net
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ru-w411dp-h890dp-xhdpi", application = android.app.Application::class)
class ShotsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined); private val hands = Play(); private lateinit var d: Deck
    @After fun over() { scope.cancel() }
    private fun open(welcomed: Boolean = true) {
        russian = true; val book = Book(object : Disk { override fun read(): String? = null; override fun write(text: String) {} }, scope); book.set { it.copy(haptics = false, welcomed = welcomed) }
        val feel = Feel(null) { book.now }; d = Deck(book, feel, hands); d.loading(100); rule.mainClock.autoAdvance = false
        rule.setContent { val p by book.prefs.collectAsState(); CompositionLocalProvider(LocalFeel provides feel) { VolnaTheme(p) { VolnaScreens(d) { m -> Box(m.background(Brush.verticalGradient(listOf(Color(0xFF2B3A67), Color(0xFF8E4162))))) } } } }; pass(900)
    }
    private fun pass(ms: Long) { var left = ms; while (left > 0) { rule.mainClock.advanceTimeBy(minOf(left, 100)); rule.waitForIdle(); left -= 100 } }
    private fun shot(name: String) { pass(300); rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().let { b -> val dir = File(System.getProperty("shots")!!).apply { mkdirs() }; File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    private fun tap(what: String) { rule.onAllNodesWithContentDescription(what).onFirst().performClick(); pass(700) }

    @Test fun feedAndTabs() {
        open(); shot("1-feed"); rule.onAllNodesWithContentDescription("Назад").assertCountEquals(0); tap("Подписки"); tap("Профиль"); assertEquals(listOf("FOLLOWING", "ME"), hands.log); assertEquals(Tab.ME, d.tab)
        d.at("https://www.tiktok.com/@nasa"); pass(400); shot("2-profile"); assertEquals(Tab.ME, d.tab); tap("Поделиться"); assertEquals("share https://www.tiktok.com/@nasa", hands.log.last()); tap("Опубликовать видео"); assertTrue("/tiktokstudio/upload" in hands.log.last())
        d.at("https://www.tiktok.com/foryou"); pass(300); assertEquals(Tab.FEED, d.tab); d.at("https://www.tiktok.com/@a/video/1"); pass(300); assertEquals("comments change nothing around", Tab.FEED, d.tab); rule.onAllNodesWithContentDescription("Назад").assertCountEquals(0)
    }
    @Test fun searchOpensAndCloses() { open(); tap("Поиск"); assertTrue(d.seeking); rule.onNodeWithContentDescription("Что искать").performTextInput("котики"); pass(300); shot("3-search"); rule.onNodeWithContentDescription("Что искать").performImeAction(); pass(500); assertFalse(d.seeking); assertEquals(Shield.search("котики"), hands.log.last()); d.seeking = true; pass(300); assertTrue(d.back()); assertFalse(d.seeking); assertFalse(d.back()); hands.deep = true; assertTrue(d.back()) }
    @Test fun settingsAndErasing() { open(); d.cut = 57; tap("Настройки"); shot("4-settings"); rule.onNodeWithText("С запуска отрезано запросов: 57").assertExists(); tap("Резать счётчики"); assertFalse(d.now().shield); rule.onNodeWithText("Выйти и стереть всё").performClick(); pass(500); assertTrue("asked first", "forget" !in hands.log); rule.onNodeWithText("Стереть").performClick(); pass(500); assertEquals("forget", hands.log.last()); assertFalse(d.settings) }
    @Test fun onlyANewerVersionIsOffered() { assertTrue(Updates.newer("0.3.1", "0.3.0")); assertTrue(Updates.newer("0.10", "0.9.9")); assertFalse(Updates.newer("0.3.0", "0.3.0")); assertFalse(Updates.newer("0.2.9", "0.3")) }
    private fun Deck.now() = book.now
    @Test fun welcomeGoesToSignIn() { open(false); shot("5-welcome"); rule.onNodeWithText("Войти в TikTok").performClick(); pass(600); assertTrue(d.book.now.welcomed); assertEquals("https://www.tiktok.com/login", hands.log.last()); shot("6-after") }
    @Test fun troubleIsSaidAndMended() { open(); hands.net = false; d.broke(); pass(400); rule.onNodeWithText("Нет интернета").assertExists(); shot("7-offline"); hands.net = true; rule.onNodeWithText("Обновить").performClick(); pass(400); assertEquals("again", hands.log.last()); d.broke(); pass(300); rule.onNodeWithText("TikTok не ответил", substring = true).assertExists(); d.loading(30); pass(300); assertFalse(d.broken) }
    @Test fun screenRests() { open(); d.said("play"); assertTrue(d.plays); d.said("rest"); assertFalse(d.plays); pass(1500); var n = 0; val h = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { x, _ -> if (x.isNotEmpty()) n++ }; pass(3000); h.dispose(); println("DRAWN resting $n"); assertTrue("$n", n <= 3) }
}