package com.cuarzopolar.cuarzocrono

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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cuarzopolar.cuarzocrono.model.Exercise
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

/** Key flows of Home, detail and editor, on throwaway storage. */
@RunWith(AndroidJUnit4::class)
class CuarzoCronoUiTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var library: WorkoutLibrary

    /** "Seeded": 2 rounds, 1 exercise "Squats", 3 s / 3 s. */
    private fun launch(seed: Boolean = false, fill: Boolean = false) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        library = WorkoutLibrary(File(File(context.cacheDir, "uiTest-${UUID.randomUUID()}"), "workouts.json"))
        if (seed) {
            library.add(Workout(name = "Seeded", defaultTraining = 3, defaultRest = 3, rounds = 2,
                                baseSequence = listOf(Exercise(name = "Squats"))))
        }
        if (fill) {
            var number = 1
            while (library.canCreate) library.add(Workout(name = "Workout ${number++}", baseSequence = listOf(Exercise())))
        }
        compose.setContent { CuarzoCronoApp(library) }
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
}
