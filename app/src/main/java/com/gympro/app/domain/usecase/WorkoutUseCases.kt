package com.gympro.app.domain.usecase

import com.gympro.app.domain.logic.OverloadSuggestion
import com.gympro.app.domain.logic.ProgressionEngine
import com.gympro.app.domain.logic.SessionPerformance
import com.gympro.app.domain.logic.TrainingStats
import com.gympro.app.domain.logic.TrainingStatsCalculator
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.FitnessPreferencesRepository
import com.gympro.app.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.ZoneId
import javax.inject.Inject

// ---- library & plans ----
class ObserveExercisesUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke(muscleKey: String?, query: String) = repo.observeExercises(muscleKey, query)
}

class ObserveExerciseUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke(id: Long) = repo.observeExercise(id)
}

class ObservePlansUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke() = repo.observePlans()
}

class ObservePlanUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke(id: Long) = repo.observePlan(id)
}

class GetPlanUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(id: Long) = repo.getPlan(id)
}

/** Validates before saving so the builder can never persist an empty or nameless workout. */
class SavePlanUseCase @Inject constructor(private val repo: WorkoutRepository) {
    sealed interface Result {
        data class Saved(val planId: Long) : Result
        object NameMissing : Result
        object NoExercises : Result
    }

    suspend operator fun invoke(draft: PlanDraft): Result {
        if (draft.name.isBlank()) return Result.NameMissing
        if (draft.days.none { !it.isRest && it.exercises.isNotEmpty() }) return Result.NoExercises
        return Result.Saved(repo.savePlan(draft.copy(name = draft.name.trim())))
    }
}

class DuplicatePlanUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(planId: Long, newName: String) = repo.duplicatePlan(planId, newName)
}

class DeletePlanUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(planId: Long) = repo.deletePlan(planId)
}

// ---- calendar ----
class ObserveScheduledWorkoutsUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke(fromEpochDay: Long, toEpochDay: Long) = repo.observeScheduled(fromEpochDay, toEpochDay)
}

class ObserveProgramRangeUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke() = repo.observeProgramRange()
}

class FollowProgramUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(planId: Long, startEpochDay: Long, weeks: Int = 12) = repo.followProgram(planId, startEpochDay, weeks)
}

class ScheduleWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(planId: Long, dayIndex: Int, epochDay: Long) = repo.scheduleWorkout(planId, dayIndex, epochDay)
}

class RescheduleWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(id: Long, epochDay: Long) = repo.moveScheduled(id, epochDay)
}

class RemoveScheduledWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(id: Long) = repo.removeScheduled(id)
}

// ---- session lifecycle ----
class ObserveActiveWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke() = repo.observeActiveSession()
}

class StartWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(planId: Long, dayIndex: Int, scheduledId: Long? = null) = repo.startSession(planId, dayIndex, scheduledId)
}

class PauseWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, now: Long) = repo.pauseSession(sessionId, now)
}

class ResumeWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, now: Long) = repo.resumeSession(sessionId, now)
}

class FinishWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, now: Long) = repo.finishSession(sessionId, now)
}

class CancelWorkoutUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, now: Long) = repo.cancelSession(sessionId, now)
}

class SelectExerciseUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, order: Int) = repo.setCurrentExercise(sessionId, order)
}

class SkipExerciseUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, order: Int, skipped: Boolean) = repo.skipExercise(sessionId, order, skipped)
}

// ---- sets ----
class RecordSetUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend fun complete(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?, now: Long) =
        repo.completeSet(setId, reps, weightKg, durationSec, now)
    suspend fun undo(setId: Long) = repo.undoSet(setId)
    suspend fun saveDraft(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?) =
        repo.saveSetDraft(setId, reps, weightKg, durationSec)
    suspend fun add(sessionId: Long, exerciseOrder: Int) = repo.addSet(sessionId, exerciseOrder)
    suspend fun remove(setId: Long) = repo.removeSet(setId)
}

// ---- rest timer ----
class RestTimerUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend fun setDuration(sessionId: Long, seconds: Int) = repo.setRestDuration(sessionId, seconds)
    suspend fun start(sessionId: Long, seconds: Int, now: Long) = repo.startRest(sessionId, seconds, now)
    suspend fun pause(sessionId: Long, now: Long) = repo.pauseRest(sessionId, now)
    suspend fun resume(sessionId: Long, now: Long) = repo.resumeRest(sessionId, now)
    suspend fun reset(sessionId: Long) = repo.resetRest(sessionId)
    suspend fun clear(sessionId: Long) = repo.clearRest(sessionId)
}

// ---- history, records, overload ----
class ObserveWorkoutHistoryUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke() = repo.observeHistory()
}

class ObserveSessionDetailUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke(sessionId: Long) = repo.observeSessionDetail(sessionId)
}

class ObservePersonalRecordsUseCase @Inject constructor(private val repo: WorkoutRepository) {
    operator fun invoke() = repo.observePersonalRecords()
}

/** Frequency and consistency, measured against the user's weekly goal from onboarding when they set one. */
class ObserveTrainingStatsUseCase @Inject constructor(
    private val repo: WorkoutRepository,
    private val prefs: FitnessPreferencesRepository
) {
    operator fun invoke(): Flow<TrainingStats> =
        combine(repo.observeHistory(), prefs.preferences) { history, p ->
            TrainingStatsCalculator.compute(history.map { it.startedAt }, p.workoutDaysPerWeek, ZoneId.systemDefault(), System.currentTimeMillis())
        }
}

class PreviousPerformance(val sessions: List<SessionPerformance>, val suggestion: OverloadSuggestion?)

/** Previous sessions for an exercise plus an optional (never automatic) overload suggestion. */
class GetPreviousPerformanceUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(exercise: Exercise, currentSessionId: Long, targetSets: Int, targetReps: Int): PreviousPerformance {
        val history = repo.previousPerformance(exercise.id, currentSessionId, limit = 3)
        val suggestion = ProgressionEngine.suggest(exercise.trackingType, history, targetSets, targetReps)
        return PreviousPerformance(history, suggestion)
    }
}

// ---- coach mode ----
class ReplaceSessionExerciseUseCase @Inject constructor(private val repo: WorkoutRepository) {
    suspend operator fun invoke(sessionId: Long, exerciseOrder: Int, newExerciseId: Long) =
        repo.replaceSessionExercise(sessionId, exerciseOrder, newExerciseId)
}
