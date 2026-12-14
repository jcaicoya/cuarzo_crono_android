package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.engine.Interval
import com.cuarzopolar.cuarzocrono.engine.WorkoutPlan
import kotlinx.serialization.Serializable
import java.util.UUID

/** One exercise (station) of a workout. */
@Serializable
data class Exercise(
    val id: String = newId(),
    val name: String = "",
    /** Own exercise time in seconds; null uses the workout default. */
    val training: Int? = null,
    /** Own rest time (the rest before this exercise) in seconds; null uses the workout default. */
    val rest: Int? = null,
) {
    /** Own times forced into [Workout.SECONDS_RANGE]. */
    fun limited(): Exercise = copy(
        training = training?.coerceIn(Workout.SECONDS_RANGE),
        rest = rest?.coerceIn(Workout.SECONDS_RANGE),
    )
}

/**
 * A workout. Every round repeats [baseSequence] unless it has its own entry in [customRounds].
 * The library always holds exactly one "Basic" workout ([isBasic]), first. Same fields and JSON
 * names as the iOS app.
 */
@Serializable
data class Workout(
    val id: String = newId(),
    val name: String = "",
    val defaultTraining: Int = 30,
    val defaultRest: Int = 18,
    val rounds: Int = 3,
    val baseSequence: List<Exercise> = emptyList(),
    /** Customized rounds (1-based round number → its own sequence). */
    val customRounds: Map<Int, List<Exercise>> = emptyMap(),
    /** The built-in "Basic" workout: shown with a localized name, never deleted. */
    val isBasic: Boolean = false,
) {
    /**
     * Rounds, times and exercises per round forced into the limits; customized rounds beyond the
     * round count dropped.
     */
    fun limited(): Workout {
        val rounds = rounds.coerceIn(ROUNDS_RANGE)
        return copy(
            defaultTraining = defaultTraining.coerceIn(SECONDS_RANGE),
            defaultRest = defaultRest.coerceIn(SECONDS_RANGE),
            rounds = rounds,
            baseSequence = baseSequence.take(MAX_EXERCISES_PER_ROUND).map { it.limited() },
            customRounds = customRounds
                .filterKeys { it in 1..rounds }
                .mapValues { (_, list) -> list.take(MAX_EXERCISES_PER_ROUND).map { it.limited() } },
        )
    }

    fun exercises(inRound: Int): List<Exercise> = customRounds[inRound] ?: baseSequence

    fun isCustom(round: Int): Boolean = round in customRounds

    /** Each exercise is preceded by its rest. */
    fun plan(): WorkoutPlan {
        val intervals = buildList {
            for (round in 1..maxOf(1, rounds)) {
                val sequence = exercises(round)
                sequence.forEachIndexed { offset, exercise ->
                    val label = exercise.name.trim().ifEmpty { null }
                    add(Interval(Interval.Kind.Rest, exercise.rest ?: defaultRest, round, offset + 1,
                                 sequence.size, label))
                    add(Interval(Interval.Kind.Training, exercise.training ?: defaultTraining, round,
                                 offset + 1, sequence.size, label))
                }
            }
        }
        return WorkoutPlan(intervals, rounds)
    }

    /**
     * Whether it uses anything beyond the simple level: named exercises, own times or customized
     * rounds (the editor then shows "Customize exercises" expanded).
     */
    val hasCustomization: Boolean
        get() = customRounds.isNotEmpty() || baseSequence.any {
            it.name.isNotBlank() || it.training != null || it.rest != null
        }

    companion object {
        val ROUNDS_RANGE = 1..10
        const val MAX_EXERCISES_PER_ROUND = 20
        /** Every duration: 1 s … 10 min. */
        val SECONDS_RANGE = 1..600

        /** "Reset Basic" values: 3 rounds, 6 unnamed exercises, 45 s / 15 s. */
        fun defaultBasic(id: String = newId()) = Workout(
            id = id, defaultTraining = 45, defaultRest = 15, rounds = 3,
            baseSequence = List(6) { Exercise() }, isBasic = true,
        )
    }
}

internal fun newId(): String = UUID.randomUUID().toString().uppercase()
