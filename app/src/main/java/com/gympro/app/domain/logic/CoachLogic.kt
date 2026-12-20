package com.gympro.app.domain.logic

import com.gympro.app.domain.model.ActiveSession
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.PlanExercise
import com.gympro.app.domain.model.SessionDetailExercise
import com.gympro.app.domain.model.TrackingType

// ------------------------------------------------------------------ progress of a live session

/** Numbers shown on the coach dashboard and above the guided exercise. Pure data, unit-testable. */
data class CoachProgress(
    val totalExercises: Int,
    val completedExercises: Int,
    val skippedExercises: Int,
    val totalSets: Int,
    val completedSets: Int,
    val estimatedRemainingMinutes: Int
) {
    /** 0f..1f share of the sets that are still part of the workout. */
    val fraction: Float get() = if (totalSets <= 0) 0f else (completedSets.toFloat() / totalSets).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100f).toInt()
}

object CoachProgressCalculator {
    /** Rough time for one set of a rep-based exercise (the lifting itself, without rest). */
    const val WORK_SECONDS_PER_SET = 40

    fun compute(session: ActiveSession): CoachProgress {
        val exercises = session.exercises
        // An exercise the user skipped without doing any set does not count as something left to do.
        val skipped = exercises.count { it.isSkipped && it.completedSets == 0 }
        val relevantSets = exercises.flatMap { it.sets }.filter { it.isCompleted || !it.isSkipped }
        val remaining = relevantSets.filter { !it.isCompleted }
        val remainingSeconds = remaining.sumOf { WORK_SECONDS_PER_SET + it.restSeconds.coerceAtLeast(0) }
        return CoachProgress(
            totalExercises = exercises.size,
            completedExercises = exercises.count { it.isDone && it.completedSets > 0 },
            skippedExercises = skipped,
            totalSets = relevantSets.size,
            completedSets = relevantSets.count { it.isCompleted },
            estimatedRemainingMinutes = ceilMinutes(remainingSeconds)
        )
    }
}

object WorkoutEstimator {
    /** Planned duration of a plan day: work time plus the rest between sets (no rest after the very last set). */
    fun estimateMinutes(exercises: List<PlanExercise>): Int {
        var seconds = 0
        exercises.forEach { e ->
            val work = if (e.exercise.trackingType == TrackingType.DURATION) e.targetReps.coerceIn(10, 3600)
            else CoachProgressCalculator.WORK_SECONDS_PER_SET
            seconds += e.targetSets.coerceAtLeast(0) * (work + e.restSeconds.coerceAtLeast(0))
        }
        exercises.lastOrNull()?.let { seconds -= it.restSeconds.coerceAtLeast(0) }
        return if (exercises.isEmpty()) 0 else ceilMinutes(seconds.coerceAtLeast(0)).coerceAtLeast(1)
    }
}

private fun ceilMinutes(seconds: Int): Int = (seconds + 59) / 60

// ------------------------------------------------------------------ default targets for an exercise

object ExerciseTargets {
    /** First number of a range like "8-12" (reps), or seconds for timed exercises ("45 sec", "15-30 min"). */
    fun defaultTarget(type: TrackingType, recommendedReps: String): Int {
        val n = recommendedReps.trim().takeWhile { it.isDigit() }.toIntOrNull()
        return if (type == TrackingType.DURATION) {
            val base = n ?: 30
            if (recommendedReps.contains("min", ignoreCase = true)) base * 60 else base
        } else {
            n ?: 10
        }
    }
}

// ------------------------------------------------------------------ exercise replacement

enum class EquipmentKind { BODYWEIGHT, DUMBBELL, BARBELL, MACHINE, OTHER }

object EquipmentClassifier {
    /**
     * The seed library stores equipment as free text ("Dumbbells, Bench", "Dumbbell or Barbell"), so equipment is matched by
     * keyword. An exercise can need one of several kinds ("or"); a missing value means no equipment is needed.
     */
    fun kinds(equipment: String?): Set<EquipmentKind> {
        val text = equipment?.trim()?.lowercase().orEmpty()
        if (text.isEmpty()) return setOf(EquipmentKind.BODYWEIGHT)
        val found = linkedSetOf<EquipmentKind>()
        if (listOf("bodyweight", "pull-up", "parallel bars", "jump rope", "outdoors").any { text.contains(it) }) found += EquipmentKind.BODYWEIGHT
        if (listOf("dumbbell", "kettlebell").any { text.contains(it) }) found += EquipmentKind.DUMBBELL
        if (listOf("barbell", "ez bar", "squat rack").any { text.contains(it) }) found += EquipmentKind.BARBELL
        if (listOf("machine", "cable", "pec deck", "treadmill", "bike").any { text.contains(it) }) found += EquipmentKind.MACHINE
        if (found.isEmpty()) found += EquipmentKind.OTHER
        return found
    }
}

data class ReplacementOptions(
    /** Empty = any equipment. Otherwise the candidate must be doable with at least one of these. */
    val equipment: Set<EquipmentKind> = emptySet(),
    val beginnerFriendlyOnly: Boolean = false
)

object ExerciseReplacementEngine {
    private fun level(difficulty: String): Int = when (difficulty.uppercase()) {
        "BEGINNER" -> 0
        "INTERMEDIATE" -> 1
        else -> 2
    }

    /**
     * Same primary muscle group as [current], never the exercise itself or one already in the workout, filtered by the
     * equipment the user has, and ranked: similar difficulty first, then the same kind of tracking (reps vs timed), then
     * shared equipment, then name.
     */
    fun candidates(
        current: Exercise,
        library: List<Exercise>,
        excludeIds: Set<Long>,
        options: ReplacementOptions = ReplacementOptions()
    ): List<Exercise> {
        val currentKinds = EquipmentClassifier.kinds(current.equipment)
        return library
            .asSequence()
            .filter { it.id != current.id && it.id !in excludeIds && it.muscleGroup == current.muscleGroup }
            .filter { !options.beginnerFriendlyOnly || level(it.difficulty) == 0 }
            .filter { options.equipment.isEmpty() || EquipmentClassifier.kinds(it.equipment).any { k -> k in options.equipment } }
            .sortedWith(
                compareBy<Exercise> { kotlin.math.abs(level(it.difficulty) - level(current.difficulty)) }
                    .thenBy { if (it.trackingType == current.trackingType) 0 else 1 }
                    .thenBy { if (EquipmentClassifier.kinds(it.equipment).any { k -> k in currentKinds }) 0 else 1 }
                    .thenBy { it.name.lowercase() }
            )
            .toList()
    }
}

// ------------------------------------------------------------------ safety

enum class SymptomKind { PAIN, DIZZINESS, CHEST_OR_BREATHING, OTHER_UNUSUAL }

/** How strongly the app advises stopping. Ordered from mildest to strongest. */
enum class SafetyLevel { STOP_EXERCISE, STOP_WORKOUT, GET_HELP }

/**
 * Deliberately conservative and never a diagnosis: whatever the user reports, the advice is to stop that exercise, and for
 * dizziness or chest / breathing symptoms to stop the whole workout (and for the latter to get medical help).
 */
object SafetyAdvisor {
    fun levelFor(symptom: SymptomKind): SafetyLevel = when (symptom) {
        SymptomKind.PAIN, SymptomKind.OTHER_UNUSUAL -> SafetyLevel.STOP_EXERCISE
        SymptomKind.DIZZINESS -> SafetyLevel.STOP_WORKOUT
        SymptomKind.CHEST_OR_BREATHING -> SafetyLevel.GET_HELP
    }
}

object LoadSafety {
    const val MAX_JUMP_FRACTION = 0.15f
    const val MIN_JUMP_KG = 2.5f

    /**
     * True when [enteredKg] is clearly heavier than anything the user has lifted for this exercise before
     * ([previousBestKg], null when there is no history), both by percentage and by an absolute amount.
     * Only used to ask "are you sure?"; it never blocks a set.
     */
    fun isBigJump(enteredKg: Float?, previousBestKg: Float?): Boolean {
        if (enteredKg == null || previousBestKg == null || previousBestKg <= 0f) return false
        return enteredKg > previousBestKg * (1f + MAX_JUMP_FRACTION) && enteredKg - previousBestKg >= MIN_JUMP_KG
    }
}

// ------------------------------------------------------------------ completion: personal records & message

enum class RecordKind { MAX_WEIGHT, MAX_REPS }

data class NewRecord(
    val exercise: Exercise,
    val kind: RecordKind,
    val value: Float,
    val reps: Int,
    val previousValue: Float
)

object PersonalRecordDetector {
    /**
     * [history] holds, per exercise id, the sets of earlier completed sessions (newest first, as returned by
     * WorkoutRepository.previousPerformance). A record needs a baseline: the very first time an exercise is logged is not
     * called a record, and timed exercises are not compared here.
     */
    fun detect(done: List<SessionDetailExercise>, history: Map<Long, List<SessionPerformance>>): List<NewRecord> {
        val out = ArrayList<NewRecord>()
        for (item in done) {
            val exercise = item.exercise
            if (exercise.trackingType == TrackingType.DURATION) continue
            val previous = history[exercise.id].orEmpty().flatMap { it.sets }
            if (previous.isEmpty()) continue
            val sets = item.sets.filter { it.isCompleted && (it.reps ?: 0) > 0 }
            if (sets.isEmpty()) continue

            val loaded = sets.filter { (it.weightKg ?: 0f) > 0f }
            val previousMaxWeight = previous.maxOfOrNull { it.weightKg } ?: 0f
            if (loaded.isNotEmpty() && previousMaxWeight > 0f) {
                val best = loaded.maxWithOrNull(compareBy<com.gympro.app.domain.model.SessionSet> { it.weightKg ?: 0f }.thenBy { it.reps ?: 0 })!!
                val weight = best.weightKg ?: 0f
                if (weight > previousMaxWeight + 0.001f) {
                    out += NewRecord(exercise, RecordKind.MAX_WEIGHT, weight, best.reps ?: 0, previousMaxWeight)
                    continue
                }
            }
            val bodyweight = sets.filter { (it.weightKg ?: 0f) <= 0f }
            val previousMaxReps = previous.filter { it.weightKg <= 0f }.maxOfOrNull { it.reps } ?: 0
            if (bodyweight.isNotEmpty() && previousMaxReps > 0) {
                val reps = bodyweight.maxOf { it.reps ?: 0 }
                if (reps > previousMaxReps) out += NewRecord(exercise, RecordKind.MAX_REPS, reps.toFloat(), reps, previousMaxReps.toFloat())
            }
        }
        return out
    }
}

enum class CompletionTone { PERSONAL_BEST, STRONG, SOLID, SHORT }

object CompletionMessage {
    fun pick(totalSets: Int, hasRecord: Boolean): CompletionTone = when {
        hasRecord -> CompletionTone.PERSONAL_BEST
        totalSets >= 12 -> CompletionTone.STRONG
        totalSets >= 4 -> CompletionTone.SOLID
        else -> CompletionTone.SHORT
    }
}
