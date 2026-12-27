package io.github.volna

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.volna.core.Shield
import io.github.volna.core.Tab
import io.github.volna.core.tr
import io.github.volna.phone.Ear
import io.github.volna.phone.Page
import io.github.volna.ui.*

class MainActivity : ComponentActivity(), Hands, Ear {
    private val app get() = VolnaApp.of(this)
    private lateinit var deck: Deck
    private var page by mutableStateOf<Page?>(null)
    private var awake = false
    private var deaths = 0
    private var wanted: ValueCallback<Array<Uri>>? = null
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val got = WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data); wanted?.onReceiveValue(got); wanted = null
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        if (saved == null) Updates.start(this)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        deck = Deck(app.book, app.feel, this)
        if (app.book.now.welcomed) make(link(intent) ?: Page.HOME, saved?.getBundle("page"))
        setContent {
            val p by app.book.prefs.collectAsState()
            VolnaTheme(p) { CompositionLocalProvider(LocalFeel provides app.feel) {
                val bar = remember { SnackbarHostState() }
                LaunchedEffect(deck.trouble) { deck.trouble?.let { deck.trouble = null; bar.currentSnackbarData?.dismiss(); bar.showSnackbar(it) } }
                LaunchedEffect(deck.plays) { if (deck.plays) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                LaunchedEffect(deck.settings) { page?.let { deck.cut = it.cut.get() } }
                BackHandler { if (!deck.back()) moveTaskToBack(true) }
                Box(Modifier.fillMaxSize()) {
                    VolnaScreens(deck) { m -> page?.let { w -> key(w) { AndroidView({ (w.parent as? ViewGroup)?.removeView(w); w }, m) } } }
                    SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp, 0.dp, 12.dp, 72.dp)) { Snackbar(it) }
                }
            } }
        }
    }
    private fun make(url: String, state: Bundle? = null) {
        val w = runCatching { Page(this, { app.book.now.shield }, this) }.getOrElse { deck.trouble = tr("Android System WebView не запускается. Обнови его в Google Play.", "Android System WebView does not start. Update it in Google Play."); deck.broke(); return }
        page = w; if (!awake) w.onPause()
        if (state == null || w.restoreState(state) == null) w.loadUrl(url)
    }
    private fun link(i: Intent?) = i?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString?.takeIf(Shield::inside)

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); Updates.start(this, i); link(i)?.let(::open) }
    override fun onStart() { super.onStart(); awake = true; page?.wake() }
    override fun onStop() { awake = false; page?.sleep(); android.webkit.CookieManager.getInstance().flush(); super.onStop() }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); page?.let { w -> o.putBundle("page", Bundle().also { w.saveState(it) }) } }
    override fun onDestroy() { wanted?.onReceiveValue(null); wanted = null; drop(); super.onDestroy() }
    private fun drop() { page?.let { page = null; (it.parent as? ViewGroup)?.removeView(it); it.destroy() } }

    // ---- what the screens ask
    override fun tab(t: Tab) { val w = page ?: return make("https://www.tiktok.com${t.path}"); w.go(t.mark, t.path) }
    override fun open(url: String) { val w = page; if (w == null) make(url) else w.loadUrl(url) }
    override fun back(): Boolean { val w = page ?: return false; if (!w.canGoBack()) return false; w.goBack(); return true }
    override fun again() { val w = page; if (w == null) make(Page.HOME) else w.reload() }
    override fun forget() { Page.forget { drop(); app.book.set { it.copy(welcomed = false) }; deck.at(Page.HOME) } }
    override fun share(url: String) { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url), null)) }
    private val net get() = getSystemService(ConnectivityManager::class.java)
    override fun network() = net.getNetworkCapabilities(net.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    // ---- what the page says
    override fun at(url: String) = deck.at(url)
    override fun loading(part: Int) = deck.loading(part)
    override fun broken() = deck.broke()
    override fun said(word: String) = deck.said(word)
    override fun outside(uri: Uri) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)) }.onFailure { deck.trouble = tr("Нет браузера", "No browser") } }
    override fun pick(params: WebChromeClient.FileChooserParams, done: ValueCallback<Array<Uri>>): Boolean { wanted?.onReceiveValue(null); wanted = done; return runCatching { picker.launch(Page.chooser(params)) }.onFailure { wanted = null }.isSuccess }
    /** The system stopped the engine, mostly for want of memory: a new one takes over, but not for ever. */
    override fun died() { val at = deck.url; drop(); if (deaths++ < 3) make(at) else deck.broke() }
    override fun noDownload() { deck.trouble = tr("Скачивание пока не сделано", "Downloads are not built yet") }
}