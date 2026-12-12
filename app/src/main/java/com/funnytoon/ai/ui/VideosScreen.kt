package com.funnytoon.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.funnytoon.ai.data.FileActions
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun VideosScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var videos by remember { mutableStateOf(FileActions.listVideos(context)) }
    var toDelete by remember { mutableStateOf<File?>(null) }

    Column(Modifier.fillMaxSize().background(Cream)) {
        ScreenHeader("🎞️ My Videos", onBack)
        if (videos.isEmpty()) {
            Text(
                "No exported videos yet. Open a project and tap “Export MP4”.",
                Modifier.padding(24.dp), fontWeight = FontWeight.Bold
            )
        } else {
            LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(videos, key = { it.absolutePath }) { f ->
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(f.nameWithoutExtension, fontWeight = FontWeight.Bold)
                            Text(
                                "%.1f MB • ".format(f.length() / 1_000_000.0) +
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(f.lastModified())),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { FileActions.open(context, f) }) { Text("▶ Play") }
                                Button(onClick = { FileActions.share(context, f) }) { Text("Share") }
                                OutlinedButton(onClick = { toDelete = f }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete video?") },
            text = { Text("This permanently deletes the MP4 file.") },
            confirmButton = {
                TextButton(onClick = { f.delete(); videos = FileActions.listVideos(context); toDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}
