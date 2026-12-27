package io.github.volna

import io.github.volna.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoreTest {
    @Test fun settingsSurvive() { val p = Prefs(142, false, true, false, true); assertEquals(p, Prefs.of(p.toJson())); assertEquals(Prefs(), Prefs.of("{}")); assertEquals("settings of 0.1 do not break it", Prefs(hue = 38, sounds = true, welcomed = true), Prefs.of("""{"th":"AMOLED","hu":38,"hp":true,"so":true,"we":true,"li":[]}""")) }
    /** Addresses seen on the real site on 2026-12-26. */
    @Test fun countersAreCut() {
        for (u in listOf("https://mcs16-normal-no1a.tiktokw.eu/v1/list", "https://mcs-ie2.tiktokw.eu/v1/list", "https://mon16-normal-no1a.tiktokv.eu/monitor_browser/collect/batch/?biz_id=x", "https://mon.tiktokv.com/x", "https://mon-i18n.tiktokv.com/x", "https://www.tiktok.com/node/extra/api/monitor/collect?event=t0", "https://www.tiktok.com/tiktok/v1/screen_time/upload/?a={}", "https://www.tiktok.com/tiktok/v1/app_open_times/upload/?x=[object Object]", "https://analytics.tiktok.com/i18n/pixel/events.js", "https://www.googletagmanager.com/gtag/js")) assertTrue(u, Shield.cuts(u))
    }
    @Test fun whatTheFeedNeedsStays() {
        for (u in listOf("https://www.tiktok.com/api/recommend/item_list/?count=6&url=https://mcs.tiktokw.eu/", "https://www.tiktok.com/api/comment/list/?aweme_id=1", "https://v16-webapp-prime.tiktok.com/video/tos/x", "https://p16-common-sign.tiktokcdn-eu.com/a.webp", "https://webmssdk16-normal-no1a.tiktokw.eu/web/report", "https://libraweb-ttp2.tiktokw.eu/x", "https://starling-ttp2.tiktokv.eu/text", "https://sf16-website-login.neutral.ttwstatic.com/a.js", "https://login.tiktok.com/x", "https://login-no1a.www.tiktok.com/passport/web/user/login/", "https://www.tiktok.com/ttwid/check/", "https://mon.example.org/", "not an address")) assertFalse(u, Shield.cuts(u))
    }
    @Test fun onlyTikTokOpensInside() {
        for (u in listOf("https://www.tiktok.com/@nasa", "https://vm.tiktok.com/ZM1/", "https://tiktok.com")) assertTrue(u, Shield.inside(u))
        for (u in listOf("http://www.tiktok.com/", "https://tiktok.com.evil.com/", "https://eviltiktok.com/", "https://evil.com/tiktok.com", "https://www.tiktok.com@evil.com/", "javascript:alert(1)", "intent://x", "snssdk1233://aweme", "")) assertFalse(u, Shield.inside(u))
    }
    @Test fun pagesAreKnown() {
        for (u in listOf("https://www.tiktok.com/", "https://www.tiktok.com/foryou?lang=ru", "https://www.tiktok.com/following", "https://www.tiktok.com/@a.b/video/7718806583827795222", "https://www.tiktok.com/@a/photo/77?x=1")) assertTrue(u, Shield.full(u))
        for (u in listOf("https://www.tiktok.com/@nasa", "https://www.tiktok.com/search?q=a", "https://www.tiktok.com/login", "https://www.tiktok.com/explore")) assertFalse(u, Shield.full(u))
        assertEquals(Tab.FEED, Shield.tab("https://www.tiktok.com/foryou")); assertEquals(Tab.FIND, Shield.tab("https://www.tiktok.com/search/user?q=x")); assertNull("comments keep the tab", Shield.tab("https://www.tiktok.com/@a/video/1")); assertEquals("https://www.tiktok.com/search?q=%D0%BA%D0%BE%D1%82+%26+x", Shield.search(" кот & x "))
    }
    /** Nothing of our own that counts, follows or advertises; no camera, microphone or place. */
    @Test fun thereIsNoTelemetryOfOurs() {
        val build = File("build.gradle.kts").readText().lowercase(); for (x in listOf("firebase", "analytics", "crashlytics", "facebook", "appsflyer", "adjust", "gms", "sentry", "admob")) assertFalse(x, x in build)
        val rights = Regex("uses-permission android:name=\"android.permission.(\\w+)\"").findAll(File("src/main/AndroidManifest.xml").readText()).map { it.groupValues[1] }.toSet(); assertEquals(setOf("INTERNET", "ACCESS_NETWORK_STATE", "VIBRATE", "REQUEST_INSTALL_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION"), rights)
        val hosts = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { Regex("https?://([\\w.-]+)").findAll(it.readText()).map { m -> m.groupValues[1] } }.toSet(); assertEquals(setOf("www.tiktok.com", "api.github.com"), hosts)
    }
}