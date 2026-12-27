package io.github.volna.phone

import kotlin.math.*

/**
 * Soft wooden notes, like a felt mallet on a marimba: low pitch, rounded attack, quick natural decay, quiet.
 * Nothing here goes above 880 Hz as a base tone; a test keeps the energy above 2.5 kHz next to nothing.
 */
object Sounds {
    const val FS = 48_000
    private class Note(val at: Double, val hz: Double, val level: Double = 1.0, val ring: Double = 0.16)

    private fun play(sec: Double, vararg notes: Note): ShortArray {
        val n = (sec * FS).toInt(); val out = ShortArray(n * 2); val fade = 0.05 * FS
        for (i in 0 until n) {
            val now = i.toDouble() / FS; var v = 0.0
            for (o in notes) {
                val t = now - o.at
                if (t < 0) continue
                val rise = if (t < 0.012) 0.5 - 0.5 * cos(PI * t / 0.012) else 1.0
                v += o.level * rise * (exp(-t / o.ring) * sin(2 * PI * o.hz * t) + 0.12 * exp(-t / (o.ring * 0.35)) * sin(4 * PI * o.hz * t))
            }
            val s = (v * 0.14 * min(1.0, (n - i) / fade) * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            out[i * 2] = s; out[i * 2 + 1] = s
        }
        return out
    }

    private const val G3 = 196.0; private const val C4 = 261.63; private const val E4 = 329.63; private const val G4 = 392.0; private const val A4 = 440.0; private const val C5 = 523.25; private const val E5 = 659.25

    val tap by lazy { play(0.14, Note(0.0, C4, 0.45, 0.035)) }
    val snap by lazy { play(0.2, Note(0.0, G3, 0.8, 0.05)) }
    val go by lazy { play(0.7, Note(0.0, G4, 0.8), Note(0.11, C5, 0.9, 0.2)) }
    val turn by lazy { play(0.55, Note(0.0, E4, 0.9, 0.12), Note(0.1, A4, 0.8, 0.16)) }
    val arrive by lazy { play(1.3, Note(0.0, C4, 0.8, 0.22), Note(0.13, E4, 0.8, 0.24), Note(0.26, G4, 0.85, 0.28), Note(0.42, E5, 0.5, 0.34)) }
    val heart by lazy { play(0.45, Note(0.0, C4, 0.8, 0.07), Note(0.09, G4, 0.8, 0.14)) }
    val fail by lazy { play(0.5, Note(0.0, E4, 0.7, 0.09), Note(0.12, C4, 0.8, 0.13)) }
    val all get() = mapOf("tap" to tap, "snap" to snap, "go" to go, "turn" to turn, "arrive" to arrive, "fail" to fail, "heart" to heart)
}