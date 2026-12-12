package com.funnytoon.ai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.funnytoon.ai.data.ProjectStore
import com.funnytoon.ai.model.Toon

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val store = remember { ProjectStore(context) }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onNew = { nav.navigate("editor/${store.create().id}") },
                onProjects = { nav.navigate("projects") },
                onVideos = { nav.navigate("videos") },
                onToon = { toon: Toon -> nav.navigate("editor/${store.create(toon).id}") }
            )
        }
        composable("projects") {
            ProjectsScreen(
                store = store,
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate("editor/$id") },
                onNew = { nav.navigate("editor/${store.create().id}") }
            )
        }
        composable("videos") { VideosScreen(onBack = { nav.popBackStack() }) }
        composable("editor/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            EditorScreen(id = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
    }
}
