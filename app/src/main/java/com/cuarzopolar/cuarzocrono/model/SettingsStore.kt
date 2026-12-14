package com.cuarzopolar.cuarzocrono.model

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where settings are kept: SharedPreferences in the app, memory in unit tests. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

class SharedPreferencesStore(private val preferences: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = preferences.getString(key, null)
    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
}

class InMemoryStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override fun getString(key: String): String? = values[key]
    override fun putString(key: String, value: String) {
        values[key] = value
    }
}

/** Holds the app settings, persisted as JSON. Every change is saved immediately. */
class SettingsStore(private val store: KeyValueStore) {

    private val state = MutableStateFlow(load())

    val settings: AppSettings get() = state.value
    val settingsFlow: StateFlow<AppSettings> = state.asStateFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        val updated = change(settings).limited()
        if (updated == settings) return
        state.value = updated
        store.putString(KEY, WorkoutLibrary.JSON.encodeToString(AppSettings.serializer(), updated))
    }

    /** Restores every setting to its default value. Workouts are not affected. */
    fun resetSettings() = update { AppSettings() }

    /** Missing, unknown or unreadable values fall back to defaults. */
    private fun load(): AppSettings {
        val json = store.getString(KEY) ?: return AppSettings()
        return try {
            WorkoutLibrary.JSON.decodeFromString(AppSettings.serializer(), json).limited()
        } catch (e: Exception) {
            AppSettings()
        }
    }

    companion object {
        const val KEY = "appSettings"
    }
}
