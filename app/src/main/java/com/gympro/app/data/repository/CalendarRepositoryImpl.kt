package com.gympro.app.data.repository

import androidx.room.withTransaction
import com.gympro.app.data.local.dao.RestDayDao
import com.gympro.app.data.local.dao.ScheduledWorkoutDao
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.RestDayEntity
import com.gympro.app.data.local.entity.ScheduledWorkoutEntity
import com.gympro.app.data.reminder.ReminderScheduler
import com.gympro.app.domain.model.RestDayResult
import com.gympro.app.domain.model.ScheduleResult
import com.gympro.app.domain.model.ScheduleSource
import com.gympro.app.domain.model.WorkoutPlan
import com.gympro.app.domain.repository.CalendarRepository
import com.gympro.app.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class CalendarRepositoryImpl @Inject constructor(
    private val db: GymProDatabase,
    private val restDays: RestDayDao,
    private val scheduled: ScheduledWorkoutDao,
    private val workouts: WorkoutRepository,
    private val scheduler: ReminderScheduler
) : CalendarRepository {

    override fun observeRestDays(fromEpochDay: Long, toEpochDay: Long): Flow<List<Long>> =
        restDays.observeBetween(fromEpochDay, toEpochDay).map { l -> l.map { it.epochDay } }

    override fun observeUpcomingRestDays(fromEpochDay: Long, limit: Int): Flow<List<Long>> =
        restDays.observeUpcoming(fromEpochDay, limit).map { l -> l.map { it.epochDay } }

    override suspend fun markRestDay(epochDay: Long, note: String?): RestDayResult {
        if (scheduled.completedCountOn(epochDay) > 0) return RestDayResult.HAS_COMPLETED_WORKOUT
        if (scheduled.pendingCountOn(epochDay) > 0) return RestDayResult.HAS_SCHEDULED_WORKOUT
        restDays.upsert(RestDayEntity(epochDay, note?.trim()?.ifEmpty { null }))
        return RestDayResult.MARKED
    }

    override suspend fun clearRestDay(epochDay: Long) = restDays.deleteDay(epochDay)

    private fun trainingDay(plan: WorkoutPlan?, dayIndex: Int) = plan?.days?.firstOrNull { it.dayIndex == dayIndex && it.isTrainingDay }

    private fun titleOf(plan: WorkoutPlan, dayName: String): String =
        if (plan.days.count { it.isTrainingDay } <= 1 || dayName.isBlank()) plan.name else "${plan.name} · $dayName"

    override suspend fun scheduleWorkout(planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?): ScheduleResult {
        val plan = workouts.getPlan(planId)
        val day = trainingDay(plan, dayIndex) ?: return ScheduleResult.InvalidDay
        val id = db.withTransaction {
            if (scheduled.duplicateCount(epochDay, planId, dayIndex, 0L) > 0) return@withTransaction null
            restDays.deleteDay(epochDay) // an explicit booking wins over a manual rest-day mark
            scheduled.insert(
                ScheduledWorkoutEntity(
                    epochDay = epochDay, planId = planId, dayIndex = dayIndex, title = titleOf(plan!!, day.name),
                    source = ScheduleSource.MANUAL.name, reminderMinutes = reminderMinutes, note = note?.trim()?.ifEmpty { null }
                )
            )
        } ?: return ScheduleResult.Duplicate
        scheduler.scheduleWorkout(id, epochDay, reminderMinutes)
        return ScheduleResult.Scheduled(id)
    }

    override suspend fun updateScheduled(id: Long, planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?): Boolean {
        val plan = workouts.getPlan(planId)
        val day = trainingDay(plan, dayIndex) ?: return false
        val ok = db.withTransaction {
            val current = scheduled.getById(id) ?: return@withTransaction false
            if (current.sessionId != null) return@withTransaction false // completed workouts stay as they happened
            if (scheduled.duplicateCount(epochDay, planId, dayIndex, id) > 0) return@withTransaction false
            restDays.deleteDay(epochDay)
            scheduled.update(
                current.copy(
                    epochDay = epochDay, planId = planId, dayIndex = dayIndex, title = titleOf(plan!!, day.name),
                    reminderMinutes = reminderMinutes, note = note?.trim()?.ifEmpty { null }
                )
            )
            true
        }
        if (ok) scheduler.scheduleWorkout(id, epochDay, reminderMinutes)
        return ok
    }

    override suspend fun deleteScheduled(id: Long) {
        scheduler.cancelWorkout(id)
        workouts.removeScheduled(id)
    }
}
