package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.model.WorkoutEditor.SaveProblem
import com.cuarzopolar.cuarzocrono.model.WorkoutEditor.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkoutEditorTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun makeEditor(workout: Workout = Workout(rounds = 3, baseSequence = listOf(Exercise(name = "A"), Exercise(name = "B")))) =
        WorkoutEditor(workout)

    private fun makeLibrary() = WorkoutLibrary(File(folder.newFolder(), "workouts.json"))

    private fun names(editor: WorkoutEditor, target: Target) = editor.exercises(target).map { it.name }

    // region Save state

    @Test
    fun existingWorkoutCanBeSavedOnlyWithChanges() {
        val editor = makeEditor()
        assertFalse(editor.hasChanges)
        assertFalse(editor.canSave)

        editor.setName("Legs")
        assertTrue(editor.hasChanges)
        assertTrue(editor.canSave)
        assertEquals("", editor.original.name)
        assertEquals("Legs", editor.workoutFlow.value.name)
    }

    @Test
    fun undoingAChangeLeavesNoChanges() {
        val editor = makeEditor()
        editor.setRounds(5)
        editor.setRounds(3)
        assertFalse(editor.hasChanges)
    }

    @Test
    fun newWorkoutCanAlwaysBeSaved() {
        val editor = WorkoutEditor(Workout(), isNew = true)
        assertFalse(editor.hasChanges)
        assertTrue(editor.canSave)
    }

    @Test
    fun changesInRoundsAndExercisesCount() {
        val editor = makeEditor()
        editor.customize(2)
        assertTrue(editor.hasChanges)

        val other = makeEditor()
        other.updateExercise(other.exercises(Target.Base).first().copy(training = 50), Target.Base)
        assertTrue(other.hasChanges)
    }

    // endregion

    // region Save validation and names

    @Test
    fun takenNameBlocksSaving() {
        val library = makeLibrary()
        library.add(Workout(name = "Legs"))
        val editor = WorkoutEditor(Workout(), isNew = true)
        assertNull(editor.saveProblem(library))

        editor.setName("  LÉGS ")
        assertEquals(SaveProblem.NameTaken, editor.saveProblem(library))

        editor.setName("Básico") // reserved for Basic
        assertEquals(SaveProblem.NameTaken, editor.saveProblem(library))

        editor.setName("Arms")
        assertNull(editor.saveProblem(library))
    }

    @Test
    fun ownNameIsNotTaken() {
        val library = makeLibrary()
        val legs = library.add(Workout(name = "Legs"))!!
        val editor = WorkoutEditor(legs)
        editor.setName("legs")
        assertNull(editor.saveProblem(library))
    }

    @Test
    fun newWorkoutCannotBeSavedWhenLibraryIsFull() {
        val library = makeLibrary()
        while (library.canCreate) library.add(Workout())
        val editor = WorkoutEditor(Workout(name = "Extra"), isNew = true)
        assertEquals(SaveProblem.LibraryFull, editor.saveProblem(library))
    }

    @Test
    fun emptyNameGetsTheNextFreeDefaultName() {
        val library = makeLibrary()
        library.add(Workout(name = "Workout"))
        val editor = WorkoutEditor(Workout(name = "   "), isNew = true)
        assertEquals("Workout 2", editor.workoutToSave(library, "Workout").name)
    }

    @Test
    fun savedNameHasNoExtraSpaces() {
        val editor = WorkoutEditor(Workout(), isNew = true)
        editor.setName("  Full   body ")
        assertEquals("Full body", editor.workoutToSave(makeLibrary(), "Workout").name)
    }

    @Test
    fun basicKeepsNoName() {
        val library = makeLibrary()
        val editor = WorkoutEditor(library.basic)
        assertTrue(editor.workoutToSave(library, "Workout").name.isEmpty())
        assertNull(editor.saveProblem(library))
        editor.setName("Mine")
        assertTrue(editor.workout.name.isEmpty())
    }

    // endregion

    // region Simple level

    private fun legs(rounds: Int = 3) =
        Workout(name = "Legs", defaultTraining = 30, defaultRest = 18, rounds = rounds,
                baseSequence = listOf(Exercise(), Exercise(name = "Squats")))

    @Test
    fun roundsStayWithinLimits() {
        val editor = WorkoutEditor(legs(rounds = 1))
        assertFalse(editor.canRemoveRound)
        editor.setRounds(0)
        assertEquals(1, editor.workout.rounds)
        editor.setRounds(11)
        assertEquals(10, editor.workout.rounds)
        assertFalse(editor.canAddRound)
    }

    @Test
    fun stationsAreAddedAndRemovedAtTheEndOfTheBase() {
        val editor = WorkoutEditor(legs().copy(customRounds = mapOf(2 to listOf(Exercise(name = "A")))))

        editor.addStation()
        assertEquals(3, editor.stations)
        assertEquals("", editor.workout.baseSequence.last().name)
        assertNull(editor.workout.baseSequence.last().training)
        assertEquals(1, editor.workout.customRounds[2]?.size) // customized rounds untouched

        editor.removeLastStation()
        editor.removeLastStation()
        assertEquals(listOf(""), editor.workout.baseSequence.map { it.name })
    }

    @Test
    fun stationsStayWithinLimits() {
        val editor = WorkoutEditor(Workout(baseSequence = listOf(Exercise())))
        assertFalse(editor.canRemoveStation)
        editor.removeLastStation()
        assertEquals(1, editor.stations)

        repeat(30) { editor.addStation() }
        assertEquals(Workout.MAX_EXERCISES_PER_ROUND, editor.stations)
        assertFalse(editor.canAddStation)
    }

    @Test
    fun onlyNamedLastStationAsksBeforeRemoval() {
        val editor = WorkoutEditor(legs())
        assertEquals("Squats", editor.lastStationIfNamed?.name)
        editor.addStation()
        assertNull(editor.lastStationIfNamed)
        assertNull(WorkoutEditor(Workout(baseSequence = listOf(Exercise(name = "   ")))).lastStationIfNamed)
    }

    @Test
    fun timesMoveToMultiplesOfFive() {
        val cases = listOf(
            Triple(18, true, 20), Triple(18, false, 15), Triple(20, false, 15), Triple(20, true, 25),
            Triple(5, false, 1), Triple(1, true, 5), Triple(1, false, 1), Triple(600, true, 600), Triple(598, true, 600),
        )
        for ((seconds, up, expected) in cases) assertEquals(expected, WorkoutEditor.stepped(seconds, up))
    }

    @Test
    fun defaultTimesChangeButOwnTimesDoNot() {
        val own = Exercise(name = "Plank", training = 60, rest = 10)
        val editor = WorkoutEditor(Workout(defaultTraining = 30, defaultRest = 18, rounds = 1, baseSequence = listOf(Exercise(), own)))
        editor.stepDefaultTraining(up = true)
        editor.stepDefaultRest(up = false)

        assertEquals(35, editor.workout.defaultTraining)
        assertEquals(15, editor.workout.defaultRest)
        assertEquals(listOf(15, 35, 10, 60), editor.plan.intervals.map { it.duration })
    }

    @Test
    fun hasChangesIgnoresExerciseIds() {
        val editor = WorkoutEditor(legs())
        editor.addStation()
        assertTrue(editor.hasChanges)
        editor.removeLastStation()
        assertFalse(editor.hasChanges)

        editor.removeLastStation()
        editor.addStation()
        assertTrue(editor.hasChanges) // "Squats" was replaced by an unnamed exercise
    }

    // endregion

    // region Limits and fields

    @Test
    fun roundAndExerciseLimits() {
        val editor = makeEditor()
        assertTrue(editor.canAddRound)
        editor.setRounds(Workout.ROUNDS_RANGE.last)
        assertFalse(editor.canAddRound)

        assertFalse(editor.isFull(Target.Base))
        while (editor.canAddExercise(Target.Base)) editor.addExercise(Target.Base)
        assertTrue(editor.isFull(Target.Base))
        assertEquals(Workout.MAX_EXERCISES_PER_ROUND, editor.exercises(Target.Base).size)
        assertFalse(editor.isFull(Target.Round(2))) // not customized: not editable
    }

    @Test
    fun durationsAndRoundsAreClamped() {
        val editor = makeEditor()
        editor.setDefaultTraining(0)
        editor.setDefaultRest(10_000)
        editor.setRounds(99)
        assertEquals(1, editor.workout.defaultTraining)
        assertEquals(600, editor.workout.defaultRest)
        assertEquals(10, editor.workout.rounds)
    }

    @Test
    fun removeExerciseById() {
        val editor = makeEditor()
        editor.removeExercise(editor.exercises(Target.Base).last().id, Target.Base)
        assertEquals(listOf("A"), names(editor, Target.Base))

        editor.customize(2)
        editor.removeExercise(editor.exercises(Target.Round(2)).first().id, Target.Round(2))
        assertTrue(editor.exercises(Target.Round(2)).isEmpty())
        assertEquals(listOf("A"), names(editor, Target.Base)) // base untouched

        editor.removeExercise(editor.exercises(Target.Base)[0].id, Target.Round(3)) // not customized: ignored
        assertEquals(listOf("A"), names(editor, Target.Base))
    }

    @Test
    fun noMoreThanTwentyExercisesPerRound() {
        val editor = makeEditor(Workout(rounds = 2, baseSequence = List(20) { Exercise() }, customRounds = mapOf(2 to listOf(Exercise()))))
        assertFalse(editor.canAddExercise(Target.Base))
        assertNull(editor.addExercise(Target.Base))
        assertEquals(20, editor.workout.baseSequence.size)
        assertTrue(editor.canAddExercise(Target.Round(2)))
        assertFalse(editor.canAddExercise(Target.Round(1))) // follows the base: not editable
    }

    // endregion

    // region Exercises

    @Test
    fun addUpdateAndRemoveExercises() {
        val editor = makeEditor()
        val id = editor.addExercise(Target.Base)!!
        assertEquals(listOf("A", "B", ""), names(editor, Target.Base))

        editor.updateExercise(editor.exercise(id, Target.Base)!!.copy(name = "C", training = 9_999), Target.Base)
        assertEquals(listOf("A", "B", "C"), names(editor, Target.Base))
        assertEquals(600, editor.exercise(id, Target.Base)?.training)

        editor.removeExercise(editor.exercises(Target.Base)[0].id, Target.Base)
        assertEquals(listOf("B", "C"), names(editor, Target.Base))
    }

    @Test
    fun exercisesMoveUpAndDown() {
        val editor = makeEditor(Workout(baseSequence = listOf("A", "B", "C").map { Exercise(name = it) }))
        val (a, _, c) = editor.exercises(Target.Base)

        assertFalse(editor.canMove(a.id, Target.Base, -1))
        assertFalse(editor.canMove(c.id, Target.Base, +1))

        editor.move(a.id, Target.Base, +1)
        assertEquals(listOf("B", "A", "C"), names(editor, Target.Base))
        editor.move(c.id, Target.Base, -1)
        assertEquals(listOf("B", "C", "A"), names(editor, Target.Base))
        editor.move(a.id, Target.Base, +1) // already last: ignored
        assertEquals(listOf("B", "C", "A"), names(editor, Target.Base))
    }

    @Test
    fun exercisesOfRoundsFollowingTheBaseCannotMove() {
        val editor = makeEditor()
        val a = editor.exercises(Target.Round(2)).first()
        assertFalse(editor.canMove(a.id, Target.Round(2), +1))
    }

    // endregion

    // region Rounds

    @Test
    fun roundsFollowBaseUntilCustomized() {
        val editor = makeEditor()
        assertFalse(editor.isEditable(Target.Round(2)))
        assertEquals(listOf("A", "B"), names(editor, Target.Round(2)))

        editor.addExercise(Target.Base)
        assertEquals(listOf("A", "B", ""), names(editor, Target.Round(2))) // base changes propagate
    }

    @Test
    fun customizeCopiesBaseWithNewIds() {
        val editor = makeEditor()
        editor.customize(2)

        assertTrue(editor.workout.isCustom(2))
        assertTrue(editor.isEditable(Target.Round(2)))
        assertEquals(listOf("A", "B"), names(editor, Target.Round(2)))
        val baseIds = editor.exercises(Target.Base).map { it.id }.toSet()
        assertTrue(editor.exercises(Target.Round(2)).none { it.id in baseIds })
    }

    @Test
    fun customizedRoundIsIndependentFromBase() {
        val editor = makeEditor()
        editor.customize(2)
        editor.removeExercise(editor.exercises(Target.Round(2))[0].id, Target.Round(2))
        editor.addExercise(Target.Base)

        assertEquals(listOf("B"), names(editor, Target.Round(2)))
        assertEquals(listOf("A", "B", ""), names(editor, Target.Base))
        assertEquals(listOf("A", "B", ""), names(editor, Target.Round(3)))
    }

    @Test
    fun customizeIgnoresInvalidOrAlreadyCustomRounds() {
        val editor = makeEditor()
        editor.customize(0)
        editor.customize(4)
        assertTrue(editor.workout.customRounds.isEmpty())

        editor.customize(1)
        editor.removeExercise(editor.exercises(Target.Round(1))[0].id, Target.Round(1))
        editor.customize(1) // must not overwrite the edits
        assertEquals(listOf("B"), names(editor, Target.Round(1)))
    }

    @Test
    fun resetToBaseDiscardsCustomization() {
        val editor = makeEditor()
        editor.customize(2)
        editor.removeExercise(editor.exercises(Target.Round(2))[0].id, Target.Round(2))
        editor.resetToBase(2)

        assertFalse(editor.workout.isCustom(2))
        assertEquals(listOf("A", "B"), names(editor, Target.Round(2)))
    }

    @Test
    fun reducingRoundsDropsCustomRoundsBeyondCount() {
        val editor = makeEditor()
        editor.customize(1)
        editor.customize(3)

        assertEquals(listOf(3), editor.customRoundsLost(ifRoundsSetTo = 2))
        assertTrue(editor.customRoundsLost(ifRoundsSetTo = 3).isEmpty())

        editor.setRounds(2)
        assertEquals(setOf(1), editor.workout.customRounds.keys)

        editor.setRounds(5)
        assertFalse(editor.workout.isCustom(3)) // not resurrected
    }

    @Test
    fun planReflectsEdits() {
        val editor = makeEditor(Workout(defaultTraining = 30, defaultRest = 10, rounds = 2, baseSequence = listOf(Exercise(name = "A"))))
        assertEquals(2 * 40, editor.plan.totalDuration)

        editor.customize(2)
        editor.addExercise(Target.Round(2))
        assertEquals(3, editor.plan.exerciseCount)
    }

    // endregion
}
