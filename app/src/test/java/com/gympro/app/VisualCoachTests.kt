package com.gympro.app

import com.gympro.app.data.media.VideoCatalog
import com.gympro.app.data.seed.EXERCISE_SEED
import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.TrackingType
import org.junit.Assert.*
import org.junit.Test

private fun seedExercise(slug: String): Exercise {
    val s = EXERCISE_SEED.first { it.slug == slug }
    return exercise(s.slug, s.name, s.group, s.secondary.split(",").map { it.trim() }.filter { it.isNotEmpty() }, s.difficulty, s.nameUr)
}

private fun exercise(slug: String?, name: String, group: String, secondary: List<String>, difficulty: String, nameUr: String? = null, id: Long = 1) =
    Exercise(
        id = id, slug = slug, name = name, nameUr = nameUr, muscleGroup = group, secondaryMuscles = secondary, equipment = null,
        difficulty = difficulty, instructions = listOf("Set up", "Move", "Return"), formGuidance = emptyList(), commonMistakes = emptyList(),
        recommendedSets = 3, recommendedReps = "10", restSeconds = 60, trackingType = TrackingType.WEIGHT_REPS, mediaUri = null, isCustom = false
    )

class AnatomyArtTests {
    @Test fun allPathDataIsWellFormed() {
        assertTrue(AnatomyArt.isWellFormed(AnatomyArt.SILHOUETTE_HALF))
        assertTrue(AnatomyArt.isWellFormed(AnatomyArt.HEAD_HALF))
        AnatomyArt.FRONT_DETAIL_LINES.forEach { assertTrue(it, AnatomyArt.isWellFormed(it)) }
        AnatomyArt.shapes.forEach { assertTrue(it.muscle.name, AnatomyArt.isWellFormed(it.d)) }
    }

    @Test fun malformedPathDataIsRejected() {
        assertFalse(AnatomyArt.isWellFormed("L1 2"))
        assertFalse(AnatomyArt.isWellFormed("M1 2 3"))
        assertFalse(AnatomyArt.isWellFormed("M1 2 Q3 4 5 6"))
    }

    @Test fun mirroringReflectsXAndKeepsY() {
        assertEquals("M 92 48 L 80 10", AnatomyArt.mirror("M108 48 L120 10"))
        assertEquals("M 100 5 C 90 6 80 7 70 8 Z", AnatomyArt.mirror("M100 5 C110 6 120 7 130 8 Z"))
    }

    @Test fun mirroringTwiceIsTheIdentity() {
        val d = AnatomyArt.SILHOUETTE_HALF
        val twice = AnatomyArt.mirror(AnatomyArt.mirror(d))
        assertEquals(AnatomyArt.mirror(AnatomyArt.mirror(twice)), twice)
        // numbers equal after normalising whitespace
        fun nums(x: String) = Regex("-?\\d+(?:\\.\\d+)?").findAll(x).map { it.value.toFloat() }.toList()
        assertEquals(nums(d), nums(twice))
    }

    @Test fun everyMuscleHasAShapeOnEachSideItIsVisibleFrom() {
        BodyMuscle.values().forEach { m ->
            val shapes = AnatomyArt.shapes.filter { it.muscle == m }
            assertEquals("${m.name} must have exactly one shape", 1, shapes.size)
            assertEquals("${m.name} front flag", m.onFront, shapes[0].front)
            assertEquals("${m.name} back flag", m.onBack, shapes[0].back)
        }
    }

    @Test fun shapesStayInsideTheDrawingBox() {
        val numbers = Regex("-?\\d+(?:\\.\\d+)?")
        AnatomyArt.shapes.forEach { s ->
            val all = if (s.mirrored) listOf(s.d, AnatomyArt.mirror(s.d)) else listOf(s.d)
            all.forEach { d ->
                numbers.findAll(d).map { it.value.toFloat() }.chunked(2).forEach { (x, y) ->
                    assertTrue("${s.muscle} x=$x", x in 0f..AnatomyArt.WIDTH)
                    assertTrue("${s.muscle} y=$y", y in 0f..AnatomyArt.HEIGHT)
                }
            }
        }
    }

    @Test fun everyMuscleHasEnglishAndUrduNames() {
        BodyMuscle.values().forEach { assertTrue(it.name, it.nameEn.isNotBlank() && it.nameUr.isNotBlank() && it.shortUr.isNotBlank()) }
        assertEquals(BodyMuscle.values().size, BodyMuscle.values().map { it.nameEn }.toSet().size)
    }
}

class MuscleMappingTests {
    private fun inv(slug: String) = seedExercise(slug).let { MuscleAnatomy.involvement(it.slug, it.muscleGroup, it.secondaryMuscles) }

    @Test fun bicepCurlTrainsBiceps() = assertEquals(setOf(BodyMuscle.BICEPS), inv("dumbbell-curl").primary)

    @Test fun benchPressIsChestWithTricepsAndFrontDelts() {
        val i = inv("bench-press")
        assertEquals(setOf(BodyMuscle.CHEST), i.primary)
        assertTrue(BodyMuscle.TRICEPS in i.secondary && BodyMuscle.FRONT_DELTS in i.secondary)
    }

    @Test fun squatIsQuadsAndGlutes() = assertEquals(setOf(BodyMuscle.QUADS, BodyMuscle.GLUTES), inv("squat").primary)

    @Test fun latPulldownIsBackWithBiceps() {
        val i = inv("lat-pulldown")
        assertEquals(setOf(BodyMuscle.LATS), i.primary)
        assertTrue(BodyMuscle.BICEPS in i.secondary)
    }

    @Test fun shoulderPressIsDeltsWithTriceps() {
        val i = inv("shoulder-press")
        assertTrue(BodyMuscle.FRONT_DELTS in i.primary && BodyMuscle.SIDE_DELTS in i.primary)
        assertTrue(BodyMuscle.TRICEPS in i.secondary)
    }

    @Test fun secondaryNeverRepeatsPrimary() {
        EXERCISE_SEED.forEach { s ->
            val i = inv(s.slug)
            assertTrue("${s.slug}", i.primary.intersect(i.secondary).isEmpty())
        }
    }

    @Test fun everyLibraryExerciseHasPrimaryMuscles() {
        EXERCISE_SEED.forEach { assertTrue(it.slug, inv(it.slug).primary.isNotEmpty()) }
    }

    /** Coarse group defaults would be wrong for these groups, so every built-in exercise in them needs an exact entry. */
    @Test fun ambiguousGroupsHaveExactEntries() {
        val ambiguous = setOf("BACK", "LEGS", "SHOULDERS", "CARDIO", "FULL_BODY")
        EXERCISE_SEED.filter { it.group in ambiguous }.forEach { assertTrue("${it.slug} needs an exact muscle entry", MuscleAnatomy.hasExactEntry(it.slug)) }
    }

    @Test fun everySecondaryNameInTheLibraryIsUnderstood() {
        EXERCISE_SEED.flatMap { it.secondary.split(",") }.forEach { assertTrue("unknown token '$it'", MuscleAnatomy.isKnownToken(it)) }
    }

    @Test fun parserIsCaseInsensitiveAndIgnoresUnknown() {
        assertEquals(setOf(BodyMuscle.FRONT_DELTS), MuscleAnatomy.parseToken("  FRONT delts "))
        assertTrue(MuscleAnatomy.parseToken("elbow").isEmpty())
        assertTrue(MuscleAnatomy.parseToken("Hip Flexors").isEmpty())
    }

    @Test fun customExerciseFallsBackToItsGroup() {
        val i = MuscleAnatomy.involvement(null, "BICEPS", listOf("Forearms"))
        assertEquals(setOf(BodyMuscle.BICEPS), i.primary)
        assertEquals(setOf(BodyMuscle.FOREARMS), i.secondary)
    }

    @Test fun diagramOpensOnTheSideThatShowsTheWork() {
        assertEquals(BodySide.FRONT, inv("bench-press").preferredSide())
        assertEquals(BodySide.FRONT, inv("squat").preferredSide())
        assertEquals(BodySide.BACK, inv("lat-pulldown").preferredSide())
        assertEquals(BodySide.BACK, inv("deadlift").preferredSide())
        assertEquals(BodySide.BACK, inv("triceps-pushdown").preferredSide())
    }

    @Test fun muscleSidesMatchTheirVisibility() {
        assertEquals(listOf(BodySide.FRONT, BodySide.BACK), MuscleAnatomy.sidesOf(BodyMuscle.CALVES))
        assertEquals(listOf(BodySide.BACK), MuscleAnatomy.sidesOf(BodyMuscle.LATS))
    }
}

class MuscleExercisesTests {
    private val list = listOf(
        exercise("a", "Zeta Curl", "BICEPS", emptyList(), "BEGINNER", id = 1),
        exercise("lat-pulldown", "Lat Pulldown", "BACK", listOf("Biceps"), "BEGINNER", id = 2),
        exercise("barbell-curl", "Alpha Curl", "BICEPS", emptyList(), "BEGINNER", id = 3),
        exercise("hammer-curl", "Hammer", "BICEPS", emptyList(), "ADVANCED", id = 4),
        exercise("squat", "Squat", "LEGS", listOf("Core"), "INTERMEDIATE", id = 5)
    )

    @Test fun groupsByDifficultyAndPutsPrimaryFirst() {
        val r = MuscleExercises.forMuscle(BodyMuscle.BICEPS, list)
        assertEquals(listOf("BEGINNER", "ADVANCED"), r.keys.toList())
        assertEquals(listOf("Alpha Curl", "Zeta Curl", "Lat Pulldown"), r["BEGINNER"]!!.map { it.exercise.name })
        assertEquals(listOf(true, true, false), r["BEGINNER"]!!.map { it.isPrimary })
    }

    @Test fun unrelatedMusclesReturnNothing() = assertTrue(MuscleExercises.forMuscle(BodyMuscle.CALVES, list).isEmpty())

    @Test fun everyMuscleIsTrainedByAtLeastOneBuiltInExercise() {
        val all = EXERCISE_SEED.map { seedExercise(it.slug) }
        BodyMuscle.values().forEach { m -> assertTrue("${m.name} has no exercise", MuscleExercises.forMuscle(m, all).isNotEmpty()) }
    }
}

class LibraryGrowthTests {
    @Test fun namesAreUniqueAndSlugsAreClean() {
        assertEquals(EXERCISE_SEED.size, EXERCISE_SEED.map { it.name.lowercase() }.toSet().size)
        EXERCISE_SEED.forEach { assertTrue(it.slug, Regex("[a-z0-9]+(-[a-z0-9]+)*").matches(it.slug)) }
    }

    @Test fun libraryHasGrownAndEveryGroupIsWellStocked() {
        assertTrue(EXERCISE_SEED.size >= 100)
        EXERCISE_SEED.groupBy { it.group }.forEach { (g, l) -> assertTrue("$g only has ${l.size}", l.size >= 4) }
        assertEquals(10, EXERCISE_SEED.map { it.group }.toSet().size)
    }

    @Test fun everyDifficultyIsRepresentedInEveryMajorGroup() {
        listOf("CHEST", "BACK", "SHOULDERS", "LEGS").forEach { g ->
            val levels = EXERCISE_SEED.filter { it.group == g }.map { it.difficulty }.toSet()
            assertTrue("$g missing levels: $levels", levels.size >= 2)
        }
    }
}

class VideoMatcherTests {
    private val pool = listOf(
        MatchCandidate("dumbbell-curl", "Dumbbell Curl", "ڈمبل کرل", "BICEPS"),
        MatchCandidate("barbell-curl", "Barbell Curl", "بار بیل کرل", "BICEPS"),
        MatchCandidate("hammer-curl", "Hammer Curl", null, "BICEPS"),
        MatchCandidate("bench-press", "Bench Press", null, "CHEST"),
        MatchCandidate("reverse-curl", "Reverse Curl", null, "FOREARMS"),
        MatchCandidate("curl", "Curl", null, "BICEPS"),
        MatchCandidate("curl2", "Curl", null, "FOREARMS")
    )

    @Test fun exactNameMatchesIgnoringCaseAndPunctuation() =
        assertEquals("hammer-curl", VideoMatcher.resolve("  HAMMER   curl! ", null, pool))

    @Test fun urduNameMatches() = assertEquals("dumbbell-curl", VideoMatcher.resolve("ڈمبل کرل", null, pool))

    @Test fun aliasMapsToTheReviewedSlug() {
        assertEquals("dumbbell-curl", VideoMatcher.resolve("Dumbbell Bicep Curl", null, pool))
        assertEquals("bench-press", VideoMatcher.resolve("Flat Bench Press", "CHEST", pool))
    }

    @Test fun neverGuessesFromPartialNames() {
        assertNull(VideoMatcher.resolve("Incline Hammer Curl", null, pool))
        assertNull(VideoMatcher.resolve("Bench", null, pool))
        assertNull(VideoMatcher.resolve("", null, pool))
    }

    @Test fun ambiguousNamesNeedAMuscleGroupToResolve() {
        assertNull(VideoMatcher.resolve("Curl", null, pool))
        assertEquals("curl", VideoMatcher.resolve("Curl", "BICEPS", pool))
        assertEquals("curl2", VideoMatcher.resolve("Curl", "FOREARMS", pool))
    }

    @Test fun groupFilterBlocksWrongMuscleMatches() = assertNull(VideoMatcher.resolve("Bench Press", "BICEPS", pool))
}

class CatalogByNameTests {
    private val json = """
        {"allowedHosts":["cdn.example.org"],"videos":[
          {"exerciseName":"Hammer Curl","muscleGroup":"biceps","url":"https://cdn.example.org/h.mp4"},
          {"exerciseSlug":"squat","url":"https://cdn.example.org/s.mp4"},
          {"url":"https://cdn.example.org/none.mp4"}
        ]}
    """.trimIndent()

    @Test fun entriesMayNameTheExerciseInsteadOfTheSlug() {
        val v = VideoCatalog.parse(json).validVideos()
        assertEquals(2, v.size)
        assertEquals("Hammer Curl", v[0].exerciseName)
        assertEquals("BICEPS", v[0].muscleGroup)
        assertEquals("", v[0].exerciseSlug)
        assertEquals("squat", v[1].exerciseSlug)
    }
}

class TechniqueGuideTests {
    @Test fun breathingPatterns() {
        assertEquals(BreathingPattern.BRACE_AND_DRIVE, TechniqueGuide.breathing("squat", "LEGS", false))
        assertEquals(BreathingPattern.EXHALE_ON_EFFORT, TechniqueGuide.breathing("bench-press", "CHEST", false))
        assertEquals(BreathingPattern.CORE_CONTRACTION, TechniqueGuide.breathing("crunches", "ABS", false))
        assertEquals(BreathingPattern.STEADY_RHYTHM, TechniqueGuide.breathing("plank", "ABS", true))
        assertEquals(BreathingPattern.STEADY_RHYTHM, TechniqueGuide.breathing("running", "CARDIO", false))
        assertEquals(BreathingPattern.EXHALE_ON_EFFORT, TechniqueGuide.breathing(null, "BICEPS", false))
    }

    @Test fun startingPositionIsTheFirstStep() {
        assertEquals("Lie down", TechniqueGuide.startingPosition(listOf("Lie down", "Press")))
        assertNull(TechniqueGuide.startingPosition(emptyList()))
        assertNull(TechniqueGuide.startingPosition(listOf("  ")))
    }
}
