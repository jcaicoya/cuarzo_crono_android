package com.cuarzopolar.cuarzocrono.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Monotonic instants for the tests (nanoseconds). */
internal const val T0 = 1_000_000_000_000L
internal fun ms(value: Long) = value * 1_000_000L
internal fun sec(value: Long) = value * WorkoutEngine.NANOS_PER_SECOND

class WorkoutEngineTest {

    private data class Snapshot(val phase: Phase, val round: Int, val station: Int)

    private fun snapshot(e: WorkoutEngine) = Snapshot(e.phase, e.round, e.station)

    @Test
    fun startsInRestWithRestDuration() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(rounds = 3, stations = 6, training = 30, rest = 18))
        assertEquals(Phase.Rest, engine.phase)
        assertEquals(1, engine.round)
        assertEquals(1, engine.station)
        assertEquals(18, engine.remainingSeconds)
        assertFalse(engine.isRunning)
    }

    @Test
    fun fullSequenceEndsAfterLastTrainingWithoutFinalRest() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(rounds = 2, stations = 2, training = 3, rest = 2))
        engine.resume(T0)

        val seen = mutableListOf(snapshot(engine))
        // Total = 4 × (2 + 3) = 20 s. Tick every 100 ms up to 25 s.
        for (t in 100L..25_000L step 100) {
            engine.tick(T0 + ms(t))
            val s = snapshot(engine)
            if (s != seen.last()) seen += s
        }

        assertEquals(
            listOf(
                Snapshot(Phase.Rest, 1, 1),
                Snapshot(Phase.Training, 1, 1),
                Snapshot(Phase.Rest, 1, 2),
                Snapshot(Phase.Training, 1, 2),
                Snapshot(Phase.Rest, 2, 1),
                Snapshot(Phase.Training, 2, 1),
                Snapshot(Phase.Rest, 2, 2),
                Snapshot(Phase.Training, 2, 2),
                Snapshot(Phase.Finished, 2, 2),
            ),
            seen,
        )
        assertFalse(engine.isRunning)
    }

    @Test
    fun finishesExactlyAtTotalDuration() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(rounds = 1, stations = 2, training = 5, rest = 4))
        engine.resume(T0)

        engine.tick(T0 + ms(17_999))
        assertEquals(Phase.Training, engine.phase)
        assertEquals(1, engine.remainingSeconds)

        engine.tick(T0 + sec(18))
        assertEquals(Phase.Finished, engine.phase)
    }

    @Test
    fun cuesWithDefaultReadyOfThreeSeconds() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(rounds = 1, stations = 2, training = 5, rest = 5))
        val cues = mutableListOf<Cue>()
        engine.onCue = { cues += it }
        engine.resume(T0)

        for (t in 50L..25_000L step 50) engine.tick(T0 + ms(t))

        val countdown = List(3) { Cue.Countdown }
        assertEquals(
            countdown + Cue.TrainingStart + countdown + Cue.RestStart +
                countdown + Cue.TrainingStart + countdown + Cue.Finish,
            cues,
        )
    }

    @Test
    fun readySecondsControlsCountdownAndReadyState() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(1, 1, training = 10, rest = 10), readySeconds = 5)
        var countdownBeeps = 0
        engine.onCue = { if (it == Cue.Countdown) countdownBeeps += 1 }
        engine.resume(T0)

        engine.tick(T0 + ms(4_500)) // 5.5 s left → shows 6
        assertFalse(engine.isReady)
        engine.tick(T0 + ms(5_500)) // shows 5
        assertTrue(engine.isReady)

        for (t in 5_600L..21_000L step 100) {
            engine.tick(T0 + ms(t))
            if (engine.phase == Phase.Training) assertFalse(engine.isReady)
        }

        // 5, 4, 3, 2, 1 at the end of rest and again at the end of training.
        assertEquals(10, countdownBeeps)
        assertEquals(Phase.Finished, engine.phase)
    }

    @Test
    fun readyLongerThanRestIsLimitedToRest() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(1, 1, training = 5, rest = 2), readySeconds = 5)
        assertTrue(engine.isReady) // whole rest is "ready"
    }

    @Test
    fun noCountdownBeepWhenPhaseStartsInsideReadyWindow() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(1, 1, training = 3, rest = 1))
        val cues = mutableListOf<Cue>()
        engine.onCue = { cues += it }
        engine.resume(T0)

        engine.tick(T0 + sec(1)) // rest ends → training starts showing 3
        assertEquals(listOf(Cue.TrainingStart), cues)
        assertEquals(3, engine.remainingSeconds)

        engine.tick(T0 + ms(2_001)) // shows 2
        assertEquals(listOf(Cue.TrainingStart, Cue.Countdown), cues)
    }

    @Test
    fun pauseKeepsSubSecondRemainder() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(1, 1, training = 10, rest = 10))
        engine.resume(T0)

        engine.pause(T0 + ms(1_500)) // 8.5 s left
        assertFalse(engine.isRunning)

        // Time while paused does not count.
        engine.tick(T0 + sec(100))
        assertEquals(Phase.Rest, engine.phase)

        val t1 = T0 + sec(100)
        engine.resume(t1)
        engine.tick(t1 + ms(8_400))
        assertEquals(Phase.Rest, engine.phase)
        assertEquals(1, engine.remainingSeconds)

        engine.tick(t1 + ms(8_500))
        assertEquals(Phase.Training, engine.phase)
        assertEquals(10, engine.remainingSeconds)
    }

    @Test
    fun cannotResumeWhenFinished() {
        val engine = WorkoutEngine(WorkoutPlan.uniform(1, 1, training = 1, rest = 1))
        engine.resume(T0)
        engine.tick(T0 + sec(2))
        assertEquals(Phase.Finished, engine.phase)

        engine.resume(T0 + sec(3))
        assertFalse(engine.isRunning)
    }

    @Test
    fun runsCustomPlanWithVariableDurationsAndNames() {
        val plan = WorkoutPlan(
            listOf(
                Interval(Interval.Kind.Rest, 2, 1, 1, 2, "Squats"),
                Interval(Interval.Kind.Training, 5, 1, 1, 2, "Squats"),
                Interval(Interval.Kind.Rest, 1, 1, 2, 2, "Plank"),
                Interval(Interval.Kind.Training, 8, 1, 2, 2, "Plank"),
            ),
            totalRounds = 1,
        )
        val engine = WorkoutEngine(plan)
        engine.resume(T0)

        assertEquals(2, engine.remainingSeconds)
        assertEquals("Squats", engine.exerciseName)

        engine.tick(T0 + sec(2))
        assertEquals(Phase.Training, engine.phase)
        assertEquals(5, engine.remainingSeconds)

        engine.tick(T0 + sec(7))
        assertEquals(Phase.Rest, engine.phase)
        assertEquals(2, engine.station)
        assertEquals("Plank", engine.exerciseName)
        assertEquals(1, engine.remainingSeconds)

        engine.tick(T0 + sec(8))
        assertEquals(Phase.Training, engine.phase)
        assertEquals(8, engine.remainingSeconds)

        engine.tick(T0 + sec(16))
        assertEquals(Phase.Finished, engine.phase)
        assertEquals(2, engine.station) // last interval kept for display
    }

    @Test
    fun emptyPlanIsFinishedAndCannotStart() {
        val engine = WorkoutEngine(WorkoutPlan(emptyList(), totalRounds = 1))
        assertEquals(Phase.Finished, engine.phase)
        assertNull(engine.current)
        engine.resume(T0)
        assertFalse(engine.isRunning)
    }

    @Test
    fun secondsAreRoundedUp() {
        assertEquals(0, WorkoutEngine.ceilSeconds(0))
        assertEquals(0, WorkoutEngine.ceilSeconds(-5))
        assertEquals(1, WorkoutEngine.ceilSeconds(1))
        assertEquals(1, WorkoutEngine.ceilSeconds(sec(1)))
        assertEquals(2, WorkoutEngine.ceilSeconds(sec(1) + 1))
    }
}

class WorkoutPlanTest {

    @Test
    fun uniformPlanBuildsRestTrainingPairs() {
        val plan = WorkoutPlan.uniform(rounds = 2, stations = 3, training = 30, rest = 10)

        assertEquals(2 * 3 * 2, plan.intervals.size)
        assertEquals(2, plan.totalRounds)
        assertEquals(6, plan.exerciseCount)
        assertEquals(6 * 40, plan.totalDuration)

        assertEquals(Interval(Interval.Kind.Rest, 10, 1, 1, 3), plan.intervals[0])
        assertEquals(Interval(Interval.Kind.Training, 30, 1, 1, 3), plan.intervals[1])
        assertEquals(Interval(Interval.Kind.Training, 30, 2, 3, 3), plan.intervals.last())
    }

    @Test
    fun uniformPlanStartsWithRestAndEndsWithTraining() {
        val plan = WorkoutPlan.uniform(rounds = 3, stations = 6, training = 30, rest = 18)
        assertEquals(Interval.Kind.Rest, plan.intervals.first().kind)
        assertEquals(Interval.Kind.Training, plan.intervals.last().kind)
    }
}
