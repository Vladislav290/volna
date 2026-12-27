package io.github.volna.phone

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.*
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import io.github.volna.core.Shield
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

/** What the page tells the app. All calls come on the main thread. */
interface Ear {
    fun at(url: String)
    fun loading(part: Int)
    fun broken()
    fun said(word: String)
    fun outside(uri: Uri)
    fun pick(params: WebChromeClient.FileChooserParams, done: ValueCallback<Array<Uri>>): Boolean
    fun died()
    fun noDownload()
}

/** The full site of TikTok in the system's own browser engine, dressed for a phone and without its counters. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class Page(c: Context, private val shield: () -> Boolean, private val ear: Ear) : WebView(c) {
    val cut = AtomicInteger()
    private val script: String = run { val text = { n: String -> c.assets.open(n).bufferedReader().use { it.readText() } }; "window.__volnaCss=${JSONObject.quote(text("page.css"))};\n" + text("page.js") }
    private val early = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    private var failed = false

    init {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.BLACK); overScrollMode = OVER_SCROLL_NEVER; isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false
        settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false
            useWideViewPort = false; loadWithOverviewMode = false; textZoom = 100; setSupportMultipleWindows(true); javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false; allowContentAccess = false; setGeolocationEnabled(false); mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW; safeBrowsingEnabled = true
            // The same as "Desktop site" in Chrome: the short mobile site hides comments behind the TikTok app
            val chrome = Regex("Chrome/(\\d+)").find(userAgentString)?.groupValues?.get(1) ?: "140"
            userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chrome.0.0.0 Safari/537.36"
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) runCatching {
            val now = WebSettingsCompat.getUserAgentMetadata(settings)
            WebSettingsCompat.setUserAgentMetadata(settings, androidx.webkit.UserAgentMetadata.Builder(now).setMobile(false).setPlatform("Linux").setPlatformVersion("").setModel("").build())
        }
        CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(this@Page, false) }
        val here = setOf("https://www.tiktok.com")
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) WebViewCompat.addWebMessageListener(this, "volna", here) { _, m, _, main, _ -> if (main) m.data?.take(16)?.let(ear::said) }
        if (early) WebViewCompat.addDocumentStartJavaScript(this, script, here)
        setDownloadListener { _, _, _, _, _ -> ear.noDownload() }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (Shield.inside(r.url.toString())) return false
                if (r.isForMainFrame && r.hasGesture() && r.url.scheme == "https") ear.outside(r.url)
                // A frame inside the page may go where it likes over a safe line; the page itself may not leave TikTok
                return r.isForMainFrame || r.url.scheme != "https"
            }
            /** Runs on a thread of the engine. */
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = if (!r.isForMainFrame && shield() && Shield.cuts(r.url.toString())) { cut.incrementAndGet(); nothing(r) } else null
            override fun onPageStarted(v: WebView, url: String, icon: android.graphics.Bitmap?) { failed = false; ear.at(url); if (!early) evaluateJavascript(script, null) }
            override fun onPageFinished(v: WebView, url: String) { if (!early && Shield.inside(url)) evaluateJavascript(script, null); if (!failed) ear.loading(100) }
            override fun doUpdateVisitedHistory(v: WebView, url: String, again: Boolean) { ear.at(url); evaluateJavascript("window.__volna&&__volna.dress()", null) }
            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) { failed = true; ear.broken() } }
            override fun onReceivedSslError(v: WebView, h: SslErrorHandler, e: android.net.http.SslError) { h.cancel() }
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { ear.died(); return true }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) { if (!failed) ear.loading(p) }
            override fun onPermissionRequest(r: PermissionRequest) { r.deny() }
            override fun onGeolocationPermissionsShowPrompt(o: String, cb: GeolocationPermissions.Callback) { cb.invoke(o, false, false) }
            override fun onShowFileChooser(v: WebView, done: ValueCallback<Array<Uri>>, p: FileChooserParams) = ear.pick(p, done)
            /** A link that wants a window of its own: TikTok stays here, everything else goes to the browser. */
            override fun onCreateWindow(v: WebView, dialog: Boolean, gesture: Boolean, m: Message): Boolean {
                if (!gesture) return false
                val small = WebView(v.context)
                small.webViewClient = object : WebViewClient() { override fun shouldOverrideUrlLoading(w: WebView, r: WebResourceRequest): Boolean { val u = r.url; if (Shield.inside(u.toString())) this@Page.loadUrl(u.toString()) else if (u.scheme == "https") ear.outside(u); w.post { w.destroy() }; return true } }
                (m.obj as WebViewTransport).webView = small; m.sendToTarget(); return true
            }
        }
    }

    private fun nothing(r: WebResourceRequest): WebResourceResponse {
        val from = r.requestHeaders.entries.firstOrNull { it.key.equals("origin", true) }?.value ?: "https://www.tiktok.com"
        return WebResourceResponse("text/plain", "utf-8", 204, "No Content", mapOf("Access-Control-Allow-Origin" to from, "Access-Control-Allow-Credentials" to "true", "Access-Control-Allow-Headers" to "content-type", "Access-Control-Allow-Methods" to "GET, POST, OPTIONS"), ByteArrayInputStream(ByteArray(0)))
    }

    fun go(mark: String, path: String) = evaluateJavascript("window.__volna?(__volna.go('$mark','$path'),1):0") { if (it != "1") loadUrl("https://www.tiktok.com$path") }
    /** The picture and the sound stop with the app and go on where they were. */
    fun sleep() { evaluateJavascript("window.__volna&&__volna.hush()", null); onPause() }
    fun wake() { onResume(); evaluateJavascript("window.__volna&&__volna.wake()", null) }

    companion object {
        const val HOME = "https://www.tiktok.com/foryou"
        fun forget(done: () -> Unit) { WebStorage.getInstance().deleteAllData(); CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush(); done() } }
        fun chooser(p: WebChromeClient.FileChooserParams): Intent = Intent.createChooser(p.createIntent(), null).apply { if (p.acceptTypes.any { it.startsWith("video") || it.startsWith(".mp4") } || p.acceptTypes.all { it.isBlank() }) putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE))) }
    }
}