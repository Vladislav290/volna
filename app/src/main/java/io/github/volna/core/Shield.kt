package io.github.volna.core

import java.net.URI

/** Which requests of the page are cut off, and which pages may open inside the app. */
object Shield {
    private val HOMES = listOf("tiktok.com", "tiktokv.com", "tiktokv.eu", "tiktokv.us", "tiktokw.eu", "tiktokw.com", "tiktokw.us", "byteoversea.com", "ibytedtos.com")
    /** Counters of TikTok: "mcs" collects what is watched and pressed, "mon" how the page runs, "log" both. */
    private val COUNTER = Regex("^(mcs|mon|log)[0-9]*[-.]")
    private val PATHS = listOf("/screen_time/upload", "/app_open_times/upload", "/api/monitor/collect", "/monitor_browser/collect")
    private val OTHERS = listOf("google-analytics.com", "googletagmanager.com", "doubleclick.net", "googlesyndication.com", "googleadservices.com", "connect.facebook.net", "analytics.tiktok.com", "ads.tiktok.com", "app-measurement.com", "appsflyer.com", "sentry.io", "hotjar.com", "bat.bing.com", "scorecardresearch.com")

    private fun part(url: String): Pair<String, String>? = runCatching { val s = url.substringBefore('?').substringBefore('#'); val u = URI(s); (u.host ?: return null).lowercase() to (u.path ?: "") }.getOrNull()
    private fun String.of(home: String) = this == home || endsWith(".$home")

    fun cuts(url: String): Boolean {
        val (host, path) = part(url) ?: return false
        return OTHERS.any { host.of(it) } || HOMES.any { host.of(it) } && (COUNTER.containsMatchIn(host) || PATHS.any { it in path })
    }

    /** Only TikTok itself opens inside; an address like tiktok.com.evil.com does not pass. */
    fun inside(url: String): Boolean = url.startsWith("https://") && part(url)?.first?.of("tiktok.com") == true

    /** Pages where the video takes the whole screen. */
    fun full(url: String): Boolean { val p = part(url)?.second?.trimEnd('/') ?: return false; return p.isEmpty() || p == "/foryou" || p == "/following" || p == "/en" || Regex("^/@[^/]+/(video|photo)/\\d+").containsMatchIn(p) }

    fun tab(url: String): Tab? { val p = part(url)?.second?.trimEnd('/') ?: return null; return when { p == "/following" -> Tab.FOLLOWING; p == "/explore" || p.startsWith("/search") || p.startsWith("/tag/") -> Tab.FIND; p.startsWith("/messages") -> Tab.INBOX; p.isEmpty() || p == "/foryou" -> Tab.FEED; else -> null } }

    fun search(words: String): String = "https://www.tiktok.com/search?q=" + java.net.URLEncoder.encode(words.trim(), "UTF-8")
}

/** [mark] is the name of the site's own button, [path] the address when that button is missing. */
enum class Tab(val mark: String, val path: String) { FEED("nav-foryou", "/foryou"), FOLLOWING("nav-following", "/following"), FIND("nav-explore", "/explore"), INBOX("nav-messages", "/messages"), ME("nav-profile", "/profile") }