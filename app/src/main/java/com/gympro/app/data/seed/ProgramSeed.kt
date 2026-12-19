package com.gympro.app.data.seed

/** One exercise in a program day. [reps] is seconds for DURATION exercises (cardio, plank, ...). */
internal data class SeedItem(val slug: String, val sets: Int, val reps: Int, val rest: Int)

/** [dayIndex] 0..6 = Monday..Sunday. A day without items is a rest day. */
internal data class SeedDay(val dayIndex: Int, val name: String, val items: List<SeedItem>)

internal data class SeedProgram(
    val slug: String,
    val name: String,
    val description: String,
    val difficulty: String,
    val goal: String,
    val days: List<SeedDay>
)

private const val MON = 0
private const val TUE = 1
private const val WED = 2
private const val THU = 3
private const val FRI = 4
private const val SAT = 5
private const val SUN = 6

private fun i(slug: String, sets: Int, reps: Int, rest: Int) = SeedItem(slug, sets, reps, rest)
private fun day(index: Int, name: String, vararg items: SeedItem) = SeedDay(index, name, items.toList())
private fun min(minutes: Int) = minutes * 60 // cardio target in seconds

private val fullBodyA = arrayOf(
    i("squat", 3, 8, 120), i("bench-press", 3, 8, 120), i("barbell-row", 3, 8, 120),
    i("shoulder-press", 2, 10, 90), i("plank", 2, 40, 60)
)
private val fullBodyB = arrayOf(
    i("leg-press", 3, 10, 90), i("dumbbell-bench-press", 3, 10, 90), i("lat-pulldown", 3, 10, 90),
    i("romanian-deadlift", 3, 10, 90), i("dumbbell-curl", 2, 12, 60), i("triceps-pushdown", 2, 12, 60)
)

/**
 * Built-in programs. Days that are not listed become rest days, so nobody is told to train every day.
 * Every slug used here must exist in EXERCISE_SEED (verified by a unit test).
 */
internal val PROGRAM_SEED: List<SeedProgram> = listOf(
    SeedProgram(
        "full-body-3-day", "Full Body 3-Day",
        "Three full-body sessions per week with rest days between them. Ideal for building a muscle and strength base.",
        "BEGINNER", "MUSCLE_GAIN",
        listOf(day(MON, "Full Body A", *fullBodyA), day(WED, "Full Body B", *fullBodyB), day(FRI, "Full Body A", *fullBodyA))
    ),
    SeedProgram(
        "beginner-fitness-plan", "Beginner Fitness Plan",
        "Machine-based full-body training plus easy cardio. Four short days a week to build the habit and learn the movements.",
        "BEGINNER", "GENERAL_FITNESS",
        listOf(
            day(MON, "Full Body 1", i("chest-press", 3, 12, 75), i("lat-pulldown", 3, 12, 75), i("leg-press", 3, 12, 90), i("shoulder-press", 2, 12, 75), i("crunches", 2, 15, 45), i("walking", 1, min(15), 0)),
            day(WED, "Full Body 2", i("push-ups", 3, 8, 60), i("seated-cable-row", 3, 12, 75), i("goblet-squat", 3, 12, 75), i("dumbbell-curl", 2, 12, 60), i("plank", 3, 30, 60), i("cycling", 1, min(15), 0)),
            day(FRI, "Full Body 3", i("leg-press", 3, 12, 90), i("chest-press", 3, 12, 75), i("lat-pulldown", 3, 12, 75), i("triceps-pushdown", 2, 12, 60), i("leg-raises", 2, 10, 60), i("walking", 1, min(20), 0)),
            day(SAT, "Easy Cardio", i("walking", 1, min(30), 0))
        )
    ),
    SeedProgram(
        "fat-loss-starter", "Fat Loss Starter",
        "Gentle strength circuits and regular low-impact cardio. Two rest days keep recovery and consistency high.",
        "BEGINNER", "FAT_LOSS",
        listOf(
            day(MON, "Circuit A", i("goblet-squat", 3, 12, 45), i("push-ups", 3, 10, 45), i("dumbbell-row", 3, 12, 45), i("lunges", 3, 10, 45), i("plank", 3, 30, 45)),
            day(TUE, "Walk", i("walking", 1, min(40), 0)),
            day(THU, "Circuit B", i("leg-press", 3, 12, 45), i("chest-press", 3, 12, 45), i("seated-cable-row", 3, 12, 45), i("shoulder-press", 3, 12, 45), i("crunches", 3, 15, 45)),
            day(FRI, "Cycling", i("cycling", 1, min(30), 0)),
            day(SAT, "Long Walk", i("walking", 1, min(50), 0))
        )
    ),
    SeedProgram(
        "upper-lower-split", "Upper Lower Split",
        "Four days a week alternating upper and lower body. Each muscle group is trained twice a week.",
        "INTERMEDIATE", "MUSCLE_GAIN",
        listOf(
            day(MON, "Upper A", i("bench-press", 4, 8, 120), i("barbell-row", 4, 8, 120), i("shoulder-press", 3, 10, 90), i("lat-pulldown", 3, 10, 90), i("barbell-curl", 3, 12, 60), i("triceps-pushdown", 3, 12, 60)),
            day(TUE, "Lower A", i("squat", 4, 8, 150), i("romanian-deadlift", 3, 10, 120), i("leg-press", 3, 12, 90), i("leg-curl", 3, 12, 60), i("calf-raises", 4, 15, 45), i("leg-raises", 3, 12, 60)),
            day(THU, "Upper B", i("incline-bench-press", 4, 10, 90), i("seated-cable-row", 4, 10, 90), i("lateral-raise", 3, 15, 60), i("dumbbell-row", 3, 12, 75), i("hammer-curl", 3, 12, 60), i("skull-crushers", 3, 12, 75)),
            day(FRI, "Lower B", i("deadlift", 3, 5, 180), i("lunges", 3, 10, 90), i("leg-extension", 3, 12, 60), i("leg-curl", 3, 12, 60), i("calf-raises", 4, 15, 45), i("plank", 3, 60, 60))
        )
    ),
    SeedProgram(
        "bro-split", "Bro Split",
        "One muscle group per day with a full recovery week built in. Great for focusing on volume per muscle.",
        "INTERMEDIATE", "MUSCLE_GAIN",
        listOf(
            day(MON, "Chest", i("bench-press", 4, 8, 120), i("incline-bench-press", 3, 10, 90), i("dumbbell-fly", 3, 12, 75), i("cable-fly", 3, 12, 60), i("push-ups", 2, 15, 60)),
            day(TUE, "Back", i("barbell-row", 4, 8, 120), i("lat-pulldown", 3, 10, 90), i("seated-cable-row", 3, 12, 90), i("dumbbell-row", 3, 12, 75), i("pull-ups", 3, 6, 120)),
            day(WED, "Shoulders", i("shoulder-press", 4, 10, 90), i("lateral-raise", 4, 15, 60), i("front-raise", 3, 12, 60), i("rear-delt-fly", 3, 15, 60), i("dumbbell-shrug", 3, 12, 60)),
            day(THU, "Arms", i("barbell-curl", 3, 10, 75), i("preacher-curl", 3, 12, 60), i("hammer-curl", 3, 12, 60), i("skull-crushers", 3, 10, 75), i("triceps-pushdown", 3, 12, 60), i("wrist-curl", 2, 15, 45)),
            day(FRI, "Legs", i("squat", 4, 8, 150), i("leg-press", 3, 12, 90), i("leg-extension", 3, 12, 60), i("leg-curl", 3, 12, 60), i("calf-raises", 4, 15, 45)),
            day(SAT, "Abs & Cardio", i("crunches", 3, 20, 45), i("leg-raises", 3, 12, 60), i("russian-twists", 3, 24, 45), i("plank", 3, 45, 60), i("running", 1, min(15), 0))
        )
    ),
    SeedProgram(
        "fat-loss-training-plan", "Fat Loss Training Plan",
        "Strength training to keep muscle plus cardio and conditioning to raise energy expenditure. Includes two rest days.",
        "INTERMEDIATE", "FAT_LOSS",
        listOf(
            day(MON, "Full Body Strength A", i("squat", 3, 10, 60), i("bench-press", 3, 10, 60), i("barbell-row", 3, 10, 60), i("shoulder-press", 3, 10, 60), i("plank", 3, 45, 45)),
            day(TUE, "HIIT Conditioning", i("jump-rope", 5, 60, 45), i("burpees", 3, 12, 45), i("mountain-climbers", 3, 45, 45)),
            day(THU, "Full Body Strength B", i("romanian-deadlift", 3, 10, 60), i("dumbbell-bench-press", 3, 12, 60), i("lat-pulldown", 3, 12, 60), i("lunges", 3, 12, 60), i("kettlebell-swing", 3, 15, 45)),
            day(FRI, "Cardio & Abs", i("running", 1, min(25), 0), i("crunches", 3, 20, 45), i("leg-raises", 3, 15, 45), i("russian-twists", 3, 24, 45)),
            day(SAT, "Steady Cardio", i("cycling", 1, min(45), 0))
        )
    ),
    SeedProgram(
        "body-transformation-plan", "Body Transformation Plan",
        "Power days, a hypertrophy day, conditioning and cardio. Builds muscle while reducing body fat.",
        "INTERMEDIATE", "BODY_TRANSFORMATION",
        listOf(
            day(MON, "Upper Power", i("bench-press", 4, 6, 150), i("barbell-row", 4, 6, 150), i("shoulder-press", 3, 8, 90), i("pull-ups", 3, 8, 120), i("dips", 3, 10, 90)),
            day(TUE, "Lower Power", i("squat", 4, 6, 180), i("romanian-deadlift", 3, 8, 120), i("leg-press", 3, 10, 90), i("calf-raises", 3, 15, 45)),
            day(WED, "Cardio & Core", i("running", 1, min(25), 0), i("plank", 3, 45, 60), i("leg-raises", 3, 15, 60)),
            day(FRI, "Hypertrophy Full Body", i("incline-bench-press", 3, 10, 90), i("lat-pulldown", 3, 10, 90), i("lunges", 3, 12, 75), i("lateral-raise", 3, 15, 60), i("hammer-curl", 3, 12, 60), i("triceps-pushdown", 3, 12, 60)),
            day(SAT, "Conditioning", i("kettlebell-swing", 4, 15, 60), i("burpees", 3, 12, 60), i("cycling", 1, min(20), 0))
        )
    ),
    SeedProgram(
        "strength-training-plan", "Strength Training Plan",
        "Heavy, low-rep work on the big lifts with long rests. Three days a week, with a recovery day between sessions.",
        "INTERMEDIATE", "STRENGTH",
        listOf(
            day(MON, "Squat Focus", i("squat", 5, 5, 180), i("romanian-deadlift", 3, 8, 120), i("leg-press", 3, 10, 90), i("plank", 3, 45, 60)),
            day(WED, "Bench Focus", i("bench-press", 5, 5, 180), i("barbell-row", 4, 6, 120), i("shoulder-press", 3, 6, 120), i("triceps-pushdown", 3, 10, 75)),
            day(FRI, "Deadlift Focus", i("deadlift", 4, 3, 240), i("pull-ups", 4, 6, 150), i("dumbbell-row", 3, 8, 90), i("barbell-curl", 3, 8, 75), i("leg-raises", 3, 10, 60))
        )
    ),
    SeedProgram(
        "push-pull-legs", "Push Pull Legs",
        "Six training days with Thursday as the rest day. High frequency for experienced lifters; replace any day with rest if recovery lags.",
        "ADVANCED", "MUSCLE_GAIN",
        listOf(
            day(MON, "Push", i("bench-press", 4, 6, 120), i("incline-bench-press", 3, 10, 90), i("shoulder-press", 3, 10, 90), i("lateral-raise", 4, 15, 60), i("cable-fly", 3, 12, 60), i("triceps-pushdown", 3, 12, 60), i("overhead-extension", 3, 12, 60)),
            day(TUE, "Pull", i("deadlift", 3, 5, 180), i("pull-ups", 4, 8, 120), i("barbell-row", 3, 10, 90), i("seated-cable-row", 3, 12, 75), i("rear-delt-fly", 3, 15, 60), i("barbell-curl", 3, 10, 60), i("hammer-curl", 3, 12, 60)),
            day(WED, "Legs", i("squat", 4, 8, 150), i("romanian-deadlift", 3, 10, 120), i("leg-press", 3, 12, 90), i("leg-curl", 3, 12, 60), i("leg-extension", 3, 12, 60), i("calf-raises", 4, 15, 45)),
            day(FRI, "Push B", i("dumbbell-bench-press", 4, 10, 90), i("dips", 3, 10, 90), i("shoulder-press", 3, 8, 90), i("front-raise", 3, 12, 60), i("dumbbell-fly", 3, 12, 60), i("skull-crushers", 3, 10, 75)),
            day(SAT, "Pull B", i("lat-pulldown", 4, 10, 90), i("dumbbell-row", 3, 10, 75), i("seated-cable-row", 3, 12, 75), i("dumbbell-shrug", 3, 12, 60), i("preacher-curl", 3, 12, 60), i("reverse-curl", 3, 12, 60)),
            day(SUN, "Legs B", i("leg-press", 4, 10, 90), i("lunges", 3, 12, 90), i("leg-extension", 3, 12, 60), i("leg-curl", 3, 12, 60), i("calf-raises", 4, 15, 45), i("crunches", 3, 20, 45))
        )
    )
)
