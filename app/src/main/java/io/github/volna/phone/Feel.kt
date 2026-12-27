package io.github.volna.phone

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.*
import android.os.Vibrator
import android.os.VibratorManager
import io.github.volna.core.Prefs
import java.util.concurrent.Executors

/** Touch and sound as one thing. Uses the motor's own primitives where it has them, else drawn amplitude, else a plain tick. */
class Feel(c: Context?, private val prefs: () -> Prefs) {
    private val vib: Vibrator? = c?.getSystemService(VibratorManager::class.java)?.defaultVibrator?.takeIf { it.hasVibrator() }
    private val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
    private val rich = vib?.areAllPrimitivesSupported(PRIMITIVE_CLICK, PRIMITIVE_TICK, PRIMITIVE_LOW_TICK, PRIMITIVE_QUICK_RISE, PRIMITIVE_THUD) == true
    private val soft = vib?.hasAmplitudeControl() == true
    private val player = if (c == null) null else Executors.newSingleThreadExecutor { Thread(it, "sounds").apply { isDaemon = true } }

    init { player?.execute { Sounds.tap; Sounds.go } }

    /** Which of the three ways this motor allows. */
    val motor get() = when { vib == null -> 0; rich -> 3; soft -> 2; else -> 1 }

    private fun buzz(e: VibrationEffect) { if (prefs().haptics) runCatching { vib?.vibrate(e, touch) } }

    private fun play(usage: Int = AudioAttributes.USAGE_ASSISTANCE_SONIFICATION, pcm: () -> ShortArray) {
        if (!prefs().sounds) return
        player?.execute {
            runCatching {
                val data = pcm()
                val t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(Sounds.FS).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(data.size * 2).build()
                t.write(data, 0, data.size)
                t.notificationMarkerPosition = data.size / 2 - 1
                t.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(a: AudioTrack) { a.release() }
                    override fun onPeriodicNotification(a: AudioTrack) = Unit
                }, Handler(Looper.getMainLooper()))
                t.play()
            }
        }
    }

    private fun shape(ms: Int, compose: VibrationEffect.Composition.() -> Unit, curve: (Double) -> Double): VibrationEffect = when {
        rich -> VibrationEffect.startComposition().apply(compose).compose()
        soft -> { val n = (ms / 10).coerceAtLeast(1); VibrationEffect.createWaveform(LongArray(n) { 10 }, IntArray(n) { (curve(it.toDouble() / n).coerceIn(0.0, 1.0) * 255).toInt() }, -1) }
        else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    }

    fun tick() = buzz(shape(10, { addPrimitive(PRIMITIVE_TICK, 0.4f) }) { 0.4 })
    fun tap() { buzz(shape(20, { addPrimitive(PRIMITIVE_CLICK, 0.5f) }) { 0.6 * (1 - it) }); play { Sounds.tap } }

    /** A heart: a soft double knock. */
    fun heart() { buzz(shape(150, { addPrimitive(PRIMITIVE_CLICK, 0.75f); addPrimitive(PRIMITIVE_THUD, 0.7f, 80) }) { t -> if (t < 0.2 || t in 0.55..0.8) 0.85 else 0.0 }); play { Sounds.heart } }
    fun go() { buzz(shape(90, { addPrimitive(PRIMITIVE_QUICK_RISE, 0.55f); addPrimitive(PRIMITIVE_CLICK, 0.9f) }) { if (it < 0.7) it * 0.6 else 0.95 }); play { Sounds.go } }
    fun fail() { buzz(shape(160, { addPrimitive(PRIMITIVE_LOW_TICK, 0.7f); addPrimitive(PRIMITIVE_LOW_TICK, 0.5f, 80) }) { t -> if (t < 0.25 || t in 0.6..0.8) 0.5 else 0.0 }); play { Sounds.fail } }
}