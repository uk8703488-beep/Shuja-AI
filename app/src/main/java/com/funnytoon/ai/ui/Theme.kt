package com.funnytoon.ai.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Purple = Color(0xFF7C4DFF)
val Pink = Color(0xFFFF4081)
val Sun = Color(0xFFFFC107)
val Teal = Color(0xFF00BFA5)
val Cream = Color(0xFFFFF8E1)

@Composable
fun FunnyToonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Purple, secondary = Pink, tertiary = Teal,
            background = Cream, surface = Color.White,
            primaryContainer = Color(0xFFEDE7FF), secondaryContainer = Color(0xFFFFE0EC)
        ),
        content = content
    )
}
