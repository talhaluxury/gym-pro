package com.gympro.app

import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.*
import com.gympro.app.presentation.navigation.Routes
import org.junit.Assert.*
import org.junit.Test

class CoachTests {
    private fun ex(
        id: Long, group: String = "CHEST", equipment: String? = "Dumbbells", difficulty: String = "BEGINNER",
        type: TrackingType = TrackingType.WEIGHT_REPS, name: String = "Ex$id", reps: String = "8-12"
    ) = Exercise(
        id, "slug$id", name, null, group, emptyList(), equipment, difficulty, emptyList(), emptyList(), emptyList(),
        3, reps, 90, type, null, false
    )

    private fun set(id: Long, exId: Long, order: Int, n: Int, done: Boolean = false, skipped: Boolean = false, reps: Int? = null, kg: Float? = null, rest: Int = 60) =
        SessionSet(id, exId, order, n, 10, null, reps, kg, null, done, skipped, rest)

    private fun session(vararg items: SessionExercise) = ActiveSession(
        1, "Test", SessionStatus.IN_PROGRESS, 1, 0, 0L, null, 0L, 0, RestState(60, null, null), items.toList()
    )

    // ---- progress ----
    @Test fun progressCountsCompletedSetsAndExercises() {
        val a = SessionExercise(0, ex(1), listOf(set(1, 1, 0, 1, true, reps = 10), set(2, 1, 0, 2, true, reps = 10)))
        val b = SessionExercise(1, ex(2), listOf(set(3, 2, 1, 1, true, reps = 8), set(4, 2, 1, 2)))
        val p = CoachProgressCalculator.compute(session(a, b))
        assertEquals(2, p.totalExercises)
        assertEquals(1, p.completedExercises)
        assertEquals(4, p.totalSets)
        assertEquals(3, p.completedSets)
        assertEquals(75, p.percent)
        assertEquals(2, p.estimatedRemainingMinutes) // one set: 40 s work + 60 s rest -> 100 s -> 2 min
    }

    @Test fun skippedExerciseIsNotLeftToDo() {
        val a = SessionExercise(0, ex(1), listOf(set(1, 1, 0, 1, true, reps = 10)))
        val b = SessionExercise(1, ex(2), listOf(set(2, 2, 1, 1, skipped = true), set(3, 2, 1, 2, skipped = true)))
        val p = CoachProgressCalculator.compute(session(a, b))
        assertEquals(1, p.skippedExercises)
        assertEquals(1, p.totalSets)
        assertEquals(100, p.percent)
        assertEquals(0, p.estimatedRemainingMinutes)
    }

    @Test fun emptyWorkoutHasZeroProgress() {
        val p = CoachProgressCalculator.compute(session())
        assertEquals(0, p.percent)
        assertEquals(0f, p.fraction, 0f)
    }

    @Test fun estimatorAddsRestBetweenSetsButNotAfterTheLastOne() {
        val e = PlanExercise(1, ex(1), 0, 3, 10, null, 60)
        // 3 x (40 + 60) - 60 = 240 s = 4 min
        assertEquals(4, WorkoutEstimator.estimateMinutes(listOf(e)))
        assertEquals(0, WorkoutEstimator.estimateMinutes(emptyList()))
    }

    @Test fun timedExercisesUseTheirTargetSeconds() {
        val plank = PlanExercise(1, ex(1, type = TrackingType.DURATION), 0, 2, 60, null, 30)
        // 2 x (60 + 30) - 30 = 150 s -> 3 min
        assertEquals(3, WorkoutEstimator.estimateMinutes(listOf(plank)))
    }

    // ---- targets ----
    @Test fun defaultTargetsParseRangesAndDurations() {
        assertEquals(8, ExerciseTargets.defaultTarget(TrackingType.WEIGHT_REPS, "8-12"))
        assertEquals(10, ExerciseTargets.defaultTarget(TrackingType.BODYWEIGHT_REPS, "abc"))
        assertEquals(45, ExerciseTargets.defaultTarget(TrackingType.DURATION, "45 sec"))
        assertEquals(900, ExerciseTargets.defaultTarget(TrackingType.DURATION, "15-30 min"))
        assertEquals(30, ExerciseTargets.defaultTarget(TrackingType.DURATION, ""))
    }

    // ---- equipment ----
    @Test fun equipmentIsClassifiedByKeyword() {
        assertEquals(setOf(EquipmentKind.BODYWEIGHT), EquipmentClassifier.kinds(null))
        assertEquals(setOf(EquipmentKind.DUMBBELL), EquipmentClassifier.kinds("Dumbbells, Bench"))
        assertEquals(setOf(EquipmentKind.DUMBBELL, EquipmentKind.BARBELL), EquipmentClassifier.kinds("Dumbbell or Barbell"))
        assertEquals(setOf(EquipmentKind.MACHINE), EquipmentClassifier.kinds("Leg press machine"))
        assertEquals(setOf(EquipmentKind.BODYWEIGHT), EquipmentClassifier.kinds("Pull-up bar"))
        assertEquals(setOf(EquipmentKind.OTHER), EquipmentClassifier.kinds("Weight plate"))
    }

    // ---- replacement ----
    @Test fun replacementKeepsMuscleGroupAndExcludesCurrentAndWorkoutExercises() {
        val current = ex(1, "CHEST")
        val library = listOf(current, ex(2, "CHEST"), ex(3, "BACK"), ex(4, "CHEST"))
        val result = ExerciseReplacementEngine.candidates(current, library, excludeIds = setOf(4))
        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test fun replacementHonoursEquipmentAndBeginnerFilters() {
        val current = ex(1, "LEGS", "Barbell, Squat rack", "INTERMEDIATE")
        val library = listOf(
            current,
            ex(2, "LEGS", "Bodyweight", "BEGINNER"),
            ex(3, "LEGS", "Leg press machine", "BEGINNER"),
            ex(4, "LEGS", "Dumbbells", "INTERMEDIATE")
        )
        val machine = ExerciseReplacementEngine.candidates(current, library, emptySet(), ReplacementOptions(setOf(EquipmentKind.MACHINE)))
        assertEquals(listOf(3L), machine.map { it.id })
        val beginner = ExerciseReplacementEngine.candidates(current, library, emptySet(), ReplacementOptions(beginnerFriendlyOnly = true))
        assertTrue(beginner.all { it.difficulty == "BEGINNER" })
        assertEquals(setOf(2L, 3L), beginner.map { it.id }.toSet())
    }

    @Test fun replacementRanksSimilarDifficultyFirst() {
        val current = ex(1, "BACK", "Cable machine", "BEGINNER")
        val library = listOf(current, ex(2, "BACK", "Barbell", "ADVANCED", name = "A"), ex(3, "BACK", "Cable machine", "BEGINNER", name = "B"))
        assertEquals(listOf(3L, 2L), ExerciseReplacementEngine.candidates(current, library, emptySet()).map { it.id })
    }

    // ---- safety ----
    @Test fun symptomsNeverEncourageTrainingThroughThem() {
        assertEquals(SafetyLevel.STOP_EXERCISE, SafetyAdvisor.levelFor(SymptomKind.PAIN))
        assertEquals(SafetyLevel.STOP_EXERCISE, SafetyAdvisor.levelFor(SymptomKind.OTHER_UNUSUAL))
        assertEquals(SafetyLevel.STOP_WORKOUT, SafetyAdvisor.levelFor(SymptomKind.DIZZINESS))
        assertEquals(SafetyLevel.GET_HELP, SafetyAdvisor.levelFor(SymptomKind.CHEST_OR_BREATHING))
        SymptomKind.values().forEach { SafetyAdvisor.levelFor(it) } // every symptom has advice
    }

    @Test fun bigWeightJumpIsFlaggedOnlyWhenClearlyHeavier() {
        assertTrue(LoadSafety.isBigJump(60f, 40f))
        assertFalse(LoadSafety.isBigJump(42.5f, 40f))   // +6%
        assertFalse(LoadSafety.isBigJump(3f, 2f))       // big in %, tiny in kg
        assertFalse(LoadSafety.isBigJump(60f, null))    // no history -> nothing to compare
        assertFalse(LoadSafety.isBigJump(null, 40f))
        assertFalse(LoadSafety.isBigJump(60f, 0f))
    }

    // ---- personal records ----
    private fun done(e: Exercise, vararg sets: Pair<Float, Int>) =
        SessionDetailExercise(e, sets.mapIndexed { i, (kg, r) -> set(i + 1L, e.id, 0, i + 1, true, reps = r, kg = kg) })

    private fun hist(vararg sets: Pair<Float, Int>) = listOf(SessionPerformance(9, 0L, sets.map { PerformedSet(it.first, it.second) }))

    @Test fun heavierWeightIsARecord() {
        val e = ex(1)
        val r = PersonalRecordDetector.detect(listOf(done(e, 60f to 8, 55f to 10)), mapOf(1L to hist(55f to 10, 50f to 10)))
        assertEquals(1, r.size)
        assertEquals(RecordKind.MAX_WEIGHT, r[0].kind)
        assertEquals(60f, r[0].value, 0f)
        assertEquals(55f, r[0].previousValue, 0f)
    }

    @Test fun equalOrLowerWeightIsNotARecord() {
        val e = ex(1)
        assertTrue(PersonalRecordDetector.detect(listOf(done(e, 55f to 8)), mapOf(1L to hist(55f to 10))).isEmpty())
    }

    @Test fun firstEverLogIsNotCalledARecord() {
        val e = ex(1)
        assertTrue(PersonalRecordDetector.detect(listOf(done(e, 60f to 8)), mapOf(1L to emptyList())).isEmpty())
        assertTrue(PersonalRecordDetector.detect(listOf(done(e, 60f to 8)), emptyMap()).isEmpty())
    }

    @Test fun bodyweightRepsRecordAndTimedExercisesSkipped() {
        val push = ex(1, equipment = "Bodyweight", type = TrackingType.BODYWEIGHT_REPS)
        val r = PersonalRecordDetector.detect(listOf(done(push, 0f to 22)), mapOf(1L to hist(0f to 20)))
        assertEquals(RecordKind.MAX_REPS, r.single().kind)
        val plank = ex(2, type = TrackingType.DURATION)
        assertTrue(PersonalRecordDetector.detect(listOf(done(plank, 0f to 1)), mapOf(2L to hist(0f to 1))).isEmpty())
    }

    @Test fun completionMessageReflectsEffort() {
        assertEquals(CompletionTone.PERSONAL_BEST, CompletionMessage.pick(1, true))
        assertEquals(CompletionTone.STRONG, CompletionMessage.pick(12, false))
        assertEquals(CompletionTone.SOLID, CompletionMessage.pick(4, false))
        assertEquals(CompletionTone.SHORT, CompletionMessage.pick(2, false))
    }

    // ---- beginner guide ----
    @Test fun beginnerContentExistsInBothLanguages() {
        val all = BeginnerGuide.glossary.flatMap { listOf(it.term, it.meaning) } +
            BeginnerGuide.topics.flatMap { listOf(it.title) + it.points } +
            listOf("CHEST", "BACK", "SHOULDERS", "BICEPS", "TRICEPS", "FOREARMS", "LEGS", "ABS", "CARDIO", "FULL_BODY", "UNKNOWN").map { BeginnerGuide.cueFor(it) }
        assertTrue(all.isNotEmpty())
        all.forEach { assertTrue(it.en.isNotBlank()); assertTrue(it.ur.isNotBlank()) }
        assertTrue(BeginnerGuide.topics.map { it.id }.containsAll(listOf("warmup", "cooldown", "weight", "form", "recovery", "safety")))
    }

    @Test fun languageSwitchPicksTheRightText() {
        val b = Bilingual("hello", "سلام")
        assertEquals("hello", b.get(CoachLanguage.ENGLISH))
        assertEquals("سلام", b.get(CoachLanguage.URDU))
        assertEquals(CoachLanguage.URDU, CoachLanguage.from("ur"))
        assertEquals(CoachLanguage.ENGLISH, CoachLanguage.from("fr"))
        assertTrue(BeginnerGuide.targetExplainer(3, 10).en.contains("10"))
    }

    // ---- navigation ----
    @Test fun coachRoutesAreRegisteredAndNotOpenableFromNotifications() {
        listOf(Routes.COACH, Routes.COACH_SESSION, Routes.COACH_SUMMARY, Routes.COACH_BEGINNER).forEach {
            assertTrue(it, Routes.all.contains(it))
            assertFalse(it, Routes.isNotificationTarget(it))
        }
        assertFalse(Routes.isNotificationTarget(Routes.coachSummary(5L)))
        assertEquals("coach_summary/5", Routes.coachSummary(5L))
    }
}
