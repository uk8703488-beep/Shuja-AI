package com.funnytoon.ai.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Wrapper around Android's built-in Text-to-Speech (free, offline on most phones). */
class TtsHelper(context: Context) {
    @Volatile var ready = false
        private set
    private var tts: TextToSpeech? = null
    private val waiting = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                val res = engine.setLanguage(Locale.getDefault())
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        utteranceId?.let { waiting.remove(it)?.complete(true) }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        utteranceId?.let { waiting.remove(it)?.complete(false) }
                    }
                })
                ready = true
            }
        }
    }

    fun speak(text: String, pitch: Float) {
        val engine = tts ?: return
        if (!ready) return
        engine.setPitch(pitch)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        tts?.stop()
    }

    /** Writes the spoken text into a WAV file (used when exporting the video). */
    suspend fun synthesize(text: String, pitch: Float, file: File): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val id = UUID.randomUUID().toString()
        val done = CompletableDeferred<Boolean>()
        waiting[id] = done
        engine.setPitch(pitch)
        val r = engine.synthesizeToFile(text, null, file, id)
        if (r != TextToSpeech.SUCCESS) { waiting.remove(id); return false }
        val ok = withTimeoutOrNull(30_000) { done.await() } ?: false
        return ok && file.exists() && file.length() > 44
    }

    fun shutdown() {
        tts?.stop(); tts?.shutdown(); tts = null; ready = false
    }
}
