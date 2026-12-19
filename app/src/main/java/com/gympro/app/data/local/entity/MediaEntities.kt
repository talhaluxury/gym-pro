package com.gympro.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Metadata of one demonstration video for an exercise of the Agent 3 library (the exercise itself is NOT duplicated).
 * Only the URL and a few labels are stored: video bytes live in the Media3 download cache (app-specific storage), never in Room.
 */
@Entity(
    tableName = "exercise_media",
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("exerciseId"), Index("mediaKey", unique = true)]
)
data class ExerciseMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stable identifier; also the Media3 download id. "catalog:<slug>:<hash>" or "user:<exerciseId>". */
    val mediaKey: String,
    val exerciseId: Long,
    val title: String? = null,
    val videoUrl: String,
    val thumbnailUrl: String? = null,
    val durationMs: Long? = null,
    /** CATALOG (assets/video_sources.json) | USER (link the user attached themselves) */
    val sourceType: String,
    val attribution: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** Local mirror of the Media3 DownloadManager state, so the UI can observe it through Room (and offline). */
@Entity(
    tableName = "downloaded_media",
    foreignKeys = [ForeignKey(ExerciseMediaEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)]
)
data class DownloadedMediaEntity(
    @PrimaryKey val mediaId: Long,
    /** DownloadState name */
    val state: String,
    val bytesDownloaded: Long,
    /** -1 = unknown */
    val totalBytes: Long,
    /** 0..100 */
    val percent: Float,
    val qualityHeight: Int? = null,
    /** FailureReason name when state == FAILED */
    val failureReason: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(
    tableName = "favorite_media",
    foreignKeys = [ForeignKey(ExerciseMediaEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)]
)
data class FavoriteMediaEntity(
    @PrimaryKey val mediaId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

/** Recently watched + resume position (one row per video). */
@Entity(
    tableName = "media_watch",
    foreignKeys = [ForeignKey(ExerciseMediaEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)]
)
data class MediaWatchEntity(
    @PrimaryKey val mediaId: Long,
    val lastWatchedAt: Long,
    val positionMs: Long
)

/** A day the user (manually) marked as a rest day. Program rest days are derived and not stored here. */
@Entity(tableName = "rest_day")
data class RestDayEntity(
    @PrimaryKey val epochDay: Long,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/** One "how recovered do I feel" check-in per day (all ratings 1..5, subjective). */
@Entity(tableName = "recovery_entry", indices = [Index("epochDay", unique = true)])
data class RecoveryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val soreness: Int,
    val energy: Int,
    val recovery: Int,
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
