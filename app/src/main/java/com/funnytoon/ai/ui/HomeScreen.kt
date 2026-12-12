package com.funnytoon.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.funnytoon.ai.model.Toon

@Composable
private fun BigButton(text: String, color: Color, textColor: Color = Color.White, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(62.dp),
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = textColor)
    ) { Text(text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold) }
}

@Composable
fun HomeScreen(onNew: () -> Unit, onProjects: () -> Unit, onVideos: () -> Unit, onToon: (Toon) -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Purple, Pink, Sun)))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text("🎭 FunnyToon AI", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Make funny cartoon videos right on your phone. Free, no login, works offline.",
            color = Color.White, fontSize = 15.sp
        )
        Spacer(Modifier.height(6.dp))

        BigButton("🎬  Create New Video", Sun, Color.Black, onNew)
        BigButton("📁  My Projects", Color.White, Purple, onProjects)
        BigButton("🎞️  My Videos", Teal, Color.White, onVideos)

        Spacer(Modifier.height(4.dp))
        Text("Cartoon Characters", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text("Tap a character to start a new video with them.", color = Color.White, fontSize = 13.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(Toon.values().toList()) { toon ->
                Card(
                    Modifier.width(130.dp).clickable { onToon(toon) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ToonThumb(toon, Modifier.size(110.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("${toon.emoji} ${toon.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCCFFFFFF))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🔮 Not in this free version", fontWeight = FontWeight.Bold, color = Purple)
                Text("These need paid external AI services, so they are NOT included and NOT faked:", fontSize = 13.sp)
                Text("• AI text-to-video generation", fontSize = 13.sp)
                Text("• Photo → AI cartoon character", fontSize = 13.sp)
                Text("• Realistic AI voices", fontSize = 13.sp)
                Text("Everything above works fully on your phone.", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
