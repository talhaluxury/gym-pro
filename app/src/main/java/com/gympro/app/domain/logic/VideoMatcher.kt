package com.gympro.app.domain.logic

/** What the matcher needs to know about a library exercise. */
data class MatchCandidate(val slug: String, val name: String, val nameUr: String?, val groupKey: String)

/**
 * Maps a video entry that names an exercise (instead of giving its slug) to ONE library exercise.
 * It only answers when the match is exact after normalisation and unambiguous. It never guesses, so a video can never end up
 * on the wrong exercise (a bicep curl video on a hammer curl, for example). Unmatched entries are simply not imported.
 */
object VideoMatcher {
    private val ALIASES: Map<String, String> = mapOf(
        "bicep curl" to "dumbbell-curl", "biceps curl" to "dumbbell-curl", "dumbbell bicep curl" to "dumbbell-curl",
        "dumbbell biceps curl" to "dumbbell-curl", "barbell bicep curl" to "barbell-curl", "barbell biceps curl" to "barbell-curl",
        "flat bench press" to "bench-press", "barbell bench press" to "bench-press",
        "overhead press" to "shoulder-press", "dumbbell shoulder press" to "shoulder-press", "dumbbell overhead press" to "shoulder-press",
        "barbell back squat" to "squat", "back squat" to "squat", "pull up" to "pull-ups", "pullup" to "pull-ups",
        "push up" to "push-ups", "pushup" to "push-ups", "tricep pushdown" to "triceps-pushdown", "triceps pressdown" to "triceps-pushdown",
        "rdl" to "romanian-deadlift", "lat pull down" to "lat-pulldown", "calf raise" to "calf-raises"
    )

    fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")

    /**
     * Resolves [exerciseName] (optionally narrowed by [groupKey], a MuscleGroup key) to a library slug, or null.
     * Order: exact normalised English name, exact Urdu name, then a small reviewed alias table.
     */
    fun resolve(exerciseName: String, groupKey: String?, candidates: List<MatchCandidate>): String? {
        val wanted = normalize(exerciseName)
        if (wanted.isEmpty()) return null
        val pool = if (groupKey.isNullOrBlank()) candidates else candidates.filter { it.groupKey == groupKey }
        fun unique(list: List<MatchCandidate>) = list.map { it.slug }.distinct().singleOrNull()

        unique(pool.filter { normalize(it.name) == wanted })?.let { return it }
        unique(pool.filter { it.nameUr != null && normalize(it.nameUr) == wanted })?.let { return it }
        val aliased = ALIASES[wanted] ?: return null
        return pool.firstOrNull { it.slug == aliased }?.slug
    }
}
