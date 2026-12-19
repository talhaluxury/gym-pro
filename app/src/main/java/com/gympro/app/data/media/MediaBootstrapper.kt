package com.gympro.app.data.media

import android.util.Log
import com.gympro.app.data.reminder.ReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton

/** App-start work for Agent 6. Runs after the exercise library has been seeded (videos reference exercises by slug). */
@Singleton
class MediaBootstrapper @Inject constructor(
    private val catalog: VideoCatalogSyncer,
    private val downloads: VideoDownloadManager,
    private val reminders: ReminderScheduler
) {
    suspend fun run() {
        try {
            catalog.sync().forEach { downloads.remove(it) }
            downloads.reconcile()
        } catch (e: Exception) {
            Log.e("MediaBootstrapper", "Video catalog / download reconcile failed", e)
        }
        try {
            // WorkManager keeps its jobs across reboots; this only re-aligns them with the database (and the current time zone).
            reminders.rescheduleAll()
        } catch (e: Exception) {
            Log.e("MediaBootstrapper", "Reminder rescheduling failed", e)
        }
    }
}
