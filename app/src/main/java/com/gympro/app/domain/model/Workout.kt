package com.gympro.app.domain.model

import com.gympro.app.domain.logic.ExerciseRecords
import kotlin.math.max

/** How an exercise is measured. Records are only ever compared within the same exercise (and tracking type). */
enum class TrackingType {
    WEIGHT_REPS, BODYWEIGHT_REPS, DURATION;

    companion object {
        fun from(value: String?): TrackingType = values().firstOrNull { it.name == value } ?: WEIGHT_REPS
    }
}

enum class SessionStatus {
    IN_PROGRESS, PAUSED, COMPLETED, CANCELLED;

    companion object {
        fun from(value: String?): SessionStatus = values().firstOrNull { it.name == value } ?: COMPLETED
    }
}

enum class ScheduleSource { PROGRAM, MANUAL }

data class Exercise(
    val id: Long,
    val slug: String?,
    val name: String,
    val nameUr: String?,
    val muscleGroup: String,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val difficulty: String,
    val instructions: List<String>,
    val formGuidance: List<String>,
    val commonMistakes: List<String>,
    val recommendedSets: Int,
    val recommendedReps: String,
    val restSeconds: Int,
    val trackingType: TrackingType,
    val mediaUri: String?,
    val isCustom: Boolean
)

data class PlanExercise(
    val id: Long,
    val exercise: Exercise,
    val orderIndex: Int,
    val targetSets: Int,
    val targetReps: Int, // seconds for DURATION exercises
    val targetWeightKg: Float?,
    val restSeconds: Int
)

data class WorkoutDay(val dayIndex: Int, val name: String, val isRest: Boolean, val exercises: List<PlanExercise>) {
    val isTrainingDay: Boolean get() = !isRest && exercises.isNotEmpty()
}

data class WorkoutPlan(
    val id: Long,
    val slug: String?,
    val name: String,
    val description: String?,
    val difficulty: String,
    val goal: String?,
    val isCustom: Boolean,
    val days: List<WorkoutDay>
) {
    val trainingDays: List<WorkoutDay> get() = days.filter { it.isTrainingDay }
}

data class PlanSummary(
    val id: Long,
    val name: String,
    val description: String?,
    val difficulty: String,
    val goal: String?,
    val isCustom: Boolean,
    val trainingDays: Int,
    val exerciseCount: Int
)

// ---- Saving plans (builder) ----
data class ExerciseDraft(val exerciseId: Long, val sets: Int, val reps: Int, val weightKg: Float?, val restSeconds: Int)
data class DayDraft(val dayIndex: Int, val name: String, val isRest: Boolean, val exercises: List<ExerciseDraft>)
data class PlanDraft(
    val id: Long = 0,
    val name: String,
    val description: String?,
    val difficulty: String,
    val goal: String?,
    val days: List<DayDraft>
)

// ---- Live session ----
data class SessionSet(
    val id: Long,
    val exerciseId: Long,
    val exerciseOrder: Int,
    val setNumber: Int,
    val targetReps: Int,
    val targetWeightKg: Float?,
    val reps: Int?,
    val weightKg: Float?,
    val durationSec: Int?,
    val isCompleted: Boolean,
    val isSkipped: Boolean,
    val restSeconds: Int
)

data class SessionExercise(val order: Int, val exercise: Exercise, val sets: List<SessionSet>) {
    val completedSets: Int get() = sets.count { it.isCompleted }
    val isSkipped: Boolean get() = sets.any { it.isSkipped }
    val isDone: Boolean get() = sets.isNotEmpty() && sets.all { it.isCompleted || it.isSkipped }
}

data class RestState(val durationSec: Int, val endsAt: Long?, val pausedRemainingMs: Long?) {
    val isRunning: Boolean get() = endsAt != null
    val isPaused: Boolean get() = endsAt == null && pausedRemainingMs != null
    fun remainingMs(now: Long): Long = when {
        endsAt != null -> max(0L, endsAt - now)
        pausedRemainingMs != null -> pausedRemainingMs
        else -> durationSec * 1000L
    }
}

data class ActiveSession(
    val id: Long,
    val name: String,
    val status: SessionStatus,
    val planId: Long?,
    val dayIndex: Int?,
    val startedAt: Long,
    val pausedAt: Long?,
    val pausedTotalMs: Long,
    val currentExerciseOrder: Int,
    val rest: RestState,
    val exercises: List<SessionExercise>
) {
    val isPaused: Boolean get() = status == SessionStatus.PAUSED
    val completedSetCount: Int get() = exercises.sumOf { it.completedSets }

    /** Active time only: time spent paused is excluded. */
    fun elapsedMs(now: Long): Long = max(0L, (pausedAt ?: now) - startedAt - pausedTotalMs)
}

sealed interface FinishResult {
    data class Finished(val sessionId: Long) : FinishResult
    /** Nothing was logged, so there is nothing to save to history. */
    object NothingLogged : FinishResult
    object NoActiveSession : FinishResult
}

// ---- History ----
data class HistoryItem(
    val sessionId: Long,
    val name: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Int,
    val exercisesCompleted: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolumeKg: Float
)

data class SessionDetailExercise(val exercise: Exercise, val sets: List<SessionSet>)
data class SessionDetail(val summary: HistoryItem, val exercises: List<SessionDetailExercise>)

// ---- Calendar ----
data class ScheduledWorkout(
    val id: Long,
    val epochDay: Long,
    val planId: Long,
    val dayIndex: Int,
    val title: String,
    val source: ScheduleSource,
    val sessionId: Long?,
    val reminderMinutes: Int? = null,
    val note: String? = null
) {
    val isCompleted: Boolean get() = sessionId != null
}

// ---- Records ----
data class ExerciseWithRecords(val exercise: Exercise, val records: ExerciseRecords)
