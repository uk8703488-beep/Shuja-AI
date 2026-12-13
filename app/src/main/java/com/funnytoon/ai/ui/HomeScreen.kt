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
package com.funnytoon.ai.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.URLEncoder

@Composable
fun BigButton(emoji: String, title: String, sub: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color)
            .clickable { onClick() }.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 30.sp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
    }
}

@Composable
fun HomeScreen(onNew: () -> Unit, onProjects: () -> Unit, onVideos: () -> Unit, onToon: () -> Unit) {
    var prompt by remember { mutableStateOf("") }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Purple, Pink)))
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("🎬 FunnyToon AI", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
        Text("Prompt likho, Photo banao, Video banao!", color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp)
        Spacer(Modifier.height(20.dp))

        Text("✨ AI Photo Banao", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Ex: ek billi samundar kinare cartoon style") },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White),
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (prompt.isNotBlank()) {
                    loading = true
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            try {
                                val q = URLEncoder.encode(prompt, "UTF-8")
                                val url = "https://image.pollinations.ai/prompt/$q?width=1024&height=1024&nologo=true&seed=${System.currentTimeMillis()}"
                                BitmapFactory.decodeStream(URL(url).openStream())
                            } catch (e: Exception) { null }
                        }
                        bitmap = bmp
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sun),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (loading) "Ban rahi hai..." else "🖼️ Photo Banao", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        }

        if (loading) {
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        if (bitmap != null) {
            Spacer(Modifier.height(16.dp))
            Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "AI Photo", modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(20.dp)).border(3.dp, Color.White, RoundedCornerShape(20.dp)))
            Spacer(Modifier.height(8.dp))
            Text("✅ Photo ban gayi! Ab isko Cartoon me use karo", color = Color.White, fontSize = 14.sp)
        }

        Spacer(Modifier.height(24.dp))
        Text("Mera Cartoon Studio", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        BigButton("➕", "Naya Cartoon Banao", "Scene, Character, Animation, Voice", Purple, onNew)
        Spacer(Modifier.height(12.dp))
        BigButton("📁", "Mere Projects", "Purane cartoons kholo aur edit karo", Pink, onProjects)
        Spacer(Modifier.height(12.dp))
        BigButton("🎞️", "Meri Videos", "Bani hui videos dekho", Teal, onVideos)
        Spacer(Modifier.height(12.dp))
        BigButton("😂", "Toon Maker", "Apni photo ko cartoon banao", Sun, onToon)
        Spacer(Modifier.height(16.dp))
        Text("Prompt likho -> Photo banao -> Cartoon banao 🚀", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
