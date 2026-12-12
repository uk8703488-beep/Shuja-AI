package com.funnytoon.ai.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/** One sound placed on the video timeline. */
class Clip(val startMs: Int, val pcm: ShortArray, val gain: Float)

/** Decodes audio files to 44.1 kHz mono PCM and mixes everything into one track. */
object AudioTools {
    const val RATE = 44100

    /** Returns 44.1 kHz mono samples, or null if the file can't be read. */
    fun decode(path: String, maxMs: Int): ShortArray? = try {
        if (path.endsWith(".wav", ignoreCase = true)) readWav(path) else decodeWithCodec(path, maxMs)
    } catch (e: Exception) {
        null
    }

    private fun toMono44k(src: ShortArray, channels: Int, rate: Int): ShortArray {
        val mono = if (channels <= 1) src else ShortArray(src.size / channels) { i ->
            var sum = 0
            for (c in 0 until channels) sum += src[i * channels + c]
            (sum / channels).toShort()
        }
        if (rate == RATE || mono.isEmpty()) return mono
        val outLen = (mono.size.toLong() * RATE / rate).toInt()
        return ShortArray(outLen) { i ->
            val pos = i.toDouble() * rate / RATE
            val i0 = pos.toInt().coerceAtMost(mono.size - 1)
            val i1 = (i0 + 1).coerceAtMost(mono.size - 1)
            val frac = pos - i0
            (mono[i0] * (1 - frac) + mono[i1] * frac).toInt().toShort()
        }
    }

    private fun readWav(path: String): ShortArray? {
        val b = ByteBuffer.wrap(File(path).readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        if (b.limit() < 44) return null
        var pos = 12
        var ch = 1; var rate = 22050; var bits = 16
        while (pos + 8 <= b.limit()) {
            val id = String(ByteArray(4) { b.get(pos + it) }, Charsets.US_ASCII)
            var size = b.getInt(pos + 4)
            if (id == "fmt ") {
                ch = b.getShort(pos + 10).toInt(); rate = b.getInt(pos + 12); bits = b.getShort(pos + 22).toInt()
            } else if (id == "data") {
                if (bits != 16) return null
                val remaining = b.limit() - pos - 8
                if (size <= 0 || size > remaining) size = remaining
                val s = ShortArray(size / 2) { b.getShort(pos + 8 + it * 2) }
                return toMono44k(s, ch, rate)
            }
            if (size < 0) return null
            pos += 8 + size + (size and 1)
        }
        return null
    }

    private fun decodeWithCodec(path: String, maxMs: Int): ShortArray? {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(path)
            var track = -1
            for (i in 0 until ex.trackCount) {
                if (ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { track = i; break }
            }
            if (track < 0) return null
            ex.selectTrack(track)
            val fmt = ex.getTrackFormat(track)
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val limitBytes = rate.toLong() * ch * 2 * maxMs / 1000
            val out = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            while (!outDone) {
                if (!inDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o >= 0) {
                    val ob = codec.getOutputBuffer(o)!!
                    val chunk = ByteArray(info.size)
                    ob.position(info.offset); ob.limit(info.offset + info.size); ob.get(chunk)
                    out.write(chunk)
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || out.size() >= limitBytes) outDone = true
                } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
            }
            codec.stop(); codec.release()
            val bytes = out.toByteArray()
            val s = ShortArray(bytes.size / 2)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s)
            return toMono44k(s, ch, rate)
        } finally {
            ex.release()
        }
    }

    /** Mixes clips (+ optional looping music) into one mono track exactly [totalMs] long. */
    fun mix(totalMs: Int, clips: List<Clip>, music: ShortArray?, musicGain: Float): ShortArray {
        val n = (totalMs.toLong() * RATE / 1000).toInt()
        val acc = FloatArray(n)
        if (music != null && music.isNotEmpty()) {
            for (i in 0 until n) acc[i] += music[i % music.size] * musicGain
        }
        for (clip in clips) {
            val off = (clip.startMs.toLong() * RATE / 1000).toInt()
            for (i in clip.pcm.indices) {
                val j = off + i
                if (j >= n) break
                acc[j] += clip.pcm[i] * clip.gain
            }
        }
        return ShortArray(n) { acc[it].coerceIn(-32768f, 32767f).toInt().toShort() }
    }

    /** Cuts a clip so it never runs past the end of its scene. */
    fun fit(pcm: ShortArray, maxMs: Int): ShortArray = pcm.copyOf(min(pcm.size, maxMs * RATE / 1000))
}
