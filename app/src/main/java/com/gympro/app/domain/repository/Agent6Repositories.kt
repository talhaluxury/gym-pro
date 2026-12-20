package com.gympro.app.domain.repository

import com.gympro.app.domain.model.*
import kotlinx.coroutines.flow.Flow

/** Exercise videos: metadata, favorites, watch history and offline downloads. Metadata works offline; streaming needs a network. */
interface MediaRepository {
    fun observeLibrary(): Flow<List<VideoItem>>
    fun observeVideo(mediaId: Long): Flow<VideoItem?>
    fun observeForExercise(exerciseId: Long): Flow<List<VideoItem>>
    /** Ids of the exercises that currently have a video (used by the muscle map to flag "video available"). */
    fun observeExerciseIdsWithVideo(): Flow<Set<Long>>
    suspend fun getVideo(mediaId: Long): VideoItem?

    suspend fun setFavorite(mediaId: Long, favorite: Boolean)
    suspend fun recordWatch(mediaId: Long, positionMs: Long)
    suspend fun resumePosition(mediaId: Long): Long
    suspend fun clearWatchHistory()

    /** Attaches an HTTPS link the user is entitled to use to an exercise. Nothing is downloaded. */
    suspend fun saveUserVideo(exerciseId: Long, url: String, title: String?, thumbnailUrl: String?): AddVideoResult
    suspend fun removeUserVideo(mediaId: Long)

    /** Heights (e.g. 360, 720) the source offers, only when it is adaptive (HLS / DASH). Empty = single quality. */
    suspend fun probeQualities(mediaId: Long): List<Int>
    suspend fun startDownload(mediaId: Long, qualityHeight: Int?): DownloadStartResult
    suspend fun pauseDownload(mediaId: Long)
    suspend fun resumeDownload(mediaId: Long)
    /** Cancels a running download or deletes a finished one (also removes the file). */
    suspend fun removeDownload(mediaId: Long)
    suspend fun storageInfo(): StorageInfo
}

interface ReminderRepository {
    fun observeAll(): Flow<List<Reminder>>
    suspend fun get(id: Long): Reminder?
    /** Validates, stores and (re)schedules. Returns the validation outcome; nothing is stored unless OK. */
    suspend fun save(draft: ReminderDraft): ReminderValidation
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun delete(id: Long)
}

interface RecoveryRepository {
    fun observeSleep(): Flow<List<SleepEntry>>
    suspend fun saveSleep(draft: SleepDraft, nowMillis: Long): SleepSaveResult
    suspend fun deleteSleep(id: Long)

    fun observeRecovery(limit: Int): Flow<List<RecoveryEntry>>
    suspend fun saveRecovery(draft: RecoveryDraft)
    suspend fun deleteRecovery(id: Long)

    /** Epoch days (device zone) on which at least one COMPLETED workout session exists. */
    fun observeWorkoutDays(): Flow<Set<Long>>
}

/** Calendar additions on top of Agent 3's scheduling (the `scheduled_workout` table is reused, not duplicated). */
interface CalendarRepository {
    fun observeRestDays(fromEpochDay: Long, toEpochDay: Long): Flow<List<Long>>
    fun observeUpcomingRestDays(fromEpochDay: Long, limit: Int): Flow<List<Long>>
    suspend fun markRestDay(epochDay: Long, note: String?): RestDayResult
    suspend fun clearRestDay(epochDay: Long)

    /** Refuses exact duplicates (same plan, day and date). Scheduling onto a manual rest day clears that rest day. */
    suspend fun scheduleWorkout(planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?): ScheduleResult
    /** Edits a not-yet-completed entry. Returns false when it is completed, missing, or would duplicate another entry. */
    suspend fun updateScheduled(id: Long, planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String?): Boolean
    suspend fun deleteScheduled(id: Long)
}
