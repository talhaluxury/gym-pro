package com.gympro.app.data.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.gympro.app.data.local.dao.ReminderDao
import com.gympro.app.data.local.dao.ScheduledWorkoutDao
import com.gympro.app.data.local.entity.ReminderEntity
import com.gympro.app.data.repository.toDomain
import com.gympro.app.domain.logic.ReminderLogic
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules reminders with WorkManager: one unique one-time job per reminder, which re-schedules its own next occurrence.
 * WorkManager survives reboots by itself. Timing is NOT exact (Doze / battery optimisation can delay a notification by several
 * minutes); the app does not request the exact-alarm permission and never promises to-the-minute delivery.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderDao: ReminderDao,
    private val scheduledDao: ScheduledWorkoutDao
) {
    private val work get() = WorkManager.getInstance(context)

    suspend fun rescheduleAll() {
        reminderDao.getAll().forEach { schedule(it) }
        scheduledDao.getRemindable(LocalDate.now().toEpochDay()).forEach { scheduleWorkout(it.id, it.epochDay, it.reminderMinutes) }
    }

    /** (Re)schedules the next occurrence of [reminder], or cancels the job when it is disabled / has no day. */
    fun schedule(reminder: ReminderEntity) {
        val r = reminder.toDomain()
        val now = ZonedDateTime.now()
        val next = ReminderLogic.nextTrigger(r, now)
        if (next == null) { cancel(reminder.id); return }
        enqueue(reminderName(reminder.id), ReminderLogic.delayUntil(next, now).toMillis(), KIND_REMINDER, reminder.id)
    }

    fun cancel(reminderId: Long) { work.cancelUniqueWork(reminderName(reminderId)) }

    /** One-off reminder for a scheduled workout. Null / past time cancels it. */
    fun scheduleWorkout(scheduledId: Long, epochDay: Long, reminderMinutes: Int?) {
        val now = ZonedDateTime.now()
        val at = ReminderLogic.workoutTrigger(epochDay, reminderMinutes, now)
        if (at == null) { cancelWorkout(scheduledId); return }
        enqueue(workoutName(scheduledId), ReminderLogic.delayUntil(at, now).toMillis(), KIND_WORKOUT, scheduledId)
    }

    fun cancelWorkout(scheduledId: Long) { work.cancelUniqueWork(workoutName(scheduledId)) }

    private fun enqueue(name: String, delayMs: Long, kind: String, id: Long) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(KEY_KIND, kind).putLong(KEY_ID, id).build())
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val TAG = "gympro_reminders"
        const val KEY_KIND = "kind"
        const val KEY_ID = "id"
        const val KIND_REMINDER = "reminder"
        const val KIND_WORKOUT = "workout"
        fun reminderName(id: Long) = "reminder_$id"
        fun workoutName(id: Long) = "workout_$id"
    }
}
