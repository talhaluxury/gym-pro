package com.gympro.app.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gympro.app.R
import com.gympro.app.data.local.dao.ReminderDao
import com.gympro.app.data.local.dao.ScheduledWorkoutDao
import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.domain.model.ReminderKind
import com.gympro.app.presentation.navigation.Routes
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

class ReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun reminderDao(): ReminderDao
        fun scheduledDao(): ScheduledWorkoutDao
        fun scheduler(): ReminderScheduler
        fun settings(): SettingsDataStore
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java)
        val id = inputData.getLong(ReminderScheduler.KEY_ID, -1L)
        if (id < 0) return Result.success()
        val lang = com.gympro.app.utils.LanguageManager.normalize(deps.settings().language.first())
        val ctx = NotificationHelper.localized(applicationContext, lang)
        NotificationHelper.ensureChannels(ctx)

        when (inputData.getString(ReminderScheduler.KEY_KIND)) {
            ReminderScheduler.KIND_REMINDER -> {
                val reminder = deps.reminderDao().getById(id) ?: return Result.success() // deleted meanwhile
                if (!reminder.isEnabled) return Result.success()
                val kind = ReminderKind.from(reminder.type)
                val (titleRes, bodyRes) = texts(kind)
                // If notifications are blocked the reminder is simply not shown; the next occurrence is still planned.
                NotificationHelper.post(
                    ctx, notificationId = (1000 + id).toInt(), channel = NotificationHelper.channelFor(kind),
                    title = reminder.title.ifBlank { ctx.getString(titleRes) }, text = ctx.getString(bodyRes),
                    route = NotificationHelper.routeFor(kind)
                )
                deps.scheduler().schedule(reminder) // posting first: re-scheduling replaces this very job
            }
            ReminderScheduler.KIND_WORKOUT -> {
                val s = deps.scheduledDao().getById(id) ?: return Result.success()
                if (s.sessionId != null) return Result.success() // already done: no nagging
                NotificationHelper.post(
                    ctx, notificationId = (500_000 + id).toInt(), channel = NotificationHelper.CH_WORKOUT,
                    title = ctx.getString(R.string.notif_workout_title), text = ctx.getString(R.string.notif_workout_body, s.title),
                    route = Routes.planDetail(s.planId)
                )
            }
        }
        return Result.success()
    }

    private fun texts(kind: ReminderKind): Pair<Int, Int> = when (kind) {
        ReminderKind.WORKOUT -> R.string.notif_workout_title to R.string.notif_workout_generic_body
        ReminderKind.WATER -> R.string.notif_water_title to R.string.notif_water_body
        ReminderKind.MEAL_BREAKFAST -> R.string.notif_breakfast_title to R.string.notif_meal_body
        ReminderKind.MEAL_LUNCH -> R.string.notif_lunch_title to R.string.notif_meal_body
        ReminderKind.MEAL_DINNER -> R.string.notif_dinner_title to R.string.notif_meal_body
        ReminderKind.PROGRESS_WEIGHT -> R.string.notif_weight_title to R.string.notif_weight_body
        ReminderKind.PROGRESS_MEASUREMENTS -> R.string.notif_measure_title to R.string.notif_measure_body
        ReminderKind.PROGRESS_PHOTO -> R.string.notif_photo_title to R.string.notif_photo_body
        ReminderKind.REST_DAY -> R.string.notif_rest_title to R.string.notif_rest_body
        ReminderKind.SLEEP -> R.string.notif_sleep_title to R.string.notif_sleep_body
        ReminderKind.GENERAL -> R.string.notif_general_title to R.string.notif_general_body
    }
}
