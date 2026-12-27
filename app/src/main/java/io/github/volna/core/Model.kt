package io.github.volna.core

import org.json.JSONObject
import java.util.Locale

/** Russian for those who read it, English for everyone else. */
var russian: Boolean = Locale.getDefault().language in setOf("ru", "uk", "be", "kk")
fun tr(ru: String, en: String) = if (russian) ru else en

/** What the app itself remembers. Everything else, the account too, lives in the page of TikTok. */
data class Prefs(val hue: Int = 5, val haptics: Boolean = true, val sounds: Boolean = false, val shield: Boolean = true, val welcomed: Boolean = false) {
    fun toJson(): String = JSONObject().put("hu", hue).put("hp", haptics).put("so", sounds).put("sh", shield).put("we", welcomed).toString()
    companion object {
        fun of(text: String): Prefs { val j = JSONObject(text); val d = Prefs(); return Prefs(j.optInt("hu", d.hue), j.optBoolean("hp", d.haptics), j.optBoolean("so", d.sounds), j.optBoolean("sh", d.shield), j.optBoolean("we", d.welcomed)) }
    }
}