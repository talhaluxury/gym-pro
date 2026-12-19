package com.gympro.app.domain.model

enum class VideoSource { CATALOG, USER }

enum class DownloadState { QUEUED, WAITING_FOR_NETWORK, DOWNLOADING, PAUSED, COMPLETED, FAILED;
    companion object { fun from(name: String?): DownloadState? = values().firstOrNull { it.name == name } }
}

enum class DownloadFailure { STORAGE, NETWORK, INTEGRITY, UNKNOWN;
    companion object { fun from(name: String?): DownloadFailure? = values().firstOrNull { it.name == name } }
}

/** A demonstration video attached to an exercise of the Agent 3 library. */
data class VideoItem(
    val mediaId: Long,
    val exerciseId: Long,
    val mediaKey: String,
    val title: String?,
    val videoUrl: String,
    val thumbnailUrl: String?,
    val durationMs: Long?,
    val source: VideoSource,
    val exerciseName: String,
    val exerciseNameUr: String?,
    val muscleGroup: String,
    val difficulty: String,
    val equipment: String?,
    val downloadState: DownloadState?,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val downloadPercent: Float,
    val qualityHeight: Int?,
    val failure: DownloadFailure?,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?
) {
    val isDownloaded: Boolean get() = downloadState == DownloadState.COMPLETED
    val isDownloadActive: Boolean
        get() = downloadState == DownloadState.QUEUED || downloadState == DownloadState.WAITING_FOR_NETWORK ||
            downloadState == DownloadState.DOWNLOADING
    val isPaused: Boolean get() = downloadState == DownloadState.PAUSED
    val isFailed: Boolean get() = downloadState == DownloadState.FAILED
    /** Whether there is any download record (active, paused, failed or done). */
    val hasDownloadRecord: Boolean get() = downloadState != null
}

data class StorageInfo(val freeBytes: Long, val totalBytes: Long, val videosBytes: Long)

sealed interface DownloadStartResult {
    object Started : DownloadStartResult
    object AlreadyDownloaded : DownloadStartResult
    object AlreadyInProgress : DownloadStartResult
    data class InsufficientStorage(val freeBytes: Long) : DownloadStartResult
    object NotAvailable : DownloadStartResult
    object Error : DownloadStartResult
}

enum class AddVideoResult { ADDED, UPDATED, INVALID_URL, EXERCISE_NOT_FOUND }
