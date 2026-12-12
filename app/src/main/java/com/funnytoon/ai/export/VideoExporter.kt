package com.funnytoon.ai.export

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.funnytoon.ai.audio.AudioTools
import com.funnytoon.ai.model.Project
import com.funnytoon.ai.render.SceneRenderer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Turns a project into a real MP4 (H.264 video + AAC audio), 720x1280 = 9:16, 30 fps.
 * Uses only Android's built-in MediaCodec / MediaMuxer. No internet, no paid service.
 */
class VideoExporter {
    companion object {
        const val W = 720
        const val H = 1280
        const val FPS = 30
    }

    private class Sample(val data: ByteArray, val info: MediaCodec.BufferInfo)

    /** Blocking. Call from a background thread. [audio] is 44.1 kHz mono PCM as long as the video. */
    fun export(project: Project, audio: ShortArray, out: File, onProgress: (Float) -> Unit) {
        // 1) audio -> AAC (kept in memory, it is small)
        val (audioFormat, audioSamples) = encodeAac(audio)
        onProgress(0.05f)

        // 2) video encoder fed through a Surface we draw on
        val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, W, H).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val venc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        venc.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = venc.createInputSurface()
        venc.start()
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var started = false
        var vTrack = -1
        var aTrack = -1
        var outCount = 0L
        val info = MediaCodec.BufferInfo()

        fun drain(end: Boolean) {
            while (true) {
                val idx = venc.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
                when {
                    idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        vTrack = muxer.addTrack(venc.outputFormat)
                        aTrack = muxer.addTrack(audioFormat)
                        muxer.start(); started = true
                        for (s in audioSamples) muxer.writeSampleData(aTrack, ByteBuffer.wrap(s.data), s.info)
                    }
                    idx >= 0 -> {
                        val buf = venc.getOutputBuffer(idx)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && started) {
                            buf.position(info.offset); buf.limit(info.offset + info.size)
                            // Canvas frames carry "wall clock" times, so we stamp our own: exactly 1/30 s apart.
                            info.presentationTimeUs = outCount * 1_000_000L / FPS
                            outCount++
                            muxer.writeSampleData(vTrack, buf, info)
                        }
                        venc.releaseOutputBuffer(idx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        }

        try {
            val renderer = SceneRenderer()
            val frames = (project.totalMs.toLong() * FPS / 1000).toInt()
            for (f in 0 until frames) {
                val ms = (f * 1000L / FPS).toInt()
                val (sceneIndex, local) = project.locate(ms)
                val canvas = surface.lockCanvas(null)
                try {
                    renderer.draw(canvas, W.toFloat(), H.toFloat(), project.scenes[sceneIndex], local)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drain(false)
                if (f % 5 == 0) onProgress(0.05f + 0.95f * f / frames)
            }
            venc.signalEndOfInputStream()
            drain(true)
            onProgress(1f)
        } catch (e: Exception) {
            out.delete()
            throw e
        } finally {
            runCatching { venc.stop() }
            runCatching { venc.release() }
            runCatching { surface.release() }
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun encodeAac(pcm: ShortArray): Pair<MediaFormat, List<Sample>> {
        val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, AudioTools.RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        enc.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        enc.start()
        val samples = ArrayList<Sample>()
        val info = MediaCodec.BufferInfo()
        var pos = 0
        var inDone = false
        var outDone = false
        var outFormat: MediaFormat? = null
        try {
            while (!outDone) {
                if (!inDone) {
                    val i = enc.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = enc.getInputBuffer(i)!!
                        buf.clear()
                        val n = minOf(2048, pcm.size - pos)
                        val ptsUs = pos * 1_000_000L / AudioTools.RATE
                        if (n <= 0) {
                            enc.queueInputBuffer(i, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true
                        } else {
                            buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm, pos, n)
                            enc.queueInputBuffer(i, 0, n * 2, ptsUs, 0); pos += n
                        }
                    }
                }
                val o = enc.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outFormat = enc.outputFormat
                } else if (o >= 0) {
                    val b = enc.getOutputBuffer(o)!!
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0) {
                        val bytes = ByteArray(info.size)
                        b.position(info.offset); b.limit(info.offset + info.size); b.get(bytes)
                        val bi = MediaCodec.BufferInfo()
                        bi.set(0, info.size, info.presentationTimeUs, info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv())
                        samples.add(Sample(bytes, bi))
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                    enc.releaseOutputBuffer(o, false)
                }
            }
        } finally {
            runCatching { enc.stop() }
            runCatching { enc.release() }
        }
        return (outFormat ?: fmt) to samples
    }
}
