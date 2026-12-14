package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.audio.TonePlayer
import com.cuarzopolar.cuarzocrono.model.SettingsStore
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.components.AppScreen
import com.cuarzopolar.cuarzocrono.ui.components.BarIconButton
import com.cuarzopolar.cuarzocrono.ui.components.ScreenTitle
import com.cuarzopolar.cuarzocrono.ui.components.SectionFooter
import com.cuarzopolar.cuarzocrono.ui.components.TopBar
import com.cuarzopolar.cuarzocrono.ui.editor.EditorFlow
import com.cuarzopolar.cuarzocrono.ui.theme.CuarzoCronoTheme
import com.cuarzopolar.cuarzocrono.ui.workout.WorkoutScreen

/**
 * The app: Home → Detail → Workout; Home → ⚙︎ → Settings; the editor full screen (Home → New
 * workout, Detail → Edit). Dependencies are passed in, so UI tests can use throwaway storage.
 */
@Composable
fun CuarzoCronoApp(library: WorkoutLibrary, settings: SettingsStore, player: TonePlayer) {
    CuarzoCronoTheme {
        ProvideScreenMetrics {
            // Default text: proportional body size, white.
            CompositionLocalProvider(LocalTextStyle provides TextStyle(color = Color.White, fontSize = textSize(Proportion.Body))) {
                AppNavigation(library, settings, player)
            }
        }
    }
}

@Composable
private fun AppNavigation(library: WorkoutLibrary, settings: SettingsStore, player: TonePlayer) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                library = library,
                onOpen = { nav.navigate("detail/$it") },
                onCreate = { nav.navigate("editor/new") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("detail/{id}") { entry ->
            DetailScreen(
                workoutId = entry.arguments!!.getString("id")!!,
                library = library,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate("editor/$it") },
                onStart = { nav.navigate("workout/$it") },
            )
        }
        composable("editor/{id}") { entry ->
            val id = entry.arguments!!.getString("id")!!
            EditorFlow(workoutId = id.takeUnless { it == "new" }, library = library, onClose = { nav.popBackStack() })
        }
        composable("workout/{id}") { entry ->
            val id = entry.arguments!!.getString("id")!!
            // Plan and settings are taken once, when the workout starts.
            val plan = remember(id) { (library.workout(id) ?: library.basic).plan() }
            val current = remember(id) { settings.settings }
            WorkoutScreen(plan, current, player, onStop = { nav.popBackStack() })
        }
        // Built in the next step (A6).
        composable("settings") { ComingSoon(stringResource(R.string.settings)) { nav.popBackStack() } }
    }
}

/** Temporary screen for the parts still to port. */
@Composable
private fun ComingSoon(title: String, onBack: () -> Unit) {
    AppScreen(
        topBar = {
            TopBar(leading = {
                BarIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), "comingSoon.back", onBack)
            })
        },
    ) {
        item { ScreenTitle(title) }
        item { SectionFooter(stringResource(R.string.coming_soon)) }
    }
}
