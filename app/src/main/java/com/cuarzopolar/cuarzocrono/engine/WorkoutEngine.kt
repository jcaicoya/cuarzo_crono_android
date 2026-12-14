package com.cuarzopolar.cuarzocrono.engine

enum class Phase { Rest, Training, Finished }

/** Sound events emitted by the engine. */
enum class Cue {
    /** Each of the last `readySeconds` seconds of an interval. */
    Countdown,
    TrainingStart,
    RestStart,
    Finish,
}

/**
 * Runs a [WorkoutPlan] interval by interval; the last seconds of each rest are shown as READY.
 *
 * Time is tracked against a monotonic deadline in nanoseconds, so the countdown does not drift and
 * pausing keeps the sub-second remainder. The core operations take the current instant (`now`,
 * nanoseconds of a monotonic clock) explicitly, so tests drive the engine without waiting; the
 * overloads without `now` read [clock]. Plain Kotlin: the screen polls [tick] and reads the state.
 */
class WorkoutEngine(
    val plan: WorkoutPlan,
    readySeconds: Int = 3,
    private val clock: () -> Long = System::nanoTime,
) {
    val readySeconds: Int = maxOf(1, readySeconds)

    /** Index of the current interval; equals the number of intervals once finished. */
    var index: Int = 0
        private set

    /** Whole seconds shown on screen (remaining time rounded up). */
    var remainingSeconds: Int = plan.intervals.firstOrNull()?.duration ?: 0
        private set

    var isRunning: Boolean = false
        private set

    var onCue: ((Cue) -> Unit)? = null

    private var phaseEnd: Long? = null
    private var pausedRemaining: Long = remainingSeconds * NANOS_PER_SECOND

    /** `durationAfter[i]` = sum of the durations of the intervals after `i`. */
    private val durationAfter: IntArray = IntArray(plan.intervals.size).also { after ->
        var sum = 0
        for (i in plan.intervals.indices.reversed()) {
            after[i] = sum
            sum += plan.intervals[i].duration
        }
    }

    val phase: Phase
        get() = when {
            index >= plan.intervals.size -> Phase.Finished
            plan.intervals[index].kind == Interval.Kind.Training -> Phase.Training
            else -> Phase.Rest
        }

    /** Current interval, or the last one once finished. Null only for an empty plan. */
    val current: Interval?
        get() = if (plan.isEmpty) null else plan.intervals[minOf(index, plan.intervals.size - 1)]

    val round: Int get() = current?.round ?: 0
    val station: Int get() = current?.station ?: 0
    val stationsInRound: Int get() = current?.stationsInRound ?: 0
    val totalRounds: Int get() = plan.totalRounds

    /** Exercise of the current station (during a rest: the one coming next). */
    val exerciseName: String? get() = current?.exerciseName

    /** Last `readySeconds` of a rest (limited to the rest duration). */
    val isReady: Boolean get() = phase == Phase.Rest && remainingSeconds in 1..readySeconds

    /** Seconds left in the whole workout: current interval plus all the following ones. */
    val totalRemainingSeconds: Int
        get() = if (index >= plan.intervals.size) 0 else remainingSeconds + durationAfter[index]

    /** Whole-workout progress, 0 … 1. */
    val progress: Double
        get() {
            val total = plan.totalDuration
            return if (total > 0) 1 - totalRemainingSeconds.toDouble() / total else 1.0
        }

    /** Duration in seconds of the current interval (0 once finished). */
    val phaseDuration: Int get() = if (phase == Phase.Finished) 0 else plan.intervals[index].duration

    /** Fraction of the current interval still to go, 1 … 0 (for the ring). */
    val phaseRemainingFraction: Double
        get() = if (phaseDuration > 0) remainingSeconds.toDouble() / phaseDuration else 0.0

    /** ⏭ is possible unless this is the last interval (it never finishes the workout). */
    val canSkipForward: Boolean get() = phase != Phase.Finished && index < plan.intervals.size - 1

    /** ⏮ is possible unless we are at the very start of the workout. */
    val canSkipBackward: Boolean
        get() = phase != Phase.Finished && (index > 0 || !isAtPhaseStart(clock()))

    // region Real-time control

    fun togglePause() = if (isRunning) pause() else resume()
    fun pause() = pause(clock())
    fun resume() = resume(clock())
    fun tick() = tick(clock())
    fun skipForward() = skipForward(clock())
    fun skipBackward() = skipBackward(clock())
    fun setRemaining(seconds: Int) = setRemaining(seconds, clock())

    // endregion

    // region Clock-injected core

    fun resume(now: Long) {
        if (isRunning || phase == Phase.Finished) return
        phaseEnd = now + pausedRemaining
        isRunning = true
    }

    fun pause(now: Long) {
        val end = phaseEnd
        if (!isRunning || end == null) return
        pausedRemaining = end - now
        phaseEnd = null
        isRunning = false
    }

    fun tick(now: Long) {
        if (!isRunning) return
        var end: Long = phaseEnd ?: return

        // Loops for the (unlikely) case of crossing more than one interval boundary in one tick.
        while (true) {
            val display = ceilSeconds(end - now)
            if (display > 0) {
                if (display != remainingSeconds) {
                    if (display <= readySeconds) onCue?.invoke(Cue.Countdown)
                    remainingSeconds = display
                }
                return
            }

            index += 1
            if (index >= plan.intervals.size) {
                onCue?.invoke(Cue.Finish)
                finish()
                return
            }

            val next = plan.intervals[index]
            onCue?.invoke(if (next.kind == Interval.Kind.Training) Cue.TrainingStart else Cue.RestStart)
            end += next.duration * NANOS_PER_SECOND
            phaseEnd = end
            remainingSeconds = next.duration
        }
    }

    /**
     * Jumps to the start of the next interval. On the last interval it does nothing: ending the
     * workout is only done with End workout. Keeps the running/paused state, silent.
     */
    fun skipForward(now: Long) {
        if (!canSkipForward) return
        jump(index + 1, now)
    }

    /**
     * If some time of the current interval has elapsed, goes back to its start (full time left);
     * if it is already at its start, goes to the start of the previous interval. At the start of
     * the workout it does nothing. Keeps the running/paused state, silent.
     */
    fun skipBackward(now: Long) {
        if (phase == Phase.Finished) return
        if (isAtPhaseStart(now)) {
            if (index == 0) return
            jump(index - 1, now)
        } else {
            jump(index, now)
        }
    }

    /** Sets the time left in the current interval (turning the ring), limited to 1 s … its duration. */
    fun setRemaining(seconds: Int, now: Long) {
        if (phase == Phase.Finished) return
        val value = seconds.coerceIn(1, phaseDuration)
        remainingSeconds = value
        pausedRemaining = value * NANOS_PER_SECOND
        if (isRunning) phaseEnd = now + pausedRemaining
    }

    /** True when no time of the current interval has elapsed. */
    fun isAtPhaseStart(now: Long): Boolean {
        if (phase == Phase.Finished) return false
        val remaining = if (isRunning) (phaseEnd ?: now) - now else pausedRemaining
        return remaining >= phaseDuration * NANOS_PER_SECOND
    }

    // endregion

    private fun jump(newIndex: Int, now: Long) {
        index = newIndex
        if (newIndex >= plan.intervals.size) {
            finish()
            return
        }
        val duration = plan.intervals[newIndex].duration
        remainingSeconds = duration
        pausedRemaining = duration * NANOS_PER_SECOND
        if (isRunning) phaseEnd = now + pausedRemaining
    }

    private fun finish() {
        index = plan.intervals.size
        remainingSeconds = 0
        phaseEnd = null
        isRunning = false
    }

    companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L

        /** Remaining time rounded up to whole seconds (0 or less → 0). */
        fun ceilSeconds(nanos: Long): Int =
            if (nanos <= 0) 0 else ((nanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND).toInt()
    }
}
