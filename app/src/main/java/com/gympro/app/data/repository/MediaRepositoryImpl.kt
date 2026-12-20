package com.gympro.app.data.repository

import androidx.room.withTransaction
import com.gympro.app.data.local.dao.DownloadedMediaDao
import com.gympro.app.data.local.dao.ExerciseDao
import com.gympro.app.data.local.dao.ExerciseMediaDao
import com.gympro.app.data.local.dao.FavoriteMediaDao
import com.gympro.app.data.local.dao.MediaWatchDao
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.ExerciseMediaEntity
import com.gympro.app.data.local.entity.FavoriteMediaEntity
import com.gympro.app.data.local.entity.MediaWatchEntity
import com.gympro.app.data.media.VideoDownloadManager
import com.gympro.app.domain.logic.VideoSourcePolicy
import com.gympro.app.domain.model.*
import com.gympro.app.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class MediaRepositoryImpl @Inject constructor(
    private val db: GymProDatabase,
    private val mediaDao: ExerciseMediaDao,
    private val exerciseDao: ExerciseDao,
    private val favorites: FavoriteMediaDao,
    private val watch: MediaWatchDao,
    private val downloadedDao: DownloadedMediaDao,
    private val downloads: VideoDownloadManager
) : MediaRepository {

    override fun observeLibrary(): Flow<List<VideoItem>> = mediaDao.observeLibrary().map { rows -> rows.map { it.toDomain() } }
    override fun observeVideo(mediaId: Long): Flow<VideoItem?> = mediaDao.observeRow(mediaId).map { it?.toDomain() }
    override fun observeForExercise(exerciseId: Long): Flow<List<VideoItem>> =
        mediaDao.observeForExercise(exerciseId).map { rows -> rows.map { it.toDomain() } }
    override fun observeExerciseIdsWithVideo(): Flow<Set<Long>> = mediaDao.observeExerciseIdsWithVideo().map { it.toSet() }
    override suspend fun getVideo(mediaId: Long): VideoItem? = mediaDao.getRow(mediaId)?.toDomain()

    override suspend fun setFavorite(mediaId: Long, favorite: Boolean) {
        if (mediaDao.getById(mediaId) == null) return
        if (favorite) favorites.add(FavoriteMediaEntity(mediaId)) else favorites.remove(mediaId)
    }

    override suspend fun recordWatch(mediaId: Long, positionMs: Long) {
        if (mediaDao.getById(mediaId) == null) return
        watch.upsert(MediaWatchEntity(mediaId, System.currentTimeMillis(), positionMs.coerceAtLeast(0L)))
    }

    override suspend fun resumePosition(mediaId: Long): Long = watch.get(mediaId)?.positionMs ?: 0L
    override suspend fun clearWatchHistory() = watch.clear()

    override suspend fun saveUserVideo(exerciseId: Long, url: String, title: String?, thumbnailUrl: String?): AddVideoResult {
        val clean = VideoSourcePolicy.normalize(url)
        if (clean == null || !VideoSourcePolicy.isAllowed(clean, null)) return AddVideoResult.INVALID_URL
        if (exerciseDao.getById(exerciseId) == null) return AddVideoResult.EXERCISE_NOT_FOUND
        val thumb = thumbnailUrl?.let { VideoSourcePolicy.normalize(it) }
        val key = "user:$exerciseId"
        val existing = mediaDao.getByKey(key)
        if (existing != null && existing.videoUrl != clean) downloads.remove(key) // a different file: the old offline copy is obsolete
        return db.withTransaction {
            val entity = ExerciseMediaEntity(
                id = existing?.id ?: 0, mediaKey = key, exerciseId = exerciseId, title = title?.trim()?.ifEmpty { null },
                videoUrl = clean, thumbnailUrl = thumb, sourceType = "USER", createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            if (existing == null) { mediaDao.insert(entity); AddVideoResult.ADDED } else { mediaDao.update(entity); AddVideoResult.UPDATED }
        }
    }

    override suspend fun removeUserVideo(mediaId: Long) {
        val media = mediaDao.getById(mediaId) ?: return
        if (media.sourceType != "USER") return
        downloads.remove(media.mediaKey)
        mediaDao.deleteById(mediaId)
    }

    override suspend fun probeQualities(mediaId: Long): List<Int> =
        getVideo(mediaId)?.let { downloads.availableHeights(it) } ?: emptyList()

    override suspend fun startDownload(mediaId: Long, qualityHeight: Int?): DownloadStartResult {
        val video = getVideo(mediaId) ?: return DownloadStartResult.NotAvailable
        return downloads.start(video, qualityHeight)
    }

    override suspend fun pauseDownload(mediaId: Long) { mediaDao.getById(mediaId)?.let { downloads.pause(it.mediaKey) } }
    override suspend fun resumeDownload(mediaId: Long) { mediaDao.getById(mediaId)?.let { downloads.resume(it.mediaKey) } }

    override suspend fun removeDownload(mediaId: Long) {
        val media = mediaDao.getById(mediaId) ?: return
        downloads.remove(media.mediaKey)
        downloadedDao.deleteFor(mediaId)
    }

    override suspend fun storageInfo(): StorageInfo = downloads.storageInfo()
}
