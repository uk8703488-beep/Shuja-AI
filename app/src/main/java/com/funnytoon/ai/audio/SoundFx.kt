package com.funnytoon.ai.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.funnytoon.ai.model.Sfx
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Sound effects are generated in code (no sound files, no downloads, no copyright worries). */
object SoundFx {
    const val RATE = 44100
    private val handler = Handler(Looper.getMainLooper())

    private fun synth(seconds: Float, square: Boolean = false, freq: (Double) -> Double, amp: (Double) -> Double): ShortArray {
        val n = (seconds * RATE).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val p = i / n.toDouble()
            phase += 2 * PI * freq(p) / RATE
            val wave = if (square) (if (sin(phase) >= 0) 1.0 else -1.0) * 0.6 else sin(phase)
            (wave * amp(p) * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun pcm(s: Sfx): ShortArray? = when (s) {
        Sfx.NONE -> null
        Sfx.BOING -> synth(0.6f, freq = { p -> 300 + 250 * sin(p * 22) * (1 - p) }, amp = { p -> 1 - p })
        Sfx.POP -> synth(0.12f, freq = { p -> 900 - 700 * p }, amp = { p -> (1 - p) * (1 - p) })
        Sfx.HONK -> synth(0.45f, square = true, freq = { 230.0 }, amp = { p -> minOf(1.0, p * 20) * (1 - p * 0.4) })
        Sfx.DING -> synth(0.8f, freq = { 1320.0 }, amp = { p -> (1 - p) * (1 - p) })
    }

    /** Plays the effect right now through the speaker. */
    fun play(s: Sfx) {
        val data = pcm(s) ?: return
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC).build()
            track.write(data, 0, data.size)
            track.play()
            handler.postDelayed({ runCatching { track.release() } }, (data.size * 1000L / RATE) + 300)
        } catch (e: Exception) {
            // Sound effects are optional; never crash because of them.
        }
    }
}
