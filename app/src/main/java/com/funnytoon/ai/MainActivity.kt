package com.funnytoon.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.funnytoon.ai.ui.AppNav
import com.funnytoon.ai.ui.FunnyToonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FunnyToonTheme { AppNav() } }
    }
}
