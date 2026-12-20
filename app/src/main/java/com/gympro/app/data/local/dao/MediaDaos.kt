package com.gympro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gympro.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

/** One library row: video metadata + the exercise it belongs to + download / favorite / watch state. */
data class MediaLibraryRow(
    val mediaId: Long,
    val exerciseId: Long,
    val mediaKey: String,
    val title: String?,
    val videoUrl: String,
    val thumbnailUrl: String?,
    val durationMs: Long?,
    val sourceType: String,
    val exerciseName: String,
    val exerciseNameUr: String?,
    val muscleGroup: String,
    val difficulty: String,
    val equipment: String?,
    val dlState: String?,
    val dlBytes: Long?,
    val dlTotal: Long?,
    val dlPercent: Float?,
    val dlQuality: Int?,
    val dlFailure: String?,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?
)

private const val LIBRARY_SELECT =
    "SELECT m.id AS mediaId, m.exerciseId AS exerciseId, m.mediaKey AS mediaKey, m.title AS title, m.videoUrl AS videoUrl, " +
        "m.thumbnailUrl AS thumbnailUrl, m.durationMs AS durationMs, m.sourceType AS sourceType, " +
        "e.name AS exerciseName, e.nameUr AS exerciseNameUr, e.muscleGroup AS muscleGroup, e.difficulty AS difficulty, e.equipment AS equipment, " +
        "d.state AS dlState, d.bytesDownloaded AS dlBytes, d.totalBytes AS dlTotal, d.percent AS dlPercent, " +
        "d.qualityHeight AS dlQuality, d.failureReason AS dlFailure, " +
        "CASE WHEN f.mediaId IS NULL THEN 0 ELSE 1 END AS isFavorite, w.lastWatchedAt AS lastWatchedAt " +
        "FROM exercise_media m JOIN exercise e ON e.id = m.exerciseId " +
        "LEFT JOIN downloaded_media d ON d.mediaId = m.id " +
        "LEFT JOIN favorite_media f ON f.mediaId = m.id " +
        "LEFT JOIN media_watch w ON w.mediaId = m.id"

@Dao
interface ExerciseMediaDao : BaseDao<ExerciseMediaEntity> {
    @Query("$LIBRARY_SELECT ORDER BY e.name COLLATE NOCASE, m.id")
    fun observeLibrary(): Flow<List<MediaLibraryRow>>
    @Query("$LIBRARY_SELECT WHERE m.id = :id")
    fun observeRow(id: Long): Flow<MediaLibraryRow?>
    @Query("$LIBRARY_SELECT WHERE m.id = :id")
    suspend fun getRow(id: Long): MediaLibraryRow?
    @Query("$LIBRARY_SELECT WHERE m.exerciseId = :exerciseId ORDER BY m.id")
    fun observeForExercise(exerciseId: Long): Flow<List<MediaLibraryRow>>

    /** Exercises that have at least one video attached (catalog or the user's own link). */
    @Query("SELECT DISTINCT exerciseId FROM exercise_media")
    fun observeExerciseIdsWithVideo(): Flow<List<Long>>

    @Query("SELECT * FROM exercise_media WHERE mediaKey = :key") suspend fun getByKey(key: String): ExerciseMediaEntity?
    @Query("SELECT * FROM exercise_media WHERE id = :id") suspend fun getById(id: Long): ExerciseMediaEntity?
    @Query("SELECT * FROM exercise_media WHERE sourceType = 'CATALOG'") suspend fun getCatalogEntries(): List<ExerciseMediaEntity>
    @Query("DELETE FROM exercise_media WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface DownloadedMediaDao : BaseDao<DownloadedMediaEntity> {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(item: DownloadedMediaEntity)
    @Query("SELECT * FROM downloaded_media") suspend fun getAll(): List<DownloadedMediaEntity>
    @Query("SELECT * FROM downloaded_media WHERE mediaId = :mediaId") suspend fun get(mediaId: Long): DownloadedMediaEntity?
    @Query("DELETE FROM downloaded_media WHERE mediaId = :mediaId") suspend fun deleteFor(mediaId: Long)
}

@Dao
interface FavoriteMediaDao : BaseDao<FavoriteMediaEntity> {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(item: FavoriteMediaEntity): Long
    @Query("DELETE FROM favorite_media WHERE mediaId = :mediaId") suspend fun remove(mediaId: Long)
}

@Dao
interface MediaWatchDao : BaseDao<MediaWatchEntity> {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(item: MediaWatchEntity)
    @Query("SELECT * FROM media_watch WHERE mediaId = :mediaId") suspend fun get(mediaId: Long): MediaWatchEntity?
    @Query("DELETE FROM media_watch") suspend fun clear()
}

@Dao
interface RestDayDao : BaseDao<RestDayEntity> {
    @Query("SELECT * FROM rest_day WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeBetween(from: Long, to: Long): Flow<List<RestDayEntity>>
    @Query("SELECT * FROM rest_day WHERE epochDay >= :from ORDER BY epochDay LIMIT :limit")
    fun observeUpcoming(from: Long, limit: Int): Flow<List<RestDayEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(item: RestDayEntity)
    @Query("SELECT COUNT(*) FROM rest_day WHERE epochDay = :epochDay") suspend fun countOn(epochDay: Long): Int
    @Query("DELETE FROM rest_day WHERE epochDay = :epochDay") suspend fun deleteDay(epochDay: Long)
}

@Dao
interface RecoveryEntryDao : BaseDao<RecoveryEntryEntity> {
    @Query("SELECT * FROM recovery_entry ORDER BY epochDay DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RecoveryEntryEntity>>
    @Query("SELECT * FROM recovery_entry WHERE epochDay = :epochDay") suspend fun getByDay(epochDay: Long): RecoveryEntryEntity?
    @Query("DELETE FROM recovery_entry WHERE id = :id") suspend fun deleteById(id: Long)
}
