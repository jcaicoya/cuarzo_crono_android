package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.engine.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {

    @Test
    fun startsWithDefaults() {
        assertEquals(AppSettings(), SettingsStore(InMemoryStore()).settings)
    }

    @Test
    fun settingsPersistAcrossInstances() {
        val memory = InMemoryStore()
        val store = SettingsStore(memory)
        store.update {
            it.copy(
                language = AppLanguage.Spanish,
                readySeconds = 5,
                trainingColor = RgbColor.hex(0x0000FF),
                finishTone = Tone.Chime,
            )
        }

        assertEquals(store.settings, SettingsStore(memory).settings)
        assertEquals(store.settings, store.settingsFlow.value)
    }

    @Test
    fun readySecondsAreLimited() {
        val store = SettingsStore(InMemoryStore())
        store.update { it.copy(readySeconds = 99) }
        assertEquals(10, store.settings.readySeconds)
    }

    @Test
    fun resetRestoresDefaults() {
        val memory = InMemoryStore()
        val store = SettingsStore(memory)
        store.update { it.copy(soundEnabled = false) }

        store.resetSettings()

        assertEquals(AppSettings(), store.settings)
        assertEquals(AppSettings(), SettingsStore(memory).settings)
    }

    @Test
    fun corruptedDataFallsBackToDefaults() {
        val memory = InMemoryStore()
        memory.putString(SettingsStore.KEY, "not json")
        assertEquals(AppSettings(), SettingsStore(memory).settings)
    }

    @Test
    fun missingAndInvalidKeysFallBackToDefaults() {
        val memory = InMemoryStore()
        memory.putString(SettingsStore.KEY, """{"readySeconds": 99, "finishTone": "removedTone", "soundEnabled": false}""")
        val settings = SettingsStore(memory).settings

        assertEquals(10, settings.readySeconds)                 // clamped
        assertEquals(Tone.LongBeep, settings.finishTone)        // unknown value → default
        assertFalse(settings.soundEnabled)                      // kept
        assertEquals(AppSettings().restColor, settings.restColor) // missing → default
    }

    @Test
    fun readsTheIosSettingsFormat() {
        val memory = InMemoryStore()
        memory.putString(
            SettingsStore.KEY,
            """{"language":"es","readyColor":{"red":1,"green":0.92,"blue":0.23},"countdownTone":"highBeep"}""",
        )
        val settings = SettingsStore(memory).settings
        assertEquals(AppLanguage.Spanish, settings.language)
        assertEquals(Tone.HighBeep, settings.countdownTone)
        assertEquals(1.0, settings.readyColor.red, 0.0)
    }
}

class AppSettingsTest {

    @Test
    fun toneForEachCue() {
        val s = AppSettings(
            countdownTone = Tone.HighBeep, trainingStartTone = Tone.Chime,
            restStartTone = Tone.LowBeep, finishTone = Tone.DoubleBeep,
        )
        assertEquals(Tone.HighBeep, s.tone(Cue.Countdown))
        assertEquals(Tone.Chime, s.tone(Cue.TrainingStart))
        assertEquals(Tone.LowBeep, s.tone(Cue.RestStart))
        assertEquals(Tone.DoubleBeep, s.tone(Cue.Finish))
    }

    @Test
    fun defaultColorsKeepOriginalTextColors() {
        val s = AppSettings()
        assertFalse(s.restColor.prefersDarkText)
        assertFalse(s.trainingColor.prefersDarkText)
        assertFalse(s.finishedColor.prefersDarkText)
        assertTrue(s.readyColor.prefersDarkText) // yellow → dark text
    }
}

class FormattingTest {

    @Test
    fun clockFormat() {
        val cases = mapOf(0 to "0", 5 to "5", 59 to "59", 60 to "1:00", 90 to "1:30", 125 to "2:05", 600 to "10:00")
        cases.forEach { (seconds, expected) -> assertEquals(expected, ClockFormat.string(seconds)) }
    }

    @Test
    fun durationLabel() {
        val cases = mapOf(30 to "30 s", 59 to "59 s", 60 to "1:00", 95 to "1:35")
        cases.forEach { (seconds, expected) -> assertEquals(expected, ClockFormat.duration(seconds)) }
    }

    @Test
    fun splitAndCombine() {
        assertEquals(1 to 35, DurationParts.split(95))
        assertEquals(95, DurationParts.combine(1, 35))
        assertEquals(1, DurationParts.combine(0, 0))     // minimum 1 s
        assertEquals(600, DurationParts.combine(10, 30)) // maximum 10 min
    }
}

class NameSuggestionsTest {

    private val names = listOf("Squats", "Plank", "squats", "Sentadillas", "Sentadilla búlgara", "Plank", "Plank")

    @Test
    fun mostUsedFirstWhenQueryIsEmpty() {
        assertEquals(listOf("Plank", "Squats", "Sentadilla búlgara", "Sentadillas"), NameSuggestions.suggest("", names))
    }

    @Test
    fun matchesIgnoringCaseAndAccents() {
        assertEquals(listOf("Sentadilla búlgara"), NameSuggestions.suggest("BULGARA", names))
        assertEquals(listOf("Sentadilla búlgara", "Sentadillas"), NameSuggestions.suggest("sent", names))
    }

    @Test
    fun exactMatchIsNotSuggested() {
        assertTrue(NameSuggestions.suggest("plank", names).isEmpty())
    }

    @Test
    fun respectsLimit() {
        assertEquals(listOf("Plank", "Squats"), NameSuggestions.suggest("", names, limit = 2))
    }
}
