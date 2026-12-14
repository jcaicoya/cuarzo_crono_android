package com.cuarzopolar.cuarzocrono.model

import java.util.Locale

object ClockFormat {
    /** Countdown: "45" below one minute, "1:30" from 60 seconds on. */
    fun string(seconds: Int): String =
        if (seconds < 60) "$seconds" else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

    /** Duration label: "45 s" below one minute, "1:30" from 60 seconds on. */
    fun duration(seconds: Int): String = if (seconds < 60) "$seconds s" else string(seconds)
}

/** Minutes + seconds editing for durations limited to [Workout.SECONDS_RANGE]. */
object DurationParts {
    fun split(seconds: Int): Pair<Int, Int> = (seconds / 60) to (seconds % 60)

    fun combine(minutes: Int, seconds: Int): Int = (minutes * 60 + seconds).coerceIn(Workout.SECONDS_RANGE)
}

object NameSuggestions {
    /**
     * Names from [candidates] that contain [text] (case and accent insensitive), most used first.
     * An empty [text] returns the most used names. The exact current text is never suggested.
     */
    fun suggest(text: String, candidates: List<String>, limit: Int = 5): List<String> {
        val query = fold(text.trim())

        // Group spellings that only differ in case/accents; keep the first spelling seen.
        data class Group(val name: String, var count: Int)
        val groups = linkedMapOf<String, Group>()
        for (candidate in candidates) {
            val name = candidate.trim()
            if (name.isEmpty()) continue
            groups.getOrPut(fold(name)) { Group(name, 0) }.count += 1
        }

        return groups
            .filter { (key, _) -> key != query && (query.isEmpty() || key.contains(query)) }
            .values
            .sortedWith(compareByDescending<Group> { it.count }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .take(limit)
            .map { it.name }
    }
}
