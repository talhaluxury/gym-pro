package com.gympro.app.domain.logic

enum class BodySide { FRONT, BACK }

/**
 * A muscle region of the anatomy illustration. Names are bilingual and always available offline.
 * [groupKey] is the matching exercise-library group (MuscleGroup.key) and is used to colour and group results.
 */
enum class BodyMuscle(
    val nameEn: String,
    val nameUr: String,
    val groupKey: String,
    val onFront: Boolean,
    val onBack: Boolean
) {
    CHEST("Chest", "سینہ", "CHEST", true, false),
    FRONT_DELTS("Front Deltoid", "کندھے کا اگلا حصہ", "SHOULDERS", true, false),
    SIDE_DELTS("Side Deltoid", "کندھے کا بیرونی حصہ", "SHOULDERS", true, true),
    REAR_DELTS("Rear Deltoid", "کندھے کا پچھلا حصہ", "SHOULDERS", false, true),
    BICEPS("Biceps", "بائسیپس (بازو کا اگلا پٹھا)", "BICEPS", true, false),
    TRICEPS("Triceps", "ٹرائسیپس (بازو کا پچھلا پٹھا)", "TRICEPS", false, true),
    FOREARMS("Forearms", "کلائی اور پیش بازو", "FOREARMS", true, true),
    ABS("Abs", "پیٹ کے پٹھے", "ABS", true, false),
    OBLIQUES("Obliques", "پہلو کے پٹھے", "ABS", true, false),
    TRAPS("Traps", "ٹریپیزیئس (گردن اور اوپری کمر)", "BACK", false, true),
    LATS("Lats", "لیٹس (کمر کے چوڑے پٹھے)", "BACK", false, true),
    LOWER_BACK("Lower Back", "کمر کا نچلا حصہ", "BACK", false, true),
    QUADS("Quadriceps", "کواڈریسیپس (ران کے اگلے پٹھے)", "LEGS", true, false),
    HAMSTRINGS("Hamstrings", "ہیمسٹرنگز (ران کے پچھلے پٹھے)", "LEGS", false, true),
    GLUTES("Glutes", "کولہوں کے پٹھے", "LEGS", false, true),
    CALVES("Calves", "پنڈلی کے پٹھے", "LEGS", true, true);

    fun isOn(side: BodySide) = if (side == BodySide.FRONT) onFront else onBack
    /** Urdu name without the bracketed explanation, for compact chips. */
    val shortUr: String get() = nameUr.substringBefore(" (")
    /** "Chest · سینہ" - both languages are always shown for muscle names. */
    val bilingual: String get() = "$nameEn · $nameUr"
}

/** Which muscles an exercise trains. [secondary] never repeats a muscle that is already primary. */
data class MuscleInvolvement(val primary: Set<BodyMuscle>, val secondary: Set<BodyMuscle>) {
    val all: Set<BodyMuscle> get() = primary + secondary
    fun isEmpty() = primary.isEmpty() && secondary.isEmpty()
    fun involves(m: BodyMuscle) = m in primary || m in secondary

    /** The view that shows most of the primary work: back if more primary muscles are back-only than front-only. */
    fun preferredSide(): BodySide {
        val backOnly = primary.count { it.onBack && !it.onFront }
        val frontOnly = primary.count { it.onFront && !it.onBack }
        return if (backOnly > frontOnly) BodySide.BACK else BodySide.FRONT
    }
}

object MuscleAnatomy {
    private val ALL_DELTS = setOf(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS, BodyMuscle.REAR_DELTS)
    private val ALL_LEGS = setOf(BodyMuscle.QUADS, BodyMuscle.HAMSTRINGS, BodyMuscle.GLUTES, BodyMuscle.CALVES)

    /** Group-level default (used for custom exercises and anything without a more precise entry). */
    private val GROUP_DEFAULT: Map<String, Set<BodyMuscle>> = mapOf(
        "CHEST" to setOf(BodyMuscle.CHEST),
        "BACK" to setOf(BodyMuscle.LATS),
        "SHOULDERS" to setOf(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS),
        "BICEPS" to setOf(BodyMuscle.BICEPS),
        "TRICEPS" to setOf(BodyMuscle.TRICEPS),
        "FOREARMS" to setOf(BodyMuscle.FOREARMS),
        "LEGS" to setOf(BodyMuscle.QUADS, BodyMuscle.GLUTES),
        "ABS" to setOf(BodyMuscle.ABS),
        "CARDIO" to setOf(BodyMuscle.QUADS, BodyMuscle.HAMSTRINGS, BodyMuscle.GLUTES, BodyMuscle.CALVES),
        "FULL_BODY" to setOf(BodyMuscle.QUADS, BodyMuscle.GLUTES, BodyMuscle.CHEST, BodyMuscle.LATS)
    )

    private fun s(vararg m: BodyMuscle) = m.toSet()

    /** Exercise-specific primary muscles where the group default is too coarse (back, legs, shoulders, abs, cardio, full body). */
    private val PRIMARY_BY_SLUG: Map<String, Set<BodyMuscle>> = mapOf(
        // back
        "lat-pulldown" to s(BodyMuscle.LATS), "close-grip-lat-pulldown" to s(BodyMuscle.LATS),
        "seated-cable-row" to s(BodyMuscle.LATS, BodyMuscle.TRAPS), "barbell-row" to s(BodyMuscle.LATS, BodyMuscle.TRAPS),
        "dumbbell-row" to s(BodyMuscle.LATS), "pull-ups" to s(BodyMuscle.LATS), "chin-ups" to s(BodyMuscle.LATS),
        "t-bar-row" to s(BodyMuscle.LATS, BodyMuscle.TRAPS), "chest-supported-row" to s(BodyMuscle.LATS, BodyMuscle.TRAPS),
        "straight-arm-pulldown" to s(BodyMuscle.LATS), "inverted-row" to s(BodyMuscle.LATS, BodyMuscle.TRAPS),
        "back-extension" to s(BodyMuscle.LOWER_BACK),
        "deadlift" to s(BodyMuscle.LOWER_BACK, BodyMuscle.GLUTES, BodyMuscle.HAMSTRINGS),
        // shoulders
        "shoulder-press" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS), "lateral-raise" to s(BodyMuscle.SIDE_DELTS),
        "front-raise" to s(BodyMuscle.FRONT_DELTS), "rear-delt-fly" to s(BodyMuscle.REAR_DELTS), "dumbbell-shrug" to s(BodyMuscle.TRAPS),
        "barbell-overhead-press" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS), "arnold-press" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS),
        "machine-shoulder-press" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS), "face-pull" to s(BodyMuscle.REAR_DELTS),
        "cable-lateral-raise" to s(BodyMuscle.SIDE_DELTS), "upright-row" to s(BodyMuscle.SIDE_DELTS, BodyMuscle.TRAPS),
        "pike-push-ups" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS),
        // legs
        "squat" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES), "goblet-squat" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES),
        "leg-press" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES), "leg-extension" to s(BodyMuscle.QUADS),
        "leg-curl" to s(BodyMuscle.HAMSTRINGS), "lunges" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES), "calf-raises" to s(BodyMuscle.CALVES),
        "romanian-deadlift" to s(BodyMuscle.HAMSTRINGS, BodyMuscle.GLUTES),
        "bodyweight-squat" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES), "front-squat" to s(BodyMuscle.QUADS),
        "hack-squat" to s(BodyMuscle.QUADS), "bulgarian-split-squat" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES),
        "step-ups" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES), "hip-thrust" to s(BodyMuscle.GLUTES), "glute-bridge" to s(BodyMuscle.GLUTES),
        "seated-calf-raise" to s(BodyMuscle.CALVES), "reverse-lunge" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES),
        "wall-sit" to s(BodyMuscle.QUADS), "hip-abduction-machine" to s(BodyMuscle.GLUTES),
        "good-morning" to s(BodyMuscle.HAMSTRINGS, BodyMuscle.LOWER_BACK),
        // abs
        "plank" to s(BodyMuscle.ABS), "russian-twists" to s(BodyMuscle.ABS, BodyMuscle.OBLIQUES), "bicycle-crunches" to s(BodyMuscle.ABS, BodyMuscle.OBLIQUES),
        "side-plank" to s(BodyMuscle.OBLIQUES),
        // cardio
        "running" to ALL_LEGS, "cycling" to ALL_LEGS, "walking" to ALL_LEGS, "elliptical-trainer" to ALL_LEGS,
        "jump-rope" to s(BodyMuscle.CALVES), "mountain-climbers" to s(BodyMuscle.ABS, BodyMuscle.QUADS),
        "rowing-machine" to s(BodyMuscle.QUADS, BodyMuscle.LATS), "stair-climber" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES, BodyMuscle.CALVES),
        "high-knees" to s(BodyMuscle.QUADS, BodyMuscle.ABS), "jumping-jacks" to s(BodyMuscle.QUADS, BodyMuscle.CALVES),
        // full body
        "burpees" to s(BodyMuscle.QUADS, BodyMuscle.CHEST, BodyMuscle.ABS), "kettlebell-swing" to s(BodyMuscle.GLUTES, BodyMuscle.HAMSTRINGS),
        "thrusters" to s(BodyMuscle.QUADS, BodyMuscle.GLUTES, BodyMuscle.FRONT_DELTS),
        "dumbbell-clean-press" to s(BodyMuscle.GLUTES, BodyMuscle.TRAPS, BodyMuscle.FRONT_DELTS),
        "bear-crawl" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.ABS, BodyMuscle.QUADS),
        "turkish-get-up" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.ABS, BodyMuscle.GLUTES),
        "battle-ropes" to s(BodyMuscle.FRONT_DELTS, BodyMuscle.SIDE_DELTS, BodyMuscle.ABS)
    )

    /** Library tokens that name a body part with no region on the illustration. They are skipped on purpose, not by accident. */
    val IGNORED_TOKENS: Set<String> = setOf("hip flexors")

    private val TOKENS: Map<String, Set<BodyMuscle>> = mapOf(
        "chest" to s(BodyMuscle.CHEST), "upper chest" to s(BodyMuscle.CHEST), "pecs" to s(BodyMuscle.CHEST),
        "front delts" to s(BodyMuscle.FRONT_DELTS), "side delts" to s(BodyMuscle.SIDE_DELTS), "rear delts" to s(BodyMuscle.REAR_DELTS),
        "shoulders" to ALL_DELTS, "delts" to ALL_DELTS,
        "biceps" to s(BodyMuscle.BICEPS), "triceps" to s(BodyMuscle.TRICEPS),
        "forearms" to s(BodyMuscle.FOREARMS), "grip" to s(BodyMuscle.FOREARMS),
        "abs" to s(BodyMuscle.ABS), "core" to s(BodyMuscle.ABS, BodyMuscle.OBLIQUES), "obliques" to s(BodyMuscle.OBLIQUES),
        "traps" to s(BodyMuscle.TRAPS), "upper back" to s(BodyMuscle.TRAPS), "lats" to s(BodyMuscle.LATS),
        "lower back" to s(BodyMuscle.LOWER_BACK), "back" to s(BodyMuscle.LATS, BodyMuscle.TRAPS, BodyMuscle.LOWER_BACK),
        "quads" to s(BodyMuscle.QUADS), "quadriceps" to s(BodyMuscle.QUADS), "hamstrings" to s(BodyMuscle.HAMSTRINGS),
        "glutes" to s(BodyMuscle.GLUTES), "abductors" to s(BodyMuscle.GLUTES), "calves" to s(BodyMuscle.CALVES),
        "legs" to ALL_LEGS
    )

    /** Muscles named by one library token such as "Front Delts" (case-insensitive). Empty when unknown or deliberately ignored. */
    fun parseToken(token: String): Set<BodyMuscle> = TOKENS[token.trim().lowercase()].orEmpty()

    fun isKnownToken(token: String): Boolean {
        val t = token.trim().lowercase()
        return t.isEmpty() || t in TOKENS || t in IGNORED_TOKENS
    }

    fun groupDefault(groupKey: String): Set<BodyMuscle> = GROUP_DEFAULT[groupKey].orEmpty()

    /**
     * Muscles trained by an exercise.
     * Primary: an exact entry for the slug if there is one, otherwise the library group's default.
     * Secondary: the library's secondary-muscle names, minus anything already primary.
     */
    fun involvement(slug: String?, groupKey: String, secondaryMuscles: List<String>): MuscleInvolvement {
        val primary = (slug?.let { PRIMARY_BY_SLUG[it] } ?: GROUP_DEFAULT[groupKey]).orEmpty()
        val secondary = secondaryMuscles.flatMap { parseToken(it) }.toSet() - primary
        return MuscleInvolvement(primary, secondary)
    }

    /** True when [slug] has an exact entry (the unit tests use this to make sure no coarse group default hides a mistake). */
    fun hasExactEntry(slug: String) = slug in PRIMARY_BY_SLUG

    /** Which side of the body can display [muscle] (a muscle can be visible on both). */
    fun sidesOf(muscle: BodyMuscle): List<BodySide> =
        buildList { if (muscle.onFront) add(BodySide.FRONT); if (muscle.onBack) add(BodySide.BACK) }
}

/** The three difficulty levels in display order. */
val DIFFICULTY_ORDER = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")
