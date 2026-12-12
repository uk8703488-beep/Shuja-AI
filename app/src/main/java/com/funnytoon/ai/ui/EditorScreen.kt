package com.funnytoon.ai.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.funnytoon.ai.EditorViewModel
import com.funnytoon.ai.data.FileActions
import com.funnytoon.ai.model.*

@Composable
fun EditorScreen(id: String, onBack: () -> Unit, vm: EditorViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(id) { vm.load(id) }
    LaunchedEffect(vm.message) {
        vm.message?.let { snackbar.showSnackbar(it); vm.message = null }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startRecording()
        else vm.message = "Microphone permission was denied. Allow it in Settings > Apps > FunnyToon AI > Permissions to record your voice."
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.setMusic(it) }
    }

    val project = vm.project
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = Cream) { pad ->
        if (project == null) {
            Column(Modifier.padding(pad).fillMaxSize()) {
                ScreenHeader("Editor", onBack)
                Text("Loading…", Modifier.padding(24.dp))
            }
            return@Scaffold
        }
        val index = vm.selected.coerceIn(0, project.scenes.lastIndex)
        val scene = project.scenes[index]
        val frame by produceState(0L) { while (true) withFrameNanos { value = it / 1_000_000L } }
        val localMs = if (vm.playing) project.locate(vm.timeMs).second else (frame % scene.durationMs).toInt()

        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader("Cartoon Creator") { vm.stopPlayback(); onBack() }

            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = project.name, onValueChange = vm::rename, singleLine = true,
                    label = { Text("Video title") }, modifier = Modifier.fillMaxWidth()
                )

                // ---------- preview (9:16)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ScenePreview(scene, localMs, Modifier.height(380.dp).aspectRatio(9f / 16f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.playing) {
                        Button(onClick = vm::stopPlayback, Modifier.weight(1f)) { Text("⏹ Stop") }
                    } else {
                        Button(onClick = vm::play, Modifier.weight(1f)) { Text("▶ Play whole video") }
                    }
                    OutlinedButton(
                        onClick = { vm.startSceneAudio(scene) }, Modifier.weight(1f)
                    ) { Text("🔊 Hear scene") }
                }
                Text(
                    "Total: ${project.totalMs / 1000.0}s • ${project.scenes.size} scene(s) • exports as 720×1280 (9:16)",
                    fontSize = 12.sp
                )

                // ---------- scenes
                Section("🎞️ Scenes") {
                    ChipRow(
                        options = project.scenes.indices.toList(), selected = index,
                        label = { "Scene ${it + 1}" }, onSelect = vm::select
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::addScene) { Text("+ Add") }
                        OutlinedButton(onClick = vm::duplicateScene) { Text("Copy") }
                        OutlinedButton(onClick = vm::deleteScene) { Text("Delete") }
                    }
                }

                Section("🖼️ Background") {
                    ChipRow(Bg.values().toList(), scene.bg, { it.label }) { b -> vm.updateScene { it.copy(bg = b) } }
                }

                Section("🐾 Characters (max 2)") {
                    Text("Left", fontSize = 12.sp)
                    ChipRow<Toon?>(listOf(null) + Toon.values().toList(), scene.left, { it?.let { t -> "${t.emoji} ${t.label}" } ?: "None" }) { t ->
                        vm.updateScene { it.copy(left = t) }
                    }
                    Text("Right", fontSize = 12.sp)
                    ChipRow<Toon?>(listOf(null) + Toon.values().toList(), scene.right, { it?.let { t -> "${t.emoji} ${t.label}" } ?: "None" }) { t ->
                        vm.updateScene { it.copy(right = t) }
                    }
                }

                Section("🏃 Animation & transition") {
                    Text("Character animation", fontSize = 12.sp)
                    ChipRow(Anim.values().toList(), scene.anim, { it.label }) { a -> vm.updateScene { it.copy(anim = a) } }
                    Text("Scene transition", fontSize = 12.sp)
                    ChipRow(Transition.values().toList(), scene.transition, { it.label }) { tr -> vm.updateScene { it.copy(transition = tr) } }
                }

                Section("💬 Text") {
                    OutlinedTextField(
                        value = scene.caption, onValueChange = { v -> vm.updateScene { it.copy(caption = v.take(60)) } },
                        label = { Text("Caption (bottom of video)") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = scene.dialogue, onValueChange = { v -> vm.updateScene { it.copy(dialogue = v.take(90)) } },
                        label = { Text("Speech bubble / dialogue") }, modifier = Modifier.fillMaxWidth()
                    )
                    Text("Who is talking?", fontSize = 12.sp)
                    ChipRow(listOf(0, 1), scene.speaker, { if (it == 0) "Left character" else "Right character" }) { sp ->
                        vm.updateScene { it.copy(speaker = sp) }
                    }
                }

                Section("⏱️ Scene length: ${scene.durationMs / 1000.0}s") {
                    Slider(
                        value = scene.durationMs / 1000f, valueRange = 1f..10f, steps = 17,
                        onValueChange = { v -> vm.updateScene { it.copy(durationMs = (Math.round(v * 2) * 500)) } }
                    )
                }

                Section("🎙️ Voice & sound effects") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = scene.useTts, onCheckedChange = { c -> vm.updateScene { it.copy(useTts = c) } })
                        Spacer(Modifier.width(8.dp))
                        Text("Speak dialogue with phone voice (Text-to-Speech)", fontSize = 13.sp)
                    }
                    if (vm.recording) {
                        Button(onClick = vm::stopRecording, colors = ButtonDefaults.buttonColors(containerColor = Pink)) {
                            Text("⏺ Recording… tap to stop")
                        }
                    } else {
                        OutlinedButton(onClick = {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (ok) vm.startRecording() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }) { Text(if (scene.voicePath == null) "🎤 Record my voice for this scene" else "🎤 Record again") }
                    }
                    if (scene.voicePath != null) {
                        Text("✅ Your recording is used instead of the phone voice.", fontSize = 12.sp)
                        TextButton(onClick = vm::removeVoice) { Text("Remove my recording") }
                    }
                    Text("Sound effect at scene start", fontSize = 12.sp)
                    ChipRow(Sfx.values().toList(), scene.sfx, { it.label }) { s -> vm.updateScene { it.copy(sfx = s) } }
                }

                Section("🎵 Background music") {
                    Text(project.musicName ?: "No music selected (use any audio file stored on your phone)", fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/*")) }) { Text("Choose file") }
                        if (project.musicName != null) TextButton(onClick = vm::clearMusic) { Text("Remove") }
                    }
                }

                Button(
                    onClick = vm::export,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Pink)
                ) { Text("📤 Export MP4 (9:16)", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    vm.exportProgress?.let { p ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Making your video…") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("${(p * 100).toInt()}% — please keep the app open.")
                }
            },
            confirmButton = {}
        )
    }
    vm.exportedFile?.let { f ->
        AlertDialog(
            onDismissRequest = { vm.exportedFile = null },
            title = { Text("🎉 Video saved!") },
            text = { Text("${f.name}\n\nYou can find it later in “My Videos”.") },
            confirmButton = { TextButton(onClick = { FileActions.share(context, f) }) { Text("Share") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { FileActions.open(context, f) }) { Text("Play") }
                    TextButton(onClick = { vm.exportedFile = null }) { Text("Close") }
                }
            }
        )
    }
}
