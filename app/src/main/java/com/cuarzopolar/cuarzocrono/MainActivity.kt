package com.cuarzopolar.cuarzocrono

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cuarzopolar.cuarzocrono.model.SettingsStore
import com.cuarzopolar.cuarzocrono.model.SharedPreferencesStore
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.CuarzoCronoApp
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge to edge with light system bar icons: the app is always dark, and the root measures
        // the whole window for the proportional sizes. Screens keep clear of the bars themselves.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val dependencies = AppDependencies.get(this)
        setContent { CuarzoCronoApp(dependencies.library) }
    }
}

/** The app's stores, created once per process. */
class AppDependencies private constructor(val library: WorkoutLibrary, val settings: SettingsStore) {
    companion object {
        @Volatile private var instance: AppDependencies? = null

        fun get(activity: ComponentActivity): AppDependencies = instance ?: synchronized(this) {
            instance ?: AppDependencies(
                library = WorkoutLibrary(File(activity.filesDir, "workouts.json")),
                settings = SettingsStore(SharedPreferencesStore(
                    activity.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE),
                )),
            ).also { instance = it }
        }
    }
}
