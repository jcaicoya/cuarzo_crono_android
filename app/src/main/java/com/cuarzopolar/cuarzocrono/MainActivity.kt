package com.cuarzopolar.cuarzocrono

import android.content.Context
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.cuarzopolar.cuarzocrono.model.AppLanguage
import com.cuarzopolar.cuarzocrono.audio.BeepPlayer
import com.cuarzopolar.cuarzocrono.model.SettingsStore
import com.cuarzopolar.cuarzocrono.model.SharedPreferencesStore
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.CuarzoCronoApp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    /** Before Android 13: the language this activity was created with. */
    private var createdLanguage: AppLanguage = AppLanguage.System

    override fun attachBaseContext(newBase: Context) {
        if (AppLocale.usesSystemSetting) {
            super.attachBaseContext(newBase)
        } else {
            createdLanguage = AppDependencies.get(newBase).settings.settings.language
            super.attachBaseContext(AppLocale.wrap(newBase, createdLanguage))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge to edge with light system bar icons: the app is always dark, and the root measures
        // the whole window for the proportional sizes. Screens keep clear of the bars themselves.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // The volume keys control the media stream, where the tones play.
        volumeControlStream = AudioManager.STREAM_MUSIC
        val dependencies = AppDependencies.get(this)
        followLanguage(dependencies.settings)
        setContent { CuarzoCronoApp(dependencies.library, dependencies.settings, dependencies.player) }
    }

    /** Applies [language] if it is not the one in use (no loop: the same language does nothing). */
    fun applyLanguage(language: AppLanguage) {
        if (AppLocale.usesSystemSetting) {
            if (AppLocale.systemSelection(this) != language) AppLocale.setSystemSelection(this, language)
        } else if (language != createdLanguage) {
            recreate()
        }
    }
}

/**
 * Keeps the app language in step with the setting. Android 13+: a change made in the system's
 * per-app setting is taken into the setting first. Then every change of the setting (picker or
 * Restore defaults) is applied.
 */
private fun MainActivity.followLanguage(settings: SettingsStore) {
    if (AppLocale.usesSystemSetting) {
        val system = AppLocale.systemSelection(this)
        settings.update { it.copy(language = system) }
    }
    lifecycleScope.launch {
        settings.settingsFlow.map { it.language }.distinctUntilChanged().collect { language -> applyLanguage(language) }
    }
}

/** The app's stores, created once per process. */
class AppDependencies private constructor(
    val library: WorkoutLibrary,
    val settings: SettingsStore,
    val player: BeepPlayer,
) {
    companion object {
        @Volatile private var instance: AppDependencies? = null

        fun get(context: Context): AppDependencies = instance ?: synchronized(this) {
            val app = context.applicationContext ?: context
            instance ?: AppDependencies(
                library = WorkoutLibrary(File(app.filesDir, "workouts.json")),
                settings = SettingsStore(SharedPreferencesStore(
                    app.getSharedPreferences("settings", Context.MODE_PRIVATE),
                )),
                player = BeepPlayer(),
            ).also { instance = it }
        }
    }
}
