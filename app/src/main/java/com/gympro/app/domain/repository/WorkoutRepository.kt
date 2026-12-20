package com.gympro.app.domain.repository

import com.gympro.app.domain.logic.SessionPerformance
import com.gympro.app.domain.model.*
import kotlinx.coroutines.flow.Flow

/** Single entry point to everything workout related. All data is local (Room); nothing here needs a network. */
interface WorkoutRepository {
    // ---- exercise library ----
    fun observeExercises(muscleKey: String?, query: String): Flow<List<Exercise>>
    fun observeExercise(id: Long): Flow<Exercise?>

    // ---- plans / custom workouts ----
    fun observePlans(): Flow<List<PlanSummary>>
    fun observePlan(id: Long): Flow<WorkoutPlan?>
    suspend fun getPlan(id: Long): WorkoutPlan?
    /** Creates (id == 0) or fully replaces a plan, its days and its exercises. Returns the plan id. */
    suspend fun savePlan(draft: PlanDraft): Long
    suspend fun duplicatePlan(planId: Long, newName: String): Long
    /** Only custom plans can be deleted; returns false for built-in programs. */
    suspend fun deletePlan(planId: Long): Boolean

    // ---- scheduling / calendar ----
    fun observeScheduled(fromEpochDay: Long, toEpochDay: Long): Flow<List<ScheduledWorkout>>
    fun observeProgramRange(): Flow<LongRange?>
    /** Replaces the upcoming program schedule with [planId]'s weekly template, starting at [startEpochDay]. */
    suspend fun followProgram(planId: Long, startEpochDay: Long, weeks: Int)
    suspend fun scheduleWorkout(planId: Long, dayIndex: Int, epochDay: Long): Long
    suspend fun moveScheduled(id: Long, epochDay: Long)
    suspend fun removeScheduled(id: Long)

    // ---- active session ----
    fun observeActiveSession(): Flow<ActiveSession?>
    /** Starts a session for a plan day, or returns the id of the session that is already active. */
    suspend fun startSession(planId: Long, dayIndex: Int, scheduledId: Long?): Long
    suspend fun saveSetDraft(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?)
    /** Returns false when the values are not a valid completed set (e.g. 0 reps). */
    suspend fun completeSet(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?, now: Long): Boolean
    suspend fun undoSet(setId: Long)
    suspend fun addSet(sessionId: Long, exerciseOrder: Int)
    suspend fun removeSet(setId: Long)
    suspend fun skipExercise(sessionId: Long, exerciseOrder: Int, skipped: Boolean)
    suspend fun setCurrentExercise(sessionId: Long, exerciseOrder: Int)
    /**
     * Coach mode: swaps the exercise in slot [exerciseOrder] for [newExerciseId] (its own recommended sets / reps / rest, the user's
     * last weights pre-filled). Only allowed while no set of that slot has been completed and the session is active; returns false otherwise.
     */
    suspend fun replaceSessionExercise(sessionId: Long, exerciseOrder: Int, newExerciseId: Long): Boolean
    suspend fun pauseSession(sessionId: Long, now: Long)
    suspend fun resumeSession(sessionId: Long, now: Long)
    suspend fun finishSession(sessionId: Long, now: Long): FinishResult
    suspend fun cancelSession(sessionId: Long, now: Long)

    // ---- rest timer (persisted with the session) ----
    /** Chooses the rest length without starting the timer. */
    suspend fun setRestDuration(sessionId: Long, seconds: Int)
    suspend fun startRest(sessionId: Long, seconds: Int, now: Long)
    suspend fun pauseRest(sessionId: Long, now: Long)
    suspend fun resumeRest(sessionId: Long, now: Long)
    suspend fun resetRest(sessionId: Long)
    /** Clears an elapsed timer (keeps the chosen duration). */
    suspend fun clearRest(sessionId: Long)

    // ---- history / records / overload ----
    fun observeHistory(): Flow<List<HistoryItem>>
    fun observeSessionDetail(sessionId: Long): Flow<SessionDetail?>
    fun observePersonalRecords(): Flow<List<ExerciseWithRecords>>
    /** Completed sessions of [exerciseId] before [excludeSessionId], newest first. */
    suspend fun previousPerformance(exerciseId: Long, excludeSessionId: Long, limit: Int): List<SessionPerformance>
}
