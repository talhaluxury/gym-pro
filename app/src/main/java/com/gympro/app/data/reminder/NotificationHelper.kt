package com.gympro.app.data.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.gympro.app.MainActivity
import com.gympro.app.R
import com.gympro.app.domain.model.ReminderKind
import com.gympro.app.presentation.navigation.Routes
import java.util.Locale

/** Notification channels (one per topic, so the user can mute them separately in system settings) and the single place that posts. */
object NotificationHelper {
    const val CH_WORKOUT = "gympro_reminders_workout"
    const val CH_NUTRITION = "gympro_reminders_nutrition"
    const val CH_PROGRESS = "gympro_reminders_progress"
    const val CH_RECOVERY = "gympro_reminders_recovery"
    const val CH_GENERAL = "gympro_reminders_general"
    const val EXTRA_ROUTE = "gympro_route"

    fun channelFor(kind: ReminderKind): String = when (kind) {
        ReminderKind.WORKOUT -> CH_WORKOUT
        ReminderKind.WATER, ReminderKind.MEAL_BREAKFAST, ReminderKind.MEAL_LUNCH, ReminderKind.MEAL_DINNER -> CH_NUTRITION
        ReminderKind.PROGRESS_WEIGHT, ReminderKind.PROGRESS_MEASUREMENTS, ReminderKind.PROGRESS_PHOTO -> CH_PROGRESS
        ReminderKind.REST_DAY, ReminderKind.SLEEP -> CH_RECOVERY
        ReminderKind.GENERAL -> CH_GENERAL
    }

    /** The screen that opens when a reminder is tapped. Opening a screen never records anything by itself. */
    fun routeFor(kind: ReminderKind): String = when (kind) {
        ReminderKind.WORKOUT -> Routes.CALENDAR
        ReminderKind.WATER -> Routes.ADD_WATER
        ReminderKind.MEAL_BREAKFAST -> Routes.addFood("BREAKFAST")
        ReminderKind.MEAL_LUNCH -> Routes.addFood("LUNCH")
        ReminderKind.MEAL_DINNER -> Routes.addFood("DINNER")
        ReminderKind.PROGRESS_WEIGHT -> Routes.WEIGHT_TRACKER
        ReminderKind.PROGRESS_MEASUREMENTS -> Routes.ADD_MEASUREMENT
        ReminderKind.PROGRESS_PHOTO -> Routes.ADD_PHOTO
        ReminderKind.REST_DAY -> Routes.RECOVERY
        ReminderKind.SLEEP -> Routes.SLEEP
        ReminderKind.GENERAL -> Routes.HOME
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        fun ch(id: String, name: Int, desc: Int) =
            NotificationChannel(id, context.getString(name), NotificationManager.IMPORTANCE_DEFAULT).apply { description = context.getString(desc) }
        nm.createNotificationChannels(
            listOf(
                ch(CH_WORKOUT, R.string.channel_workout, R.string.channel_workout_desc),
                ch(CH_NUTRITION, R.string.channel_nutrition, R.string.channel_nutrition_desc),
                ch(CH_PROGRESS, R.string.channel_progress, R.string.channel_progress_desc),
                ch(CH_RECOVERY, R.string.channel_recovery, R.string.channel_recovery_desc),
                ch(CH_GENERAL, R.string.channel_general, R.string.channel_general_desc)
            )
        )
    }

    /** Whether notifications can be shown at all (runtime permission on Android 13+, app-level and device switches). */
    fun canNotify(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** A context in the language chosen inside the app (notifications are posted from a background worker). */
    fun localized(context: Context, language: String): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale(language))
        return context.createConfigurationContext(config)
    }

    /** One notification per [notificationId]: a new one replaces the old one, so reminders never pile up. */
    @SuppressLint("MissingPermission") // guarded by canNotify() (covers POST_NOTIFICATIONS and the device switches)
    fun post(context: Context, notificationId: Int, channel: String, title: String, text: String, route: String): Boolean {
        if (!canNotify(context)) return false
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_ROUTE, route)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
