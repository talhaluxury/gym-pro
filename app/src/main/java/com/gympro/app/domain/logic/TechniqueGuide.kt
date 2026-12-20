package com.gympro.app.domain.logic

/** Which breathing advice applies to an exercise. The wording lives in string resources (English + Urdu). */
enum class BreathingPattern {
    /** Machines, presses, rows, curls...: breathe out on the effort, in while lowering. */
    EXHALE_ON_EFFORT,
    /** Heavy squats, hinges and swings: breathe in and brace before the rep, out as you drive up. */
    BRACE_AND_DRIVE,
    /** Ab work: breathe out as you squeeze. */
    CORE_CONTRACTION,
    /** Cardio, carries and holds: steady rhythm, never hold your breath. */
    STEADY_RHYTHM
}

object TechniqueGuide {
    private val BRACE_SLUGS = setOf(
        "squat", "front-squat", "deadlift", "romanian-deadlift", "good-morning", "kettlebell-swing", "thrusters",
        "dumbbell-clean-press", "bulgarian-split-squat", "hack-squat", "hip-thrust", "turkish-get-up", "barbell-overhead-press"
    )

    fun breathing(slug: String?, groupKey: String, durationBased: Boolean): BreathingPattern = when {
        durationBased || groupKey == "CARDIO" -> BreathingPattern.STEADY_RHYTHM
        slug != null && slug in BRACE_SLUGS -> BreathingPattern.BRACE_AND_DRIVE
        groupKey == "ABS" -> BreathingPattern.CORE_CONTRACTION
        else -> BreathingPattern.EXHALE_ON_EFFORT
    }

    /** The first written step of every library exercise is its set-up, so it doubles as the "starting position". */
    fun startingPosition(instructions: List<String>): String? = instructions.firstOrNull()?.takeIf { it.isNotBlank() }
}
