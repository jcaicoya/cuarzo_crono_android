package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.engine.WorkoutPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Editing operations on a workout (same behavior as the iOS editor). Screens only call these.
 * Changes stay in memory until the screen saves [workoutToSave]; [workoutFlow] publishes them.
 */
class WorkoutEditor(initial: Workout, val isNew: Boolean = false) {

    /** Which exercise list is being edited. */
    sealed interface Target {
        data object Base : Target
        data class Round(val number: Int) : Target
    }

    /** Why the workout cannot be saved as it is. */
    enum class SaveProblem {
        /** Another workout (or Basic) already has this name. */
        NameTaken,
        /** A new workout does not fit in the library. */
        LibraryFull,
    }

    /** The workout as it was when editing started. */
    val original: Workout = initial

    private val state = MutableStateFlow(initial)
    val workout: Workout get() = state.value
    val workoutFlow: StateFlow<Workout> = state.asStateFlow()

    val plan: WorkoutPlan get() = workout.plan()

    /** Ignores exercise ids: removing an exercise and adding it back is not a change. */
    val hasChanges: Boolean get() = workout.ignoringExerciseIds() != original.ignoringExerciseIds()

    /** A new workout can always be saved; an existing one only with changes. */
    val canSave: Boolean get() = isNew || hasChanges

    fun saveProblem(library: WorkoutLibrary): SaveProblem? = when {
        isNew && !library.canCreate -> SaveProblem.LibraryFull
        !workout.isBasic && library.isNameTaken(workout.name, excluding = workout.id) -> SaveProblem.NameTaken
        else -> null
    }

    /**
     * The workout as it will be saved: extra spaces removed from the name, and an empty name
     * replaced by the next free "<defaultName>", "<defaultName> 2"… (Basic keeps no name).
     */
    fun workoutToSave(library: WorkoutLibrary, defaultName: String): Workout {
        if (workout.isBasic) return workout
        val cleaned = workout.name.trim().split(Regex("\\s+")).joinToString(" ")
        return workout.copy(name = cleaned.ifEmpty { library.nextFreeName(defaultName) })
    }

    // region Workout fields

    /** Basic has a fixed, localized name. */
    fun setName(name: String) {
        if (workout.isBasic) return
        mutate { it.copy(name = name) }
    }

    fun setDefaultTraining(seconds: Int) = mutate { it.copy(defaultTraining = seconds.coerceIn(Workout.SECONDS_RANGE)) }

    fun setDefaultRest(seconds: Int) = mutate { it.copy(defaultRest = seconds.coerceIn(Workout.SECONDS_RANGE)) }

    /** Customized rounds that `setRounds(count)` would discard (ask before). */
    fun customRoundsLost(ifRoundsSetTo: Int): List<Int> = workout.customRounds.keys.filter { it > ifRoundsSetTo }.sorted()

    /** Changes the round count; customized rounds beyond the new count are discarded. */
    fun setRounds(count: Int) {
        val rounds = count.coerceIn(Workout.ROUNDS_RANGE)
        mutate { w -> w.copy(rounds = rounds, customRounds = w.customRounds.filterKeys { it <= rounds }) }
    }

    // endregion

    // region Simple level: rounds, number of exercises, default times

    val canAddRound: Boolean get() = workout.rounds < Workout.ROUNDS_RANGE.last
    val canRemoveRound: Boolean get() = workout.rounds > Workout.ROUNDS_RANGE.first

    /** Number of exercises of the base sequence (customized rounds keep their own). */
    val stations: Int get() = workout.baseSequence.size
    val canAddStation: Boolean get() = canAddExercise(Target.Base)
    val canRemoveStation: Boolean get() = stations > 1

    /** The last exercise of the base when it has a name (ask before removing it). */
    val lastStationIfNamed: Exercise? get() = workout.baseSequence.lastOrNull()?.takeIf { it.name.isNotBlank() }

    /** Appends an unnamed exercise that uses the default times. */
    fun addStation() {
        addExercise(Target.Base)
    }

    fun removeLastStation() {
        if (!canRemoveStation) return
        removeExercise(workout.baseSequence.last().id, Target.Base)
    }

    /** Exercises with their own times are not affected. */
    fun stepDefaultTraining(up: Boolean) = setDefaultTraining(stepped(workout.defaultTraining, up))

    fun stepDefaultRest(up: Boolean) = setDefaultRest(stepped(workout.defaultRest, up))

    // endregion

    // region Rounds

    /** Gives the round its own copy of the base sequence (with new ids). */
    fun customize(round: Int) {
        if (round !in 1..workout.rounds || workout.isCustom(round)) return
        mutate { w -> w.copy(customRounds = w.customRounds + (round to w.baseSequence.map { it.copy(id = newId()) })) }
    }

    /** Discards the round's own sequence; it goes back to following the base sequence. */
    fun resetToBase(round: Int) = mutate { w -> w.copy(customRounds = w.customRounds - round) }

    // endregion

    // region Exercises

    fun exercises(target: Target): List<Exercise> = when (target) {
        Target.Base -> workout.baseSequence
        is Target.Round -> workout.exercises(target.number)
    }

    /** The base is always editable; a round only once customized. */
    fun isEditable(target: Target): Boolean = when (target) {
        Target.Base -> true
        is Target.Round -> workout.isCustom(target.number)
    }

    fun exercise(id: String, target: Target): Exercise? = exercises(target).firstOrNull { it.id == id }

    /** Whether one more exercise fits in the target ([Workout.MAX_EXERCISES_PER_ROUND]). */
    fun canAddExercise(target: Target): Boolean =
        isEditable(target) && exercises(target).size < Workout.MAX_EXERCISES_PER_ROUND

    /** Whether the target is editable and already at [Workout.MAX_EXERCISES_PER_ROUND]. */
    fun isFull(target: Target): Boolean =
        isEditable(target) && exercises(target).size >= Workout.MAX_EXERCISES_PER_ROUND

    /** Appends an unnamed exercise and returns its id (null if the target is not editable or full). */
    fun addExercise(target: Target): String? {
        if (!canAddExercise(target)) return null
        val exercise = Exercise()
        modifySequence(target) { it + exercise }
        return exercise.id
    }

    fun updateExercise(exercise: Exercise, target: Target) {
        val sanitized = exercise.limited()
        modifySequence(target) { list -> list.map { if (it.id == exercise.id) sanitized else it } }
    }

    fun removeExercise(id: String, target: Target) = modifySequence(target) { list -> list.filter { it.id != id } }

    /** Whether the exercise can move [offset] places (−1 up, +1 down) within its list. */
    fun canMove(id: String, target: Target, offset: Int): Boolean {
        if (!isEditable(target)) return false
        val index = exercises(target).indexOfFirst { it.id == id }
        return index >= 0 && (index + offset) in exercises(target).indices
    }

    /** Moves the exercise [offset] places (−1 up, +1 down) within its list. */
    fun move(id: String, target: Target, offset: Int) {
        if (!canMove(id, target, offset)) return
        modifySequence(target) { list ->
            val index = list.indexOfFirst { it.id == id }
            list.toMutableList().apply { add(index + offset, removeAt(index)) }
        }
    }

    // endregion

    private fun modifySequence(target: Target, change: (List<Exercise>) -> List<Exercise>) = mutate { w ->
        when (target) {
            Target.Base -> w.copy(baseSequence = change(w.baseSequence))
            is Target.Round -> {
                val list = w.customRounds[target.number] ?: return@mutate w
                w.copy(customRounds = w.customRounds + (target.number to change(list)))
            }
        }
    }

    private fun mutate(change: (Workout) -> Workout) {
        val updated = change(workout)
        if (updated != workout) state.value = updated
    }

    companion object {
        /** Default times move to the previous / next multiple of this step. */
        const val TIME_STEP = 5

        /** Next / previous multiple of [TIME_STEP], within 1 s … 10 min (18 → 20 / 15; 5 → 1; 1 → 5). */
        fun stepped(seconds: Int, up: Boolean): Int {
            val next = if (up) (seconds / TIME_STEP + 1) * TIME_STEP else ((seconds - 1) / TIME_STEP) * TIME_STEP
            return next.coerceIn(Workout.SECONDS_RANGE)
        }
    }
}

/** The same workout with every exercise id blanked, to compare content only. */
fun Workout.ignoringExerciseIds(): Workout {
    fun strip(list: List<Exercise>) = list.map { it.copy(id = "") }
    return copy(baseSequence = strip(baseSequence), customRounds = customRounds.mapValues { (_, list) -> strip(list) })
}
