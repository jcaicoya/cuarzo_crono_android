package com.cuarzopolar.cuarzocrono.engine

/** One timed segment of a workout. */
data class Interval(
    val kind: Kind,
    /** Seconds. */
    val duration: Int,
    /** 1-based. */
    val round: Int,
    /** 1-based position within the round. */
    val station: Int,
    val stationsInRound: Int,
    /** Exercise done at this station. For a rest, the exercise coming next. Null when unnamed. */
    val exerciseName: String? = null,
) {
    enum class Kind { Rest, Training }
}

/**
 * Flat list of intervals the engine runs. Every saved workout (Basic included) builds one, so all
 * workouts share the same engine and workout screen.
 */
data class WorkoutPlan(val intervals: List<Interval>, val totalRounds: Int) {
    val totalDuration: Int get() = intervals.sumOf { it.duration }
    val exerciseCount: Int get() = intervals.count { it.kind == Interval.Kind.Training }
    val isEmpty: Boolean get() = intervals.isEmpty()

    companion object {
        /** Every station is REST then TRAINING, with the same times everywhere and no names. */
        fun uniform(rounds: Int, stations: Int, training: Int, rest: Int): WorkoutPlan {
            val intervals = buildList {
                for (round in 1..maxOf(1, rounds)) {
                    for (station in 1..maxOf(1, stations)) {
                        add(Interval(Interval.Kind.Rest, rest, round, station, stations))
                        add(Interval(Interval.Kind.Training, training, round, station, stations))
                    }
                }
            }
            return WorkoutPlan(intervals, rounds)
        }
    }
}
