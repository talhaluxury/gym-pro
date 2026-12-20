package com.gympro.app.data.repository

import androidx.room.withTransaction
import com.gympro.app.data.local.dao.*
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.*
import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.max

class WorkoutRepositoryImpl @Inject constructor(
    private val db: GymProDatabase,
    private val exercises: ExerciseDao,
    private val plans: WorkoutPlanDao,
    private val planExercises: PlanExerciseDao,
    private val days: WorkoutDayDao,
    private val sessions: WorkoutSessionDao,
    private val sets: WorkoutSetDao,
    private val history: WorkoutHistoryDao,
    private val scheduled: ScheduledWorkoutDao
) : WorkoutRepository {

    // ------------------------------------------------------------------ library

    override fun observeExercises(muscleKey: String?, query: String): Flow<List<Exercise>> =
        exercises.observeFiltered(muscleKey, query.trim()).map { list -> list.map { it.toDomain() } }

    override fun observeExercise(id: Long): Flow<Exercise?> = exercises.observeById(id).map { it?.toDomain() }

    // ------------------------------------------------------------------ plans

    override fun observePlans(): Flow<List<PlanSummary>> =
        combine(plans.observeAll(), days.observeAll(), planExercises.observeAll()) { planList, dayList, exerciseList ->
            planList.map { plan ->
                val planDays = dayList.filter { it.planId == plan.id && !it.isRest }
                val planItems = exerciseList.filter { it.planId == plan.id }
                val trainingDays = planDays.count { d -> planItems.any { it.dayIndex == d.dayIndex } }
                PlanSummary(
                    id = plan.id, name = plan.name, description = plan.description, difficulty = plan.difficulty,
                    goal = plan.goal, isCustom = plan.isCustom, trainingDays = trainingDays, exerciseCount = planItems.size
                )
            }
        }

    override fun observePlan(id: Long): Flow<WorkoutPlan?> =
        combine(plans.observeById(id), days.observeForPlan(id), planExercises.observeForPlan(id), exercises.observeAll()) { plan, dayList, items, library ->
            plan?.let { buildPlan(it, dayList, items, library.associateBy { e -> e.id }) }
        }

    override suspend fun getPlan(id: Long): WorkoutPlan? {
        val plan = plans.getById(id) ?: return null
        val library = exercises.getAll().associateBy { it.id }
        return buildPlan(plan, days.getForPlan(id), planExercises.getForPlan(id), library)
    }

    private fun buildPlan(
        plan: WorkoutPlanEntity,
        dayList: List<WorkoutDayEntity>,
        items: List<PlanExerciseEntity>,
        library: Map<Long, ExerciseEntity>
    ): WorkoutPlan = WorkoutPlan(
        id = plan.id, slug = plan.slug, name = plan.name, description = plan.description, difficulty = plan.difficulty,
        goal = plan.goal, isCustom = plan.isCustom,
        days = dayList.sortedBy { it.dayIndex }.map { day ->
            WorkoutDay(
                dayIndex = day.dayIndex, name = day.name, isRest = day.isRest,
                exercises = items.filter { it.dayIndex == day.dayIndex }.sortedBy { it.orderIndex }.mapNotNull { item ->
                    library[item.exerciseId]?.let { ex ->
                        PlanExercise(
                            id = item.id, exercise = ex.toDomain(), orderIndex = item.orderIndex, targetSets = item.targetSets,
                            targetReps = item.targetReps, targetWeightKg = item.targetWeightKg, restSeconds = item.restSeconds
                        )
                    }
                }
            )
        }
    )

    override suspend fun savePlan(draft: PlanDraft): Long = db.withTransaction {
        val planId: Long
        if (draft.id == 0L) {
            planId = plans.insert(
                WorkoutPlanEntity(name = draft.name, description = draft.description, difficulty = draft.difficulty, isCustom = true, goal = draft.goal)
            )
        } else {
            val existing = plans.getById(draft.id) ?: error("Plan ${draft.id} does not exist")
            plans.update(existing.copy(name = draft.name, description = draft.description, difficulty = draft.difficulty, goal = draft.goal))
            planId = draft.id
            days.deleteForPlan(planId)
            planExercises.deleteForPlan(planId)
        }
        days.insertAll(draft.days.map { WorkoutDayEntity(planId = planId, dayIndex = it.dayIndex, name = it.name, isRest = it.isRest) })
        planExercises.insertAll(
            draft.days.filter { !it.isRest }.flatMap { day ->
                day.exercises.mapIndexed { index, e ->
                    PlanExerciseEntity(
                        planId = planId, exerciseId = e.exerciseId, dayIndex = day.dayIndex, orderIndex = index,
                        targetSets = e.sets, targetReps = e.reps, targetWeightKg = e.weightKg, restSeconds = e.restSeconds
                    )
                }
            }
        )
        planId
    }

    override suspend fun duplicatePlan(planId: Long, newName: String): Long {
        val source = getPlan(planId) ?: error("Plan $planId does not exist")
        return savePlan(
            PlanDraft(
                name = newName, description = source.description, difficulty = source.difficulty, goal = source.goal,
                days = source.days.map { day ->
                    DayDraft(
                        day.dayIndex, day.name, day.isRest,
                        day.exercises.map { ExerciseDraft(it.exercise.id, it.targetSets, it.targetReps, it.targetWeightKg, it.restSeconds) }
                    )
                }
            )
        )
    }

    override suspend fun deletePlan(planId: Long): Boolean {
        val plan = plans.getById(planId) ?: return false
        if (!plan.isCustom) return false
        plans.deleteById(planId) // days, plan exercises and schedule cascade; past sessions keep their data (planId -> null)
        return true
    }

    // ------------------------------------------------------------------ calendar

    override fun observeScheduled(fromEpochDay: Long, toEpochDay: Long): Flow<List<ScheduledWorkout>> =
        scheduled.observeBetween(fromEpochDay, toEpochDay).map { list -> list.map { it.toDomain() } }

    override fun observeProgramRange(): Flow<LongRange?> = scheduled.observeProgramRange().map { r ->
        if (r.firstDay != null && r.lastDay != null) r.firstDay..r.lastDay else null
    }.distinctUntilChanged()

    override suspend fun followProgram(planId: Long, startEpochDay: Long, weeks: Int) = db.withTransaction {
        val plan = getPlan(planId) ?: error("Plan $planId does not exist")
        scheduled.deleteUpcomingProgramEntries(startEpochDay)
        val startWeekday = LocalDate.ofEpochDay(startEpochDay).dayOfWeek.value - 1 // Monday = 0
        val entries = ArrayList<ScheduledWorkoutEntity>()
        for (offset in 0 until weeks * 7) {
            val epochDay = startEpochDay + offset
            val dayIndex = (startWeekday + offset) % 7
            val day = plan.days.firstOrNull { it.dayIndex == dayIndex } ?: continue
            if (!day.isTrainingDay) continue
            entries += ScheduledWorkoutEntity(
                epochDay = epochDay, planId = planId, dayIndex = dayIndex,
                title = sessionTitle(plan, day), source = ScheduleSource.PROGRAM.name
            )
        }
        scheduled.insertAll(entries)
    }

    override suspend fun scheduleWorkout(planId: Long, dayIndex: Int, epochDay: Long): Long {
        val plan = getPlan(planId) ?: error("Plan $planId does not exist")
        val day = plan.days.firstOrNull { it.dayIndex == dayIndex && it.isTrainingDay } ?: error("Day $dayIndex has no workout")
        return scheduled.insert(
            ScheduledWorkoutEntity(epochDay = epochDay, planId = planId, dayIndex = dayIndex, title = sessionTitle(plan, day), source = ScheduleSource.MANUAL.name)
        )
    }

    override suspend fun moveScheduled(id: Long, epochDay: Long) {
        val entry = scheduled.getById(id) ?: return
        if (entry.sessionId == null) scheduled.move(id, epochDay) // completed workouts stay on the day they happened
    }

    override suspend fun removeScheduled(id: Long) = scheduled.deleteById(id)

    private fun sessionTitle(plan: WorkoutPlan, day: WorkoutDay): String =
        if (plan.days.count { it.isTrainingDay } <= 1 || day.name.isBlank()) plan.name else "${plan.name} · ${day.name}"

    // ------------------------------------------------------------------ active session

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActiveSession(): Flow<ActiveSession?> =
        sessions.observeActive().flatMapLatest { session ->
            if (session == null) flowOf(null)
            else combine(sets.observeOrderedForSession(session.id), exercises.observeAll()) { setList, library ->
                buildActive(session, setList, library.associateBy { it.id })
            }
        }

    private fun buildActive(s: WorkoutSessionEntity, setList: List<WorkoutSetEntity>, library: Map<Long, ExerciseEntity>): ActiveSession {
        val grouped = setList.groupBy { it.exerciseOrder }.toSortedMap()
        val items = grouped.mapNotNull { (order, list) ->
            val exercise = library[list.first().exerciseId] ?: return@mapNotNull null
            SessionExercise(order, exercise.toDomain(), list.sortedBy { it.setNumber }.map { it.toDomain() })
        }
        return ActiveSession(
            id = s.id, name = s.name, status = SessionStatus.from(s.status), planId = s.planId, dayIndex = s.dayIndex,
            startedAt = s.startedAt, pausedAt = s.pausedAt, pausedTotalMs = s.pausedTotalMs,
            currentExerciseOrder = s.currentExerciseOrder,
            rest = RestState(s.restDurationSec, s.restEndsAt, s.restRemainingMs),
            exercises = items
        )
    }

    override suspend fun startSession(planId: Long, dayIndex: Int, scheduledId: Long?): Long = db.withTransaction {
        sessions.getActive()?.let { return@withTransaction it.id } // never run two sessions at once
        val plan = getPlan(planId) ?: error("Plan $planId does not exist")
        val day = plan.days.firstOrNull { it.dayIndex == dayIndex && it.isTrainingDay } ?: error("Day $dayIndex has no exercises")
        val now = System.currentTimeMillis()
        val sessionId = sessions.insert(
            WorkoutSessionEntity(
                planId = planId, startedAt = now, name = sessionTitle(plan, day), status = SessionStatus.IN_PROGRESS.name,
                dayIndex = dayIndex, scheduledId = scheduledId, restDurationSec = day.exercises.first().restSeconds
            )
        )
        val rows = ArrayList<WorkoutSetEntity>()
        day.exercises.forEachIndexed { order, planned ->
            // Pre-fill with the user's own previous weights. Never increased automatically.
            val lastId = sets.recentSessionIdsForExercise(planned.exercise.id, sessionId, 1).firstOrNull()
            val previous = lastId?.let { sets.completedForExercise(it, planned.exercise.id) } ?: emptyList()
            for (n in 1..planned.targetSets) {
                val prefill = planned.targetWeightKg
                    ?: previous.getOrNull(n - 1)?.weightKg
                    ?: previous.lastOrNull()?.weightKg
                rows += WorkoutSetEntity(
                    sessionId = sessionId, exerciseId = planned.exercise.id, setNumber = n, exerciseOrder = order,
                    targetReps = planned.targetReps, targetWeightKg = prefill, restSeconds = planned.restSeconds
                )
            }
        }
        sets.insertAll(rows)
        sessionId
    }

    override suspend fun saveSetDraft(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?) =
        sets.saveDraft(setId, reps, weightKg, durationSec)

    override suspend fun completeSet(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?, now: Long): Boolean =
        db.withTransaction {
            val set = sets.getById(setId) ?: return@withTransaction false
            val session = sessions.getById(set.sessionId) ?: return@withTransaction false
            if (session.status != SessionStatus.IN_PROGRESS.name) return@withTransaction false // paused / finished
            val type = TrackingType.from(exercises.getById(set.exerciseId)?.trackingType)
            val valid = if (type == TrackingType.DURATION) (durationSec ?: 0) > 0 else (reps ?: 0) > 0
            if (!valid || (weightKg ?: 0f) < 0f) return@withTransaction false
            sets.update(
                set.copy(
                    reps = if (type == TrackingType.DURATION) null else reps,
                    weightKg = weightKg?.takeIf { it > 0f },
                    durationSec = if (type == TrackingType.DURATION) durationSec else null,
                    isCompleted = true, isSkipped = false, completedAt = now
                )
            )
            true
        }

    override suspend fun undoSet(setId: Long) {
        val set = sets.getById(setId) ?: return
        if (sessions.getById(set.sessionId)?.status != SessionStatus.IN_PROGRESS.name) return
        sets.update(set.copy(isCompleted = false, completedAt = null)) // values stay as an editable draft
    }

    override suspend fun addSet(sessionId: Long, exerciseOrder: Int) = db.withTransaction {
        val existing = sets.getOrderedForSession(sessionId).filter { it.exerciseOrder == exerciseOrder }
        val last = existing.lastOrNull() ?: return@withTransaction
        sets.insert(
            last.copy(
                id = 0, setNumber = last.setNumber + 1, reps = null, weightKg = null, durationSec = null,
                isCompleted = false, isSkipped = false, completedAt = null,
                targetWeightKg = last.weightKg ?: last.targetWeightKg
            )
        )
        Unit
    }

    override suspend fun removeSet(setId: Long) = db.withTransaction {
        val set = sets.getById(setId) ?: return@withTransaction
        if (set.isCompleted) return@withTransaction
        val siblings = sets.getOrderedForSession(set.sessionId).filter { it.exerciseOrder == set.exerciseOrder }
        if (siblings.size <= 1) return@withTransaction // an exercise keeps at least one set; use Skip instead
        sets.deleteIfIncomplete(setId)
        siblings.filter { it.id != setId }.forEachIndexed { index, s ->
            if (s.setNumber != index + 1) sets.update(s.copy(setNumber = index + 1))
        }
    }

    override suspend fun skipExercise(sessionId: Long, exerciseOrder: Int, skipped: Boolean) =
        sets.setSkipped(sessionId, exerciseOrder, skipped)

    override suspend fun setCurrentExercise(sessionId: Long, exerciseOrder: Int) {
        val s = sessions.getById(sessionId) ?: return
        if (s.currentExerciseOrder != exerciseOrder) sessions.update(s.copy(currentExerciseOrder = exerciseOrder))
    }

    override suspend fun replaceSessionExercise(sessionId: Long, exerciseOrder: Int, newExerciseId: Long): Boolean = db.withTransaction {
        val session = sessions.getById(sessionId) ?: return@withTransaction false
        if (session.status != SessionStatus.IN_PROGRESS.name && session.status != SessionStatus.PAUSED.name) return@withTransaction false
        val all = sets.getOrderedForSession(sessionId)
        val slot = all.filter { it.exerciseOrder == exerciseOrder }
        if (slot.isEmpty() || slot.any { it.isCompleted }) return@withTransaction false
        // the replacement must be a different exercise that is not already part of this workout
        if (all.any { it.exerciseId == newExerciseId }) return@withTransaction false
        val replacement = exercises.getById(newExerciseId) ?: return@withTransaction false

        val type = TrackingType.from(replacement.trackingType)
        val target = ExerciseTargets.defaultTarget(type, replacement.recommendedReps)
        val lastId = sets.recentSessionIdsForExercise(replacement.id, sessionId, 1).firstOrNull()
        val previous = lastId?.let { sets.completedForExercise(it, replacement.id) } ?: emptyList()

        sets.deleteIncompleteForOrder(sessionId, exerciseOrder)
        sets.insertAll(
            (1..replacement.recommendedSets.coerceAtLeast(1)).map { n ->
                WorkoutSetEntity(
                    sessionId = sessionId, exerciseId = replacement.id, setNumber = n, exerciseOrder = exerciseOrder,
                    targetReps = target,
                    targetWeightKg = if (type == TrackingType.WEIGHT_REPS) previous.getOrNull(n - 1)?.weightKg ?: previous.lastOrNull()?.weightKg else null,
                    restSeconds = replacement.restSeconds
                )
            }
        )
        true
    }

    override suspend fun pauseSession(sessionId: Long, now: Long) = db.withTransaction {
        val s = sessions.getById(sessionId) ?: return@withTransaction
        if (s.status != SessionStatus.IN_PROGRESS.name) return@withTransaction
        // a running rest timer is frozen together with the workout
        val frozen = s.restEndsAt?.let { max(0L, it - now) }
        sessions.update(
            s.copy(
                status = SessionStatus.PAUSED.name, pausedAt = now,
                restEndsAt = null, restRemainingMs = frozen ?: s.restRemainingMs
            )
        )
    }

    override suspend fun resumeSession(sessionId: Long, now: Long) = db.withTransaction {
        val s = sessions.getById(sessionId) ?: return@withTransaction
        if (s.status != SessionStatus.PAUSED.name) return@withTransaction
        val pausedFor = s.pausedAt?.let { max(0L, now - it) } ?: 0L
        sessions.update(s.copy(status = SessionStatus.IN_PROGRESS.name, pausedAt = null, pausedTotalMs = s.pausedTotalMs + pausedFor))
    }

    override suspend fun finishSession(sessionId: Long, now: Long): FinishResult = db.withTransaction {
        val s = sessions.getById(sessionId)
        if (s == null || (s.status != SessionStatus.IN_PROGRESS.name && s.status != SessionStatus.PAUSED.name)) {
            return@withTransaction FinishResult.NoActiveSession
        }
        val completed = sets.getOrderedForSession(sessionId).filter { it.isCompleted }
        if (completed.isEmpty()) return@withTransaction FinishResult.NothingLogged

        val library = exercises.getByIds(completed.map { it.exerciseId }.distinct()).associateBy { it.id }
        val totals = SessionStatsCalculator.compute(
            completed.map {
                LoggedSet(it.exerciseId, TrackingType.from(library[it.exerciseId]?.trackingType), it.weightKg, it.reps, it.durationSec, it.completedAt ?: now)
            }
        )
        val pausedTotal = s.pausedTotalMs + (s.pausedAt?.let { max(0L, now - it) } ?: 0L)
        val durationSec = (max(0L, now - s.startedAt - pausedTotal) / 1000L).toInt()

        sets.deleteIncomplete(sessionId) // planned-but-never-performed sets are not part of the record
        sessions.update(
            s.copy(
                status = SessionStatus.COMPLETED.name, endedAt = now, pausedAt = null, pausedTotalMs = pausedTotal,
                restEndsAt = null, restRemainingMs = null
            )
        )
        history.insert(
            WorkoutHistoryEntity(
                sessionId = sessionId, name = s.name, startedAt = s.startedAt, endedAt = now, durationSec = durationSec,
                exercisesCompleted = totals.exercisesCompleted, totalSets = totals.totalSets,
                totalReps = totals.totalReps, totalVolumeKg = totals.totalVolumeKg
            )
        )
        s.scheduledId?.let { scheduled.markCompleted(it, sessionId) }
        FinishResult.Finished(sessionId)
    }

    override suspend fun cancelSession(sessionId: Long, now: Long) = db.withTransaction {
        val s = sessions.getById(sessionId) ?: return@withTransaction
        if (s.status != SessionStatus.IN_PROGRESS.name && s.status != SessionStatus.PAUSED.name) return@withTransaction
        // Kept for debugging but excluded from history, records and the calendar by its CANCELLED status.
        sessions.update(
            s.copy(status = SessionStatus.CANCELLED.name, endedAt = now, pausedAt = null, restEndsAt = null, restRemainingMs = null)
        )
    }

    // ------------------------------------------------------------------ rest timer

    private suspend fun updateRest(sessionId: Long, transform: (WorkoutSessionEntity) -> WorkoutSessionEntity) {
        val s = sessions.getById(sessionId) ?: return
        if (s.status != SessionStatus.IN_PROGRESS.name && s.status != SessionStatus.PAUSED.name) return
        val updated = transform(s)
        if (updated != s) sessions.update(updated)
    }

    override suspend fun setRestDuration(sessionId: Long, seconds: Int) = updateRest(sessionId) { s ->
        s.copy(restDurationSec = seconds.coerceIn(1, 3600), restEndsAt = null, restRemainingMs = null)
    }

    override suspend fun startRest(sessionId: Long, seconds: Int, now: Long) = updateRest(sessionId) { s ->
        if (s.status != SessionStatus.IN_PROGRESS.name) s
        else s.copy(restDurationSec = seconds.coerceIn(1, 3600), restEndsAt = now + seconds.coerceIn(1, 3600) * 1000L, restRemainingMs = null)
    }

    override suspend fun pauseRest(sessionId: Long, now: Long) = updateRest(sessionId) { s ->
        val end = s.restEndsAt
        if (end == null) s else s.copy(restEndsAt = null, restRemainingMs = max(0L, end - now))
    }

    override suspend fun resumeRest(sessionId: Long, now: Long) = updateRest(sessionId) { s ->
        val remaining = s.restRemainingMs
        if (remaining == null || s.status != SessionStatus.IN_PROGRESS.name) s
        else s.copy(restEndsAt = now + remaining, restRemainingMs = null)
    }

    override suspend fun resetRest(sessionId: Long) = updateRest(sessionId) { it.copy(restEndsAt = null, restRemainingMs = null) }
    override suspend fun clearRest(sessionId: Long) = resetRest(sessionId)

    // ------------------------------------------------------------------ history / records

    override fun observeHistory(): Flow<List<HistoryItem>> = history.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSessionDetail(sessionId: Long): Flow<SessionDetail?> =
        combine(history.observeBySessionId(sessionId), sets.observeOrderedForSession(sessionId), exercises.observeAll()) { h, setList, library ->
            if (h == null) null
            else {
                val byId = library.associateBy { it.id }
                val grouped = setList.filter { it.isCompleted }.groupBy { it.exerciseOrder }.toSortedMap()
                SessionDetail(
                    h.toDomain(),
                    grouped.mapNotNull { (_, list) ->
                        byId[list.first().exerciseId]?.let { e ->
                            SessionDetailExercise(e.toDomain(), list.sortedBy { it.setNumber }.map { it.toDomain() })
                        }
                    }
                )
            }
        }

    override fun observePersonalRecords(): Flow<List<ExerciseWithRecords>> =
        combine(sets.observeAllCompleted(), exercises.observeAll()) { rows, library ->
            val byId = library.associateBy { it.id }
            val logged = rows.mapNotNull { row ->
                byId[row.set.exerciseId]?.let { e ->
                    LoggedSet(e.id, TrackingType.from(e.trackingType), row.set.weightKg, row.set.reps, row.set.durationSec, row.sessionStartedAt)
                }
            }
            RecordsCalculator.compute(logged)
                .mapNotNull { rec -> byId[rec.exerciseId]?.let { ExerciseWithRecords(it.toDomain(), rec) } }
                .sortedBy { it.exercise.name }
        }

    override suspend fun previousPerformance(exerciseId: Long, excludeSessionId: Long, limit: Int): List<SessionPerformance> =
        sets.recentSessionIdsForExercise(exerciseId, excludeSessionId, limit).mapNotNull { id ->
            val session = sessions.getById(id) ?: return@mapNotNull null
            val done = sets.completedForExercise(id, exerciseId)
            SessionPerformance(id, session.startedAt, done.map { PerformedSet(it.weightKg ?: 0f, it.reps ?: 0) })
        }
}
