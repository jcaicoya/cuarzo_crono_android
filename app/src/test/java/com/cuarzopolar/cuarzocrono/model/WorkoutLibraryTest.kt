package com.cuarzopolar.cuarzocrono.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkoutLibraryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun makeFile(): File = File(folder.newFolder(), "workouts.json")

    private fun write(json: String, file: File) {
        file.parentFile.mkdirs()
        file.writeText(json)
    }

    /** The saved workouts, without Basic. */
    private fun regular(library: WorkoutLibrary) = library.workouts.drop(1)

    @Test
    fun startsWithOnlyBasicWhenNoFile() {
        val library = WorkoutLibrary(makeFile())
        assertEquals(1, library.workouts.size)
        assertTrue(library.basic.isBasic)
    }

    @Test
    fun basicUsesResetValues() {
        val basic = WorkoutLibrary(makeFile()).basic
        assertTrue(basic.name.isEmpty())
        assertEquals(3, basic.rounds)
        assertEquals(6, basic.baseSequence.size)
        assertTrue(basic.baseSequence.all { it.name.isEmpty() && it.training == null && it.rest == null })
        assertEquals(45, basic.defaultTraining)
        assertEquals(15, basic.defaultRest)
    }

    @Test
    fun changesPersistAcrossInstances() {
        val file = makeFile()
        val library = WorkoutLibrary(file)
        val workout = library.create()!!.copy(name = "Legs", baseSequence = listOf(Exercise(name = "Squats")))
        library.update(workout)
        val other = library.add(Workout(name = "Core"))!!

        val reloaded = WorkoutLibrary(file)
        assertEquals(library.workouts, reloaded.workouts)
        assertEquals(listOf(workout, other), regular(reloaded))

        reloaded.delete(other.id)
        assertEquals(listOf(workout), regular(WorkoutLibrary(file)))
    }

    @Test
    fun changesArePublished() {
        val library = WorkoutLibrary(makeFile())
        library.add(Workout(name = "Legs"))
        assertEquals(library.workouts, library.workoutsFlow.value)
        assertEquals(2, library.workoutsFlow.value.size)
    }

    @Test
    fun duplicateInsertsCopyAfterOriginalWithNextFreeName() {
        val library = WorkoutLibrary(makeFile())
        val a = library.add(Workout(name = "A", baseSequence = listOf(Exercise(name = "Squats"))))!!
        val b = library.add(Workout(name = "B"))!!

        val copy = library.duplicate(a.id)!!
        val copy2 = library.duplicate(a.id)!!
        val copyOfCopy = library.duplicate(copy.id)!!

        assertEquals(listOf(a.id, copy2.id, copy.id, copyOfCopy.id, b.id), regular(library).map { it.id })
        assertEquals("A 2", copy.name)
        assertEquals("A 3", copy2.name)
        assertEquals("A 4", copyOfCopy.name)
        assertEquals(a.baseSequence, copy.baseSequence)
        assertNotEquals(a.id, copy.id)
    }

    @Test
    fun duplicateOfUnnamedWorkoutGetsTheDefaultName() {
        val library = WorkoutLibrary(makeFile())
        val unnamed = library.add(Workout(name = "  "))!!
        library.add(Workout(name = "Entrenamiento"))

        val copy = library.duplicate(unnamed.id, defaultName = "Entrenamiento")!!
        assertEquals("Entrenamiento 2", copy.name)
    }

    @Test
    fun updateWithUnknownIdIsIgnored() {
        val library = WorkoutLibrary(makeFile())
        library.update(Workout(name = "Ghost"))
        assertTrue(regular(library).isEmpty())
    }

    @Test
    fun unreadableFileIsBackedUpAndLibraryStartsWithBasic() {
        val file = makeFile()
        write("not json", file)

        val library = WorkoutLibrary(file)
        assertEquals(1, library.workouts.size)
        assertTrue(file.parentFile.list()!!.any { it.startsWith("workouts-unreadable-") })
    }

    @Test
    fun fileFromNewerVersionIsNotOverwritten() {
        val file = makeFile()
        write("""{"version": 99, "workouts": []}""", file)

        WorkoutLibrary(file) // saves a new file; the newer one must have been kept aside

        assertTrue(file.parentFile.list()!!.any { it.startsWith("workouts-unreadable-") })
    }

    @Test
    fun exerciseNamesIncludeBaseAndCustomRounds() {
        val library = WorkoutLibrary(makeFile())
        library.add(
            Workout(
                rounds = 2, baseSequence = listOf(Exercise(name = "Squats"), Exercise(name = " ")),
                customRounds = mapOf(2 to listOf(Exercise(name = "Lunges"))),
            ),
        )
        library.add(Workout(baseSequence = listOf(Exercise(name = " Squats "))))

        assertEquals(listOf("Lunges", "Squats", "Squats"), library.exerciseNames.sorted())
    }

    // region Basic

    @Test
    fun version1FileGetsBasicFirstAndIsSavedAsVersion2() {
        val file = makeFile()
        write("""{"version": 1, "workouts": [{"name": "Legs", "rounds": 2}]}""", file)

        val library = WorkoutLibrary(file)
        assertEquals(listOf(true, false), library.workouts.map { it.isBasic })
        assertEquals("Legs", library.workouts[1].name)
        assertTrue(file.readText().contains(""""version": 2"""))
    }

    @Test
    fun basicIsMovedFirstAndExtraBasicsBecomeRegular() {
        val file = makeFile()
        write(
            """
            {"version": 2, "workouts": [{"name": "Legs"}, {"isBasic": true, "rounds": 2},
                                        {"isBasic": true, "name": "Other"}]}
            """,
            file,
        )

        val library = WorkoutLibrary(file)
        assertEquals(listOf(true, false, false), library.workouts.map { it.isBasic })
        assertEquals(2, library.basic.rounds)
        assertEquals(listOf("", "Legs", "Other"), library.workouts.map { it.name })
    }

    @Test
    fun basicCannotBeDeletedRenamedOrDemoted() {
        val library = WorkoutLibrary(makeFile())
        val basicId = library.basic.id
        library.delete(basicId)
        assertEquals(basicId, library.basic.id)

        library.update(library.basic.copy(name = "Mine", isBasic = false, rounds = 5))
        assertTrue(library.basic.isBasic)
        assertTrue(library.basic.name.isEmpty())
        assertEquals(5, library.basic.rounds)
    }

    @Test
    fun addedWorkoutsAreNeverBasic() {
        val library = WorkoutLibrary(makeFile())
        val added = library.add(Workout(isBasic = true))!!
        assertFalse(added.isBasic)
        val copy = library.duplicate(library.basic.id, basicName = "Básico")!!
        assertFalse(copy.isBasic)
        assertEquals("Básico 2", copy.name) // "Básico" itself is reserved
        assertEquals(1, library.workouts.count { it.isBasic })
    }

    @Test
    fun resetBasicKeepsIdAndPosition() {
        val library = WorkoutLibrary(makeFile())
        library.update(library.basic.copy(rounds = 7, defaultTraining = 10))
        library.add(Workout(name = "Legs"))
        val id = library.basic.id

        library.resetBasic()

        val basic = library.basic
        assertEquals(id, basic.id)
        assertTrue(basic.isBasic)
        assertEquals(3, basic.rounds)
        assertEquals(6, basic.baseSequence.size)
        assertEquals(45, basic.defaultTraining)
        assertEquals(15, basic.defaultRest)
        assertEquals(2, library.workouts.size)
    }

    // endregion

    // region Limits

    @Test
    fun atMostTenWorkoutsIncludingBasic() {
        val library = WorkoutLibrary(makeFile())
        for (index in 1..9) assertNotNull(library.add(Workout(name = "W$index")))
        assertEquals(WorkoutLibrary.MAX_WORKOUTS, library.workouts.size)
        assertFalse(library.canCreate)
        assertNull(library.create())
        assertNull(library.duplicate(library.basic.id))
        assertEquals(10, library.workouts.size)
    }

    @Test
    fun extraWorkoutsInFileAreDropped() {
        val file = makeFile()
        val list = (1..12).joinToString(",") { """{"name": "W$it"}""" }
        write("""{"version": 2, "workouts": [$list]}""", file)

        val library = WorkoutLibrary(file)
        assertEquals(10, library.workouts.size)
        assertEquals("W9", library.workouts.last().name)
    }

    @Test
    fun roundsAndExercisesAreLimited() {
        val library = WorkoutLibrary(makeFile())
        val many = List(25) { Exercise() }
        val added = library.add(Workout(rounds = 15, baseSequence = many, customRounds = mapOf(2 to many, 12 to many)))!!
        assertEquals(10, added.rounds)
        assertEquals(20, added.baseSequence.size)
        assertEquals(20, added.customRounds[2]?.size)
        assertNull(added.customRounds[12])
    }

    // endregion

    // region Names

    @Test
    fun namesCompareIgnoringCaseAccentsAndSpaces() {
        assertEquals(WorkoutLibrary.normalizedName("  Piernas   Fuertes "), WorkoutLibrary.normalizedName("piernas fuertes"))
        assertEquals(WorkoutLibrary.normalizedName("Básico"), WorkoutLibrary.normalizedName("BASICO"))
        assertNotEquals(WorkoutLibrary.normalizedName("Legs"), WorkoutLibrary.normalizedName("Legs 2"))
    }

    @Test
    fun takenNamesIncludeReservedAndOtherWorkouts() {
        val library = WorkoutLibrary(makeFile())
        val legs = library.add(Workout(name = "Legs"))!!

        assertTrue(library.isNameTaken(" LEGS "))
        assertFalse(library.isNameTaken("Legs", excluding = legs.id))
        assertTrue(library.isNameTaken("basic"))
        assertTrue(library.isNameTaken("basico"))
        assertFalse(library.isNameTaken("   "))
        assertFalse(library.isNameTaken("Core"))
    }

    @Test
    fun nextFreeNameSkipsTakenNumbers() {
        val library = WorkoutLibrary(makeFile())
        assertEquals("Core", library.nextFreeName(" Core "))
        library.add(Workout(name = "Legs"))
        library.add(Workout(name = "legs 2"))
        assertEquals("Legs 3", library.nextFreeName("Legs"))
        assertEquals("Legs 3", library.nextFreeName("Legs 2"))
        assertEquals("Básico 2", library.nextFreeName("Básico"))
    }

    // endregion
}
