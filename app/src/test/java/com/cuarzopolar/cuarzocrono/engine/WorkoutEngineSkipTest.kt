package com.cuarzopolar.cuarzocrono.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Skip forward/back, adjusting the remaining time (ring), total remaining time and progress.
 * Plan used by most tests (1 round, 2 stations, rest 4 s, training 5 s):
 * index 0 REST 4 · 1 TRAINING 5 · 2 REST 4 · 3 TRAINING 5 → total 18 s
 */
class WorkoutEngineSkipTest {

    private val cues = mutableListOf<Cue>()

    private fun makeEngine(): WorkoutEngine =
        WorkoutEngine(WorkoutPlan.uniform(rounds = 1, stations = 2, training = 5, rest = 4)).also {
            it.onCue = { cue -> cues += cue }
        }

    // region Skip forward

    @Test
    fun skipForwardGoesToStartOfNextIntervalAndStaysPaused() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.pause(T0 + ms(1_500))

        engine.skipForward(T0 + sec(2))

        assertEquals(1, engine.index)
        assertEquals(Phase.Training, engine.phase)
        assertEquals(5, engine.remainingSeconds)
        assertFalse(engine.isRunning)
        assertTrue(cues.isEmpty())

        // On resume, the full 5 s of the new interval are counted.
        val t1 = T0 + sec(100)
        engine.resume(t1)
        engine.tick(t1 + ms(4_900))
        assertEquals(Phase.Training, engine.phase)
        engine.tick(t1 + sec(5))
        assertEquals(Phase.Rest, engine.phase)
        assertEquals(2, engine.station)
    }

    @Test
    fun skipForwardWhileRunningRestartsTheDeadline() {
        val engine = makeEngine()
        engine.resume(T0)

        engine.skipForward(T0 + sec(1))
        assertTrue(engine.isRunning)
        assertEquals(Phase.Training, engine.phase)

        engine.tick(T0 + ms(5_900))
        assertEquals(Phase.Training, engine.phase)
        assertEquals(1, engine.remainingSeconds)

        engine.tick(T0 + sec(6))
        assertEquals(Phase.Rest, engine.phase)
    }

    @Test
    fun skipForwardOnLastIntervalDoesNothing() {
        val engine = makeEngine()
        repeat(3) { engine.skipForward(T0) }
        assertEquals(3, engine.index)
        assertFalse(engine.canSkipForward)

        engine.skipForward(T0)

        assertEquals(3, engine.index)
        assertEquals(Phase.Training, engine.phase)
        assertEquals(5, engine.remainingSeconds)
        assertTrue(cues.isEmpty())
    }

    // endregion

    // region Skip backward

    @Test
    fun skipBackwardRestartsCurrentIntervalWhenTimeHasElapsed() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.tick(T0 + sec(4))               // training starts (index 1)
        engine.pause(T0 + sec(4) + ms(500))    // only 0.5 s elapsed
        val cuesBefore = cues.size

        engine.skipBackward(T0 + sec(10))

        assertEquals(1, engine.index)
        assertEquals(5, engine.remainingSeconds)
        assertTrue(engine.isAtPhaseStart(T0 + sec(10)))
        assertFalse(engine.isRunning)
        assertEquals(cuesBefore, cues.size)
    }

    @Test
    fun skipBackwardAtStartGoesToStartOfPreviousInterval() {
        val engine = makeEngine()
        engine.skipForward(T0) // index 1, at its start
        engine.skipForward(T0) // index 2, at its start

        engine.skipBackward(T0)
        assertEquals(1, engine.index)
        assertEquals(5, engine.remainingSeconds)

        engine.skipBackward(T0)
        assertEquals(0, engine.index)
        assertEquals(4, engine.remainingSeconds)
    }

    @Test
    fun skipBackwardAtStartOfWorkoutDoesNothing() {
        val engine = makeEngine()
        assertFalse(engine.canSkipBackward)
        engine.skipBackward(T0)
        assertEquals(0, engine.index)
        assertEquals(4, engine.remainingSeconds)
    }

    @Test
    fun skipBackwardOnFirstIntervalWithElapsedTimeRestartsIt() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.tick(T0 + sec(1))
        assertFalse(engine.isAtPhaseStart(T0 + sec(1)))

        engine.skipBackward(T0 + sec(1))

        assertEquals(0, engine.index)
        assertEquals(4, engine.remainingSeconds)
        assertTrue(engine.isRunning)
    }

    @Test
    fun skipBackwardWhileRunningRestartsTheDeadline() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.tick(T0 + sec(4)) // training (index 1) until T0 + 9
        engine.tick(T0 + sec(7))

        engine.skipBackward(T0 + sec(7)) // training again, until T0 + 12

        engine.tick(T0 + ms(11_900))
        assertEquals(Phase.Training, engine.phase)
        engine.tick(T0 + sec(12))
        assertEquals(Phase.Rest, engine.phase)
    }

    // endregion

    // region Ring

    @Test
    fun setRemainingWhilePausedIsUsedOnResume() {
        val engine = makeEngine()
        engine.skipForward(T0) // training 5 s, paused

        engine.setRemaining(2, T0)
        assertEquals(2, engine.remainingSeconds)
        assertFalse(engine.isAtPhaseStart(T0))
        assertTrue(cues.isEmpty())

        val t1 = T0 + sec(50)
        engine.resume(t1)
        engine.tick(t1 + ms(1_900))
        assertEquals(Phase.Training, engine.phase)
        engine.tick(t1 + sec(2))
        assertEquals(Phase.Rest, engine.phase)
    }

    @Test
    fun setRemainingIsLimitedToOneSecondAndPhaseDuration() {
        val engine = makeEngine() // rest 4 s
        engine.setRemaining(0, T0)
        assertEquals(1, engine.remainingSeconds)
        engine.setRemaining(99, T0)
        assertEquals(4, engine.remainingSeconds)
        assertTrue(engine.isAtPhaseStart(T0))
    }

    @Test
    fun setRemainingWhileRunningMovesTheDeadline() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.setRemaining(1, T0 + ms(200))

        engine.tick(T0 + ms(1_100))
        assertEquals(Phase.Rest, engine.phase)
        engine.tick(T0 + ms(1_200))
        assertEquals(Phase.Training, engine.phase)
    }

    @Test
    fun phaseFractionFollowsRemainingTime() {
        val engine = makeEngine() // rest 4 s
        assertEquals(4, engine.phaseDuration)
        assertEquals(1.0, engine.phaseRemainingFraction, 0.0)
        engine.setRemaining(1, T0)
        assertEquals(0.25, engine.phaseRemainingFraction, 0.0)
    }

    // endregion

    @Test
    fun controlsAreIgnoredOnceFinished() {
        val engine = makeEngine()
        engine.resume(T0)
        engine.tick(T0 + sec(18))
        assertEquals(Phase.Finished, engine.phase)
        assertFalse(engine.canSkipForward)
        assertFalse(engine.canSkipBackward)

        engine.skipForward(T0 + sec(19))
        engine.skipBackward(T0 + sec(19))
        engine.setRemaining(3, T0 + sec(19))
        assertEquals(Phase.Finished, engine.phase)
        assertEquals(0, engine.remainingSeconds)
    }

    // region Totals

    @Test
    fun totalRemainingAndProgress() {
        val engine = makeEngine()
        assertEquals(18, engine.totalRemainingSeconds)
        assertEquals(0.0, engine.progress, 0.0)

        engine.resume(T0)
        engine.tick(T0 + ms(4_500)) // index 1, shows 5 → 5 + 4 + 5
        assertEquals(14, engine.totalRemainingSeconds)
        assertTrue(abs(engine.progress - (1 - 14.0 / 18.0)) < 1e-9)

        engine.tick(T0 + sec(18))
        assertEquals(Phase.Finished, engine.phase)
        assertEquals(0, engine.totalRemainingSeconds)
        assertEquals(1.0, engine.progress, 0.0)
    }

    @Test
    fun totalsFollowSkipsAndRing() {
        val engine = makeEngine()
        engine.skipForward(T0)
        assertEquals(14, engine.totalRemainingSeconds)
        engine.skipForward(T0)
        assertEquals(9, engine.totalRemainingSeconds)
        engine.setRemaining(1, T0)
        assertEquals(6, engine.totalRemainingSeconds)
    }

    @Test
    fun emptyPlanHasNoRemainingTimeAndFullProgress() {
        val engine = WorkoutEngine(WorkoutPlan(emptyList(), totalRounds = 1))
        assertEquals(0, engine.totalRemainingSeconds)
        assertEquals(1.0, engine.progress, 0.0)
        assertFalse(engine.canSkipForward)
        assertFalse(engine.canSkipBackward)
        engine.skipForward(T0)
        engine.skipBackward(T0)
        assertEquals(Phase.Finished, engine.phase)
    }

    // endregion
}
