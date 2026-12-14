package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.engine.Interval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutPlanFromWorkoutTest {

    private val squats = Exercise(name = "Squats")
    private val plank = Exercise(name = "Plank", training = 45, rest = 10)

    @Test
    fun everyRoundRepeatsBaseSequenceByDefault() {
        val plan = Workout(defaultTraining = 30, defaultRest = 15, rounds = 2, baseSequence = listOf(squats, plank)).plan()

        assertEquals(2, plan.totalRounds)
        assertEquals(2 * 2 * 2, plan.intervals.size)
        val oneRound = listOf("Squats", "Squats", "Plank", "Plank")
        assertEquals(oneRound + oneRound, plan.intervals.map { it.exerciseName })
        assertEquals(listOf(1, 1, 1, 1, 2, 2, 2, 2), plan.intervals.map { it.round })
        assertEquals(listOf(1, 1, 2, 2, 1, 1, 2, 2), plan.intervals.map { it.station })
    }

    @Test
    fun ownTimesOverrideDefaults() {
        val plan = Workout(defaultTraining = 30, defaultRest = 15, rounds = 1, baseSequence = listOf(squats, plank)).plan()

        assertEquals(listOf(15, 30, 10, 45), plan.intervals.map { it.duration })
        assertEquals(
            listOf(Interval.Kind.Rest, Interval.Kind.Training, Interval.Kind.Rest, Interval.Kind.Training),
            plan.intervals.map { it.kind },
        )
        assertEquals(100, plan.totalDuration)
    }

    @Test
    fun customRoundUsesItsOwnSequenceAndLength() {
        val burpees = Exercise(name = "Burpees")
        val plan = Workout(rounds = 3, baseSequence = listOf(squats, plank), customRounds = mapOf(2 to listOf(burpees))).plan()

        val round2 = plan.intervals.filter { it.round == 2 }
        assertEquals(listOf("Burpees", "Burpees"), round2.map { it.exerciseName })
        assertTrue(round2.all { it.stationsInRound == 1 })
        assertEquals(listOf("Squats", "Squats", "Plank", "Plank"), plan.intervals.filter { it.round == 3 }.map { it.exerciseName })
        assertEquals(5, plan.exerciseCount)
    }

    @Test
    fun blankNamesBecomeNull() {
        val workout = Workout(rounds = 1, baseSequence = listOf(Exercise(name = "   "), Exercise(name = " Lunges ")))
        assertEquals(listOf(null, null, "Lunges", "Lunges"), workout.plan().intervals.map { it.exerciseName })
    }

    @Test
    fun noExercisesMeansEmptyPlan() {
        assertTrue(Workout().plan().isEmpty)
    }

    @Test
    fun emptyCustomRoundIsSkipped() {
        val plan = Workout(rounds = 2, baseSequence = listOf(squats), customRounds = mapOf(1 to emptyList())).plan()
        assertTrue(plan.intervals.all { it.round == 2 })
    }

    @Test
    fun customizationIsDetected() {
        assertFalse(Workout(baseSequence = listOf(Exercise(), Exercise(name = "  "))).hasCustomization)
        assertTrue(Workout(baseSequence = listOf(Exercise(name = "Squats"))).hasCustomization)
        assertTrue(Workout(baseSequence = listOf(Exercise(training = 50))).hasCustomization)
        assertTrue(Workout(baseSequence = listOf(Exercise(rest = 5))).hasCustomization)
        assertTrue(Workout(rounds = 2, baseSequence = listOf(Exercise()), customRounds = mapOf(2 to listOf(Exercise()))).hasCustomization)
    }
}

class WorkoutDecodingTest {

    private fun decode(json: String) = WorkoutLibrary.JSON.decodeFromString(Workout.serializer(), json)

    @Test
    fun roundTripKeepsEverything() {
        val workout = Workout(
            name = "Legs", defaultTraining = 40, defaultRest = 20, rounds = 3,
            baseSequence = listOf(Exercise(name = "Squats", training = 50)),
            customRounds = mapOf(2 to listOf(Exercise(name = "Lunges", rest = 5))),
        )
        val json = WorkoutLibrary.JSON.encodeToString(Workout.serializer(), workout)
        assertEquals(workout, decode(json))
    }

    @Test
    fun missingKeysFallBackToDefaults() {
        val workout = decode("""{"name": "Old"}""")
        assertEquals("Old", workout.name)
        assertEquals(30, workout.defaultTraining)
        assertEquals(18, workout.defaultRest)
        assertEquals(3, workout.rounds)
        assertTrue(workout.baseSequence.isEmpty())
        assertTrue(workout.customRounds.isEmpty())
        assertFalse(workout.isBasic) // missing isBasic: a regular workout
    }

    @Test
    fun unknownKeysAreIgnored() {
        assertEquals("New", decode("""{"name": "New", "addedInAFutureVersion": 1}""").name)
    }

    @Test
    fun outOfRangeValuesAreClampedAndStrayRoundsDropped() {
        val workout = decode(
            """
            {"rounds": 2, "defaultTraining": 0, "defaultRest": 9999,
             "baseSequence": [{"name": "A", "training": 5000, "rest": -3}],
             "customRounds": {"1": [{"name": "B"}], "7": [{"name": "C"}]}}
            """,
        ).limited()
        assertEquals(1, workout.defaultTraining)
        assertEquals(600, workout.defaultRest)
        assertEquals(600, workout.baseSequence.first().training)
        assertEquals(1, workout.baseSequence.first().rest)
        assertEquals(setOf(1), workout.customRounds.keys)
    }

    @Test
    fun readsTheIosFileFormat() {
        // As written by the iOS app (JSONEncoder, sorted keys, uppercase UUIDs).
        val workout = decode(
            """
            {"baseSequence":[{"id":"6F9619FF-8B86-D011-B42D-00C04FC964FF","name":"Squats","training":50}],
             "customRounds":{"2":[{"id":"7F9619FF-8B86-D011-B42D-00C04FC964FF","name":"Lunges"}]},
             "defaultRest":20,"defaultTraining":40,"id":"8F9619FF-8B86-D011-B42D-00C04FC964FF",
             "isBasic":false,"name":"Legs","rounds":3}
            """,
        )
        assertEquals("8F9619FF-8B86-D011-B42D-00C04FC964FF", workout.id)
        assertEquals(listOf("Squats"), workout.baseSequence.map { it.name })
        assertEquals(50, workout.baseSequence.first().training)
        assertEquals(null, workout.baseSequence.first().rest)
        assertEquals(listOf("Lunges"), workout.customRounds[2]?.map { it.name })
    }
}
