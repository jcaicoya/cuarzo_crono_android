package com.cuarzopolar.cuarzocrono

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cuarzopolar.cuarzocrono.audio.TonePlayer
import com.cuarzopolar.cuarzocrono.model.AppLanguage
import com.cuarzopolar.cuarzocrono.model.AppSettings
import com.cuarzopolar.cuarzocrono.model.Exercise
import com.cuarzopolar.cuarzocrono.model.RgbColor
import com.cuarzopolar.cuarzocrono.model.Tone
import com.cuarzopolar.cuarzocrono.model.InMemoryStore
import com.cuarzopolar.cuarzocrono.model.SettingsStore
import com.cuarzopolar.cuarzocrono.model.Workout
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.CuarzoCronoApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Key flows of Home, detail, editor, workout and settings, on throwaway storage and without sound. */
@RunWith(AndroidJUnit4::class)
class CuarzoCronoUiTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var library: WorkoutLibrary
    private lateinit var settings: SettingsStore

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** "Seeded": 2 rounds, 1 exercise "Squats", 3 s / 3 s. [extra] is added after it. */
    private fun launch(seed: Boolean = false, fill: Boolean = false, extra: Workout? = null) {
        library = WorkoutLibrary(File(File(context.cacheDir, "uiTest-${UUID.randomUUID()}"), "workouts.json"))
        if (seed) {
            library.add(Workout(name = "Seeded", defaultTraining = 3, defaultRest = 3, rounds = 2,
                                baseSequence = listOf(Exercise(name = "Squats"))))
        }
        extra?.let { library.add(it) }
        if (fill) {
            var number = 1
            while (library.canCreate) library.add(Workout(name = "Workout ${number++}", baseSequence = listOf(Exercise())))
        }
        settings = SettingsStore(InMemoryStore()).apply { update { it.copy(soundEnabled = false) } }
        compose.setContent { CuarzoCronoApp(library, settings, TonePlayer.Silent) }
    }

    private fun tag(tag: String) = compose.onNodeWithTag(tag)

    private fun scrollTo(tag: String) = compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag))

    // region Home

    @Test
    fun homeShowsBasicAndNewWorkout() {
        launch()
        tag("workouts.basic").assertExists()
        tag("workouts.add").assertIsEnabled()
        tag("home.settings").assertExists()
    }

    @Test
    fun newWorkoutIsDisabledWhenLibraryIsFull() {
        launch(fill = true)
        scrollTo("workouts.add")
        tag("workouts.add").assertIsNotEnabled()
        tag("workouts.limit").assertExists()
    }

    @Test
    fun longPressDuplicatesAndDeletesWithConfirmation() {
        launch(seed = true)
        tag("workouts.row").performTouchInput { longClick() }
        tag("workouts.duplicate").performClick()
        compose.waitForIdle()
        assertEquals(listOf("", "Seeded", "Seeded 2"), library.workouts.map { it.name })

        compose.onAllNodesWithTag("workouts.row")[1].performTouchInput { longClick() }
        tag("workouts.delete").performClick()
        assertEquals(3, library.workouts.size) // still there until confirmed
        tag("workouts.confirmDelete").performClick()
        compose.waitForIdle()
        assertEquals(listOf("", "Seeded"), library.workouts.map { it.name })
    }

    @Test
    fun basicCanBeDuplicatedButNotDeleted() {
        launch()
        tag("workouts.basic").performTouchInput { longClick() }
        tag("workouts.duplicate").assertExists()
        tag("workouts.delete").assertDoesNotExist()
    }

    // endregion

    // region Detail

    @Test
    fun detailIsReadOnlyAndShowsWhatTheEditorSaved() {
        launch(seed = true)
        tag("workouts.row").performClick()
        tag("detail.rounds.value").assertTextEquals("2")
        tag("detail.rounds.increase").assertDoesNotExist()

        tag("detail.edit").performClick()
        tag("editor.rounds.value").assertTextEquals("2")
        tag("editor.rounds.increase").performClick()
        tag("editor.rounds.value").assertTextEquals("3")
        tag("editor.save").performClick()

        tag("detail.rounds.value").assertTextEquals("3")
        assertEquals(3, library.workouts[1].rounds)
    }

    // endregion

    // region Editor

    @Test
    fun createWorkoutWithAName() {
        launch()
        tag("workouts.add").performClick()
        tag("editor.name").performTextInput("Legs")
        tag("editor.save").performClick()

        tag("workouts.row").assertExists()
        assertEquals("Legs", library.workouts[1].name)
    }

    @Test
    fun newWorkoutWithoutNameGetsOne() {
        launch()
        tag("workouts.add").performClick()
        tag("editor.save").performClick()
        compose.waitForIdle()
        assertTrue(library.workouts[1].name.isNotBlank())
    }

    @Test
    fun cancelWithoutChangesClosesAndCreatesNothing() {
        launch()
        tag("workouts.add").performClick()
        tag("editor.cancel").performClick()
        tag("editor.confirmDiscard").assertDoesNotExist()
        tag("workouts.basic").assertExists()
        assertEquals(1, library.workouts.size)
    }

    @Test
    fun cancelWithChangesAsksFirst() {
        launch()
        tag("workouts.add").performClick()
        tag("editor.name").performTextInput("Legs")
        tag("editor.cancel").performClick()
        tag("editor.confirmDiscard").performClick()
        tag("workouts.basic").assertExists()
        assertEquals(1, library.workouts.size)
    }

    @Test
    fun takenNameDisablesSave() {
        launch(seed = true)
        tag("workouts.add").performClick()
        tag("editor.name").performTextInput("seeded")
        tag("editor.nameTaken").assertExists()
        tag("editor.save").assertIsNotEnabled()

        tag("editor.name").performTextInput(" 2")
        tag("editor.nameTaken").assertDoesNotExist()
        tag("editor.save").assertIsEnabled()
    }

    @Test
    fun newWorkoutShowsOnlyTheSimpleLevelUntilUnfolded() {
        launch()
        tag("workouts.add").performClick()
        tag("editor.addExercise").assertDoesNotExist()
        tag("editor.advanced").performClick()
        scrollTo("editor.addExercise")
        tag("editor.addExercise").assertExists()
    }

    @Test
    fun addNamedExerciseAndMoveIt() {
        launch(seed = true) // "Squats" is named: the advanced level starts unfolded
        tag("workouts.row").performClick()
        tag("detail.edit").performClick()
        scrollTo("editor.addExercise")
        tag("editor.addExercise").performClick()
        tag("exercise.name").performTextInput("Plank")
        tag("exercise.moveUp").performClick()
        tag("exercise.back").performClick()
        tag("editor.save").performClick()
        compose.waitForIdle()

        assertEquals(listOf("Plank", "Squats"), library.workouts[1].baseSequence.map { it.name })
    }

    @Test
    fun stationsAddAndRemoveAtTheEnd() {
        launch(seed = true)
        tag("workouts.row").performClick()
        tag("detail.edit").performClick()
        tag("editor.stations.value").assertTextEquals("1")
        tag("editor.stations.decrease").assertIsNotEnabled() // at least one
        tag("editor.stations.increase").performClick()
        tag("editor.stations.value").assertTextEquals("2")
        tag("editor.stations.decrease").performClick() // unnamed: removed without asking
        tag("editor.stations.value").assertTextEquals("1")
    }

    // endregion

    // region Workout

    /** Opens [workout] (the only one besides Basic) and starts it. */
    private fun startWorkout(workout: Workout) {
        launch(extra = workout)
        tag("workouts.row").performClick()
        tag("detail.start").performClick()
    }

    /** 1 round, "Squats", 30 s / 30 s: long enough to act while it runs. */
    private val longWorkout
        get() = Workout(name = "Long", defaultTraining = 30, defaultRest = 30, rounds = 1,
                        baseSequence = listOf(Exercise(name = "Squats")))

    @Test
    fun tapPausesAndResumeContinues() {
        startWorkout(longWorkout)
        tag("workout.phase").assertTextEquals(context.getString(R.string.phase_rest))
        tag("workout.next").assertTextEquals(context.getString(R.string.next_exercise, "Squats"))
        tag("workout.paused").assertDoesNotExist()
        tag("workout.resume").assertDoesNotExist()

        tag("workout.surface").performClick()
        tag("workout.paused").assertExists()
        tag("workout.stop").assertExists()

        tag("workout.resume").performClick()
        tag("workout.paused").assertDoesNotExist()
        tag("workout.resume").assertDoesNotExist()
    }

    @Test
    fun skipsMoveBetweenIntervals() {
        startWorkout(longWorkout)
        tag("workout.surface").performClick()

        tag("workout.skipForward").performClick()
        tag("workout.phase").assertTextEquals("SQUATS")
        tag("workout.skipForward").assertIsNotEnabled() // last interval: ending is only with End

        tag("workout.skipBack").performClick() // at the start of the training → previous rest
        tag("workout.phase").assertTextEquals(context.getString(R.string.phase_rest))
        tag("workout.countdown").assertTextEquals("30")
        tag("workout.skipBack").assertIsNotEnabled() // start of the workout
        tag("workout.paused").assertExists() // skips keep the paused state
    }

    @Test
    fun ringSetsTheTimeLeftWhilePaused() {
        startWorkout(longWorkout)
        tag("workout.surface").performClick()
        tag("workout.ring").performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        tag("workout.countdown").assertTextEquals("10")
    }

    @Test
    fun endWorkoutAsksAndReturnsToDetail() {
        startWorkout(longWorkout)
        tag("workout.surface").performClick()
        tag("workout.stop").performClick()
        tag("workout.confirmStop").performClick()
        tag("detail.start").assertExists()
    }

    @Test
    fun finishedWorkoutShowsCompleteAndGoesBack() {
        startWorkout(Workout(name = "Short", defaultTraining = 1, defaultRest = 1, rounds = 1,
                             baseSequence = listOf(Exercise())))
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("workout.finishedBack").fetchSemanticsNodes().isNotEmpty()
        }
        tag("workout.phase").assertTextEquals(context.getString(R.string.phase_finished))
        tag("workout.finishedBack").performClick()
        tag("detail.start").assertExists()
    }

    // endregion

    // region Settings

    private fun openSettings() {
        launch()
        tag("home.settings").performClick()
        tag("screen.title").assertTextEquals(context.getString(R.string.settings))
    }

    @Test
    fun readyDurationStaysInItsRange() {
        openSettings()
        scrollTo("settings.ready.value")
        tag("settings.ready.value").assertTextEquals("3 s")
        tag("settings.ready.increase").performClick()
        tag("settings.ready.value").assertTextEquals("4 s")
        assertEquals(4, settings.settings.readySeconds)
        repeat(3) { tag("settings.ready.decrease").performClick() }
        tag("settings.ready.value").assertTextEquals("1 s")
        tag("settings.ready.decrease").assertIsNotEnabled()
    }

    @Test
    fun soundOffDisablesTheTones() {
        openSettings() // launched with sound off
        scrollTo("settings.tone.countdown")
        tag("settings.tone.countdown").assertIsNotEnabled()
        tag("settings.sound.toggle").performClick()
        assertTrue(settings.settings.soundEnabled)
        tag("settings.tone.countdown").assertIsEnabled()
    }

    @Test
    fun choosingAToneSavesIt() {
        openSettings()
        scrollTo("settings.sound.toggle")
        tag("settings.sound.toggle").performClick()
        scrollTo("settings.tone.finish")
        tag("settings.tone.finish").performClick()
        tag("settings.tone.finish.option.chime").performClick()
        assertEquals(Tone.Chime, settings.settings.finishTone)
        // Inside a tappable row, so it is merged into the row: look in the unmerged tree.
        compose.onNodeWithTag("settings.tone.finish.value", useUnmergedTree = true)
            .assertTextEquals(context.getString(R.string.tone_chime))
    }

    @Test
    fun choosingALanguageSavesIt() {
        openSettings()
        tag("settings.language").performClick()
        tag("settings.language.option.english").performClick()
        assertEquals(AppLanguage.English, settings.settings.language)
    }

    @Test
    fun paletteColorIsAppliedWithOk() {
        openSettings()
        tag("settings.color.rest").performClick()
        tag("color.swatch.1E88E5").performClick()
        tag("color.done").performClick()
        assertEquals(RgbColor.hex(0x1E88E5).hex, settings.settings.restColor.hex)
    }

    @Test
    fun resetBasicAsksFirst() {
        launch()
        library.update(library.basic.copy(rounds = 5))
        tag("home.settings").performClick()
        scrollTo("settings.resetBasic")
        tag("settings.resetBasic").performClick()
        assertEquals(5, library.basic.rounds) // until confirmed
        tag("settings.confirmResetBasic").performClick()
        compose.waitForIdle()
        assertEquals(3, library.basic.rounds)
    }

    @Test
    fun restoreDefaultsKeepsWorkouts() {
        launch(seed = true)
        settings.update { it.copy(readySeconds = 7, soundEnabled = true) }
        tag("home.settings").performClick()
        scrollTo("settings.restoreDefaults")
        tag("settings.restoreDefaults").performClick()
        tag("settings.confirmRestore").performClick()
        compose.waitForIdle()
        assertEquals(AppSettings(), settings.settings)
        assertEquals(2, library.workouts.size)
    }

    // endregion
}
