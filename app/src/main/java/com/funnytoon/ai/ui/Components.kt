package com.funnytoon.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.funnytoon.ai.model.Anim
import com.funnytoon.ai.model.Scene
import com.funnytoon.ai.model.Toon
import com.funnytoon.ai.render.SceneRenderer

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Purple).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack) { Text("← Back", color = Color.White, fontWeight = FontWeight.Bold) }
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Purple)
            content()
        }
    }
}

@Composable
fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

/** Shows one scene exactly as it will look in the exported video. */
@Composable
fun ScenePreview(scene: Scene, localMs: Int, modifier: Modifier = Modifier) {
    val renderer = remember { SceneRenderer() }
    Canvas(modifier.clip(RoundedCornerShape(16.dp))) {
        drawIntoCanvas { renderer.draw(it.nativeCanvas, size.width, size.height, scene, localMs) }
    }
}

@Composable
fun ToonThumb(toon: Toon, modifier: Modifier = Modifier) {
    val renderer = remember { SceneRenderer() }
    val frame by produceState(0L) { while (true) withFrameNanos { value = it / 1_000_000L } }
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFE1F5FE))) {
        drawIntoCanvas {
            renderer.drawToon(
                it.nativeCanvas, toon, size.width / 2f, size.height * 0.4f, size.width * 0.28f,
                Anim.BOUNCE, frame.toInt(), false
            )
        }
    }
}
