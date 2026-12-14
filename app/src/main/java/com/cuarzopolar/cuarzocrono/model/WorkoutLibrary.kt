package com.cuarzopolar.cuarzocrono.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Normalizer

/**
 * The workouts, persisted as a versioned JSON file (same format as the iOS app). Every change is
 * written immediately.
 *
 * Invariants: exactly one Basic workout, always first and never deleted; at most [MAX_WORKOUTS]
 * workouts (Basic included); every workout within the [Workout] limits.
 */
class WorkoutLibrary(private val file: File) {

    private val state = MutableStateFlow<List<Workout>>(emptyList())

    /** The workouts, Basic first; observe [workoutsFlow] to follow changes. */
    val workouts: List<Workout> get() = state.value
    val workoutsFlow: StateFlow<List<Workout>> = state.asStateFlow()

    init {
        val (loaded, version) = load()
        val normalized = normalized(loaded)
        state.value = normalized
        if (normalized != loaded || version != FORMAT_VERSION) save()
    }

    val basic: Workout get() = workouts.first()

    val canCreate: Boolean get() = workouts.size < MAX_WORKOUTS

    fun workout(id: String): Workout? = workouts.firstOrNull { it.id == id }

    /** Creates an empty workout at the end of the list (null when the limit is reached). */
    fun create(): Workout? = add(Workout())

    /** Appends a regular (non-Basic) workout, within limits (null when the list is full). */
    fun add(workout: Workout): Workout? {
        if (!canCreate) return null
        val added = workout.limited().copy(isBasic = false)
        set(workouts + added)
        return added
    }

    /**
     * Replaces the stored workout with the same id. Unknown ids are ignored. Whether a workout is
     * the Basic one cannot change, and Basic has no stored name.
     */
    fun update(workout: Workout) {
        val index = workouts.indexOfFirst { it.id == workout.id }
        if (index < 0) return
        val isBasic = workouts[index].isBasic
        val updated = workout.limited().copy(isBasic = isBasic, name = if (isBasic) "" else workout.name)
        if (workouts[index] == updated) return
        set(workouts.toMutableList().also { it[index] = updated })
    }

    /** Deletes a workout. The Basic workout is never deleted. */
    fun delete(id: String) {
        val index = workouts.indexOfFirst { it.id == id }
        if (index < 0 || workouts[index].isBasic) return
        set(workouts.toMutableList().also { it.removeAt(index) })
    }

    /**
     * Inserts a copy right after the original, with the next free name ("<name> 2", "<name> 3"…).
     * A copy of Basic is a regular workout named after [basicName] ("Basic 2"…); a copy of an
     * unnamed workout is named after [defaultName]. Null when the list is full.
     */
    fun duplicate(id: String, basicName: String = "Basic", defaultName: String = "Workout"): Workout? {
        val index = workouts.indexOfFirst { it.id == id }
        if (!canCreate || index < 0) return null
        val original = workouts[index]
        val base = when {
            original.isBasic -> basicName
            original.name.isBlank() -> defaultName
            else -> original.name.trim()
        }
        val copy = original.copy(id = newId(), isBasic = false, name = nextFreeName(base))
        set(workouts.toMutableList().also { it.add(index + 1, copy) })
        return copy
    }

    /** Back to 3 rounds, 6 unnamed exercises, 45 s / 15 s; keeps its id and position. */
    fun resetBasic() {
        val reset = Workout.defaultBasic(id = basic.id)
        if (workouts[0] == reset) return
        set(workouts.toMutableList().also { it[0] = reset })
    }

    // region Names

    /** Whether a non-empty name is reserved (Basic) or used by another workout. */
    fun isNameTaken(name: String, excluding: String? = null): Boolean {
        val key = normalizedName(name)
        if (key.isEmpty()) return false
        if (RESERVED_NAMES.any { normalizedName(it) == key }) return true
        return workouts.any { it.id != excluding && normalizedName(it.name) == key }
    }

    /**
     * [base] if free; otherwise "<base> 2", "<base> 3"… A trailing number in [base] is replaced,
     * so the copy of "Legs 2" is "Legs 3".
     */
    fun nextFreeName(base: String): String {
        val trimmed = base.trim().split(Regex("\\s+")).joinToString(" ")
        if (!isNameTaken(trimmed)) return trimmed
        var stem = trimmed
        var number = 2
        val space = trimmed.lastIndexOf(' ')
        val trailing = if (space >= 0) trimmed.substring(space + 1).toIntOrNull() else null
        if (trailing != null && trailing >= 1) {
            stem = trimmed.substring(0, space)
            number = trailing + 1
        }
        while (isNameTaken("$stem $number")) number += 1
        return "$stem $number"
    }

    /** Every non-empty exercise name used in any workout (base and customized rounds), with repetitions. */
    val exerciseNames: List<String>
        get() = workouts.flatMap { workout ->
            (workout.baseSequence + workout.customRounds.values.flatten()).map { it.name.trim() }
        }.filter { it.isNotEmpty() }

    // endregion

    // region Persistence

    @Serializable
    private data class FileContents(val version: Int = FORMAT_VERSION, val workouts: List<Workout> = emptyList())

    private fun set(list: List<Workout>) {
        state.value = list
        save()
    }

    /** The stored workouts and the file's format version (current version when there is no file). */
    private fun load(): Pair<List<Workout>, Int> {
        if (!file.exists()) return emptyList<Workout>() to FORMAT_VERSION
        return try {
            val contents = JSON.decodeFromString(FileContents.serializer(), file.readText())
            // Written by a newer version: keep it aside instead of overwriting it.
            if (contents.version > FORMAT_VERSION) error("Format version ${contents.version} is newer")
            contents.workouts to contents.version
        } catch (e: Exception) {
            backUpUnreadableFile()
            emptyList<Workout>() to FORMAT_VERSION
        }
    }

    /** Keeps an unreadable file aside instead of overwriting it on the next save. */
    private fun backUpUnreadableFile() {
        val stamp = System.currentTimeMillis() / 1000
        file.renameTo(File(file.parentFile, "${file.nameWithoutExtension}-unreadable-$stamp.json"))
    }

    /** Writes a temporary file and renames it, so a crash never leaves a half-written file. */
    private fun save() {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(JSON.encodeToString(FileContents.serializer(), FileContents(FORMAT_VERSION, workouts)))
        if (!temporary.renameTo(file)) {
            file.delete()
            temporary.renameTo(file)
        }
    }

    // endregion

    companion object {
        /** v1: workouts only. v2: adds the Basic workout (`isBasic`) and the limits. */
        const val FORMAT_VERSION = 2
        const val MAX_WORKOUTS = 10
        /** Names reserved for the Basic workout in every supported language. */
        val RESERVED_NAMES = listOf("Basic", "Básico")

        /**
         * Missing keys fall back to defaults, unknown keys and enum values are ignored; values out
         * of range are clamped afterwards ([Workout.limited]).
         */
        internal val JSON = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
            encodeDefaults = true
            prettyPrint = true
        }

        /** Comparison key for workout names: case, accents and extra spaces are ignored. */
        fun normalizedName(name: String): String = fold(name.trim().split(Regex("\\s+")).joinToString(" "))

        /** Exactly one Basic first (the first one found, or a new one), limits applied. */
        private fun normalized(loaded: List<Workout>): List<Workout> {
            var basic: Workout? = null
            val regular = mutableListOf<Workout>()
            for (workout in loaded.map { it.limited() }) {
                if (workout.isBasic && basic == null) {
                    basic = workout.copy(name = "")
                } else {
                    regular += workout.copy(isBasic = false)
                }
            }
            return listOf(basic ?: Workout.defaultBasic()) + regular.take(MAX_WORKOUTS - 1)
        }
    }
}

/** Lowercase without accents (diacritics), for comparisons that ignore both. */
internal fun fold(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
