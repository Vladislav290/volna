package io.github.volna

import android.app.Application
import android.content.Context
import io.github.volna.core.Prefs
import io.github.volna.phone.Feel
import io.github.volna.phone.SafeDisk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

interface Disk { fun read(): String?; fun write(text: String) }

class Book(private val disk: Disk, scope: CoroutineScope) {
    private val state = MutableStateFlow(runCatching { disk.read()?.let(Prefs::of) }.getOrNull() ?: Prefs())
    val prefs: StateFlow<Prefs> = state
    val now get() = state.value
    init { scope.launch(Dispatchers.IO) { state.drop(1).conflate().collect { runCatching { disk.write(it.toJson()) }; kotlinx.coroutines.delay(400) } } }
    fun set(f: (Prefs) -> Prefs) { state.value = f(state.value) }
}

class VolnaApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val book by lazy { Book(SafeDisk(this), scope) }
    val feel by lazy { Feel(this) { book.now } }
    companion object { fun of(c: Context) = c.applicationContext as VolnaApp }
}