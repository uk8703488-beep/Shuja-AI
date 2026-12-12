package com.funnytoon.ai

import android.app.Application
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.funnytoon.ai.audio.AudioTools
import com.funnytoon.ai.audio.Clip
import com.funnytoon.ai.audio.SoundFx
import com.funnytoon.ai.audio.TtsHelper
import com.funnytoon.ai.data.FileActions
import com.funnytoon.ai.data.ProjectStore
import com.funnytoon.ai.export.VideoExporter
import com.funnytoon.ai.model.Project
import com.funnytoon.ai.model.Scene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val store = ProjectStore(ctx)
    private val tts = TtsHelper(ctx)

    var project by mutableStateOf<Project?>(null); private set
    var selected by mutableIntStateOf(0)
    var playing by mutableStateOf(false); private set
    var timeMs by mutableIntStateOf(0); private set
    var recording by mutableStateOf(false); private set
    var exportProgress by mutableStateOf<Float?>(null); private set
    var exportedFile by mutableStateOf<File?>(null)
    var message by mutableStateOf<String?>(null)

    private var playJob: Job? = null
    private var musicPlayer: MediaPlayer? = null
    private var voicePlayer: MediaPlayer? = null
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null

    fun load(id: String) {
        if (project?.id == id) return
        project = store.load(id)
        selected = 0
        if (project == null) message = "Could not open this project."
    }

    // ------------------------------------------------------------ editing
    private fun commit(p: Project) {
        val np = p.copy(updatedAt = System.currentTimeMillis())
        project = np
        store.save(np)
    }

    fun rename(name: String) { project?.let { commit(it.copy(name = name.take(40))) } }

    fun updateScene(f: (Scene) -> Scene) {
        val p = project ?: return
        val list = p.scenes.toMutableList()
        val i = selected.coerceIn(0, list.lastIndex)
        list[i] = f(list[i])
        commit(p.copy(scenes = list))
    }

    fun select(i: Int) { stopPlayback(); selected = i }

    fun addScene() {
        val p = project ?: return
        if (p.scenes.size >= 12) { message = "Maximum 12 scenes per video."; return }
        stopPlayback()
        val last = p.scenes.last()
        commit(p.copy(scenes = p.scenes + Scene(bg = last.bg, left = last.left, right = last.right)))
        selected = p.scenes.size
    }

    fun duplicateScene() {
        val p = project ?: return
        if (p.scenes.size >= 12) { message = "Maximum 12 scenes per video."; return }
        stopPlayback()
        val copy = p.scenes[selected].copy(id = UUID.randomUUID().toString(), voicePath = null)
        val list = p.scenes.toMutableList().also { it.add(selected + 1, copy) }
        commit(p.copy(scenes = list))
        selected += 1
    }

    fun deleteScene() {
        val p = project ?: return
        if (p.scenes.size <= 1) { message = "A video needs at least one scene."; return }
        stopPlayback()
        val list = p.scenes.toMutableList().also { it.removeAt(selected) }
        commit(p.copy(scenes = list))
        selected = selected.coerceAtMost(list.lastIndex)
    }

    // ------------------------------------------------------------ audio preview
    private fun pitchFor(s: Scene) = (if (s.speaker == 0) s.left else s.right)?.pitch ?: 1f

    /** Plays sound effect + voice of one scene (used by playback and the "Hear it" button). */
    fun startSceneAudio(s: Scene) {
        SoundFx.play(s.sfx)
        val vp = s.voicePath
        if (vp != null && File(vp).exists()) {
            playVoiceFile(vp)
        } else if (s.useTts && s.dialogue.isNotBlank()) {
            if (!tts.ready) message = "Text-to-Speech is not ready. Check your phone's TTS settings."
            else tts.speak(s.dialogue, pitchFor(s))
        }
    }

    private fun playVoiceFile(path: String) {
        runCatching { voicePlayer?.release() }
        voicePlayer = try {
            MediaPlayer().apply { setDataSource(path); prepare(); start() }
        } catch (e: Exception) { message = "Could not play the recording."; null }
    }

    private fun startMusic(p: Project) {
        val path = p.musicPath ?: return
        if (!File(path).exists()) return
        runCatching { musicPlayer?.release() }
        musicPlayer = try {
            MediaPlayer().apply { setDataSource(path); isLooping = true; setVolume(0.3f, 0.3f); prepare(); start() }
        } catch (e: Exception) { message = "Could not play the music file."; null }
    }

    fun play() {
        val p = project ?: return
        if (recording) return
        stopPlayback()
        playing = true
        startMusic(p)
        playJob = viewModelScope.launch {
            val t0 = System.nanoTime()
            var last = -1
            while (isActive) {
                val now = ((System.nanoTime() - t0) / 1_000_000L).toInt()
                if (now >= p.totalMs) break
                timeMs = now
                val i = p.locate(now).first
                if (i != last) { last = i; selected = i; startSceneAudio(p.scenes[i]) }
                delay(16)
            }
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playJob?.cancel(); playJob = null
        playing = false
        tts.stop()
        runCatching { voicePlayer?.release() }; voicePlayer = null
        runCatching { musicPlayer?.release() }; musicPlayer = null
    }

    // ------------------------------------------------------------ recording own voice
    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()

    fun startRecording() {
        val p = project ?: return
        stopPlayback()
        try {
            val dir = File(ctx.filesDir, "voices").apply { mkdirs() }
            val f = File(dir, "${p.scenes[selected].id}.m4a")
            if (f.exists()) f.delete()
            val r = newRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96_000)
            r.setOutputFile(f.absolutePath)
            r.prepare(); r.start()
            recorder = r; recordingFile = f; recording = true
        } catch (e: Exception) {
            message = "Could not start recording: ${e.message}"
            runCatching { recorder?.release() }; recorder = null; recording = false
        }
    }

    fun stopRecording() {
        val r = recorder ?: return
        try {
            r.stop()
            val f = recordingFile
            updateScene { it.copy(voicePath = f?.absolutePath) }
        } catch (e: RuntimeException) {
            message = "Recording was too short. Try again."
            recordingFile?.delete()
        }
        runCatching { r.release() }
        recorder = null; recording = false
    }

    fun removeVoice() {
        project?.scenes?.getOrNull(selected)?.voicePath?.let { File(it).delete() }
        updateScene { it.copy(voicePath = null) }
    }

    // ------------------------------------------------------------ music
    fun setMusic(uri: Uri) {
        val p = project ?: return
        viewModelScope.launch {
            try {
                val (path, name) = withContext(Dispatchers.IO) {
                    val name = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "music"
                    val ext = name.substringAfterLast('.', "mp3").lowercase()
                    val dir = File(ctx.filesDir, "music").apply { mkdirs() }
                    val dest = File(dir, "${p.id}_${System.currentTimeMillis()}.$ext")
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { input.copyTo(it) }
                    } ?: error("Cannot open file")
                    dest.absolutePath to name
                }
                project?.let { commit(it.copy(musicPath = path, musicName = name)) }
            } catch (e: Exception) {
                message = "Could not load that music file: ${e.message}"
            }
        }
    }

    fun clearMusic() {
        project?.let { p ->
            p.musicPath?.let { File(it).delete() }
            commit(p.copy(musicPath = null, musicName = null))
        }
    }

    // ------------------------------------------------------------ export
    fun export() {
        val p = project ?: return
        stopPlayback()
        exportedFile = null
        exportProgress = 0f
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.Default) { doExport(p) }
                exportedFile = file
            } catch (e: Exception) {
                message = "Export failed: ${e.message ?: e.javaClass.simpleName}"
            }
            exportProgress = null
        }
    }

    private suspend fun doExport(p: Project): File {
        val clips = mutableListOf<Clip>()
        var start = 0
        for (s in p.scenes) {
            val vp = s.voicePath
            if (vp != null && File(vp).exists()) {
                AudioTools.decode(vp, s.durationMs)?.let { clips += Clip(start, AudioTools.fit(it, s.durationMs), 1f) }
            } else if (s.useTts && s.dialogue.isNotBlank()) {
                val wav = File(ctx.cacheDir, "tts_${s.id}.wav")
                if (tts.synthesize(s.dialogue, pitchFor(s), wav)) {
                    AudioTools.decode(wav.absolutePath, s.durationMs)?.let { clips += Clip(start, AudioTools.fit(it, s.durationMs), 1f) }
                }
                wav.delete()
            }
            SoundFx.pcm(s.sfx)?.let { clips += Clip(start, it, 0.8f) }
            start += s.durationMs
        }
        val music = p.musicPath?.takeIf { File(it).exists() }?.let { AudioTools.decode(it, p.totalMs) }
        val audio = AudioTools.mix(p.totalMs, clips, music, 0.25f)

        val safe = p.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "cartoon" }
        val out = File(FileActions.videosDir(ctx), "FunnyToon_${safe}_${System.currentTimeMillis()}.mp4")
        VideoExporter().export(p, audio, out) { exportProgress = it }
        return out
    }

    override fun onCleared() {
        stopPlayback()
        runCatching { recorder?.release() }
        tts.shutdown()
    }
}
