@file:OptIn(UnstableApi::class)

package com.gympro.app.data.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.gympro.app.data.local.dao.DownloadedMediaDao
import com.gympro.app.data.local.dao.ExerciseMediaDao
import com.gympro.app.data.local.entity.DownloadedMediaEntity
import com.gympro.app.domain.logic.VideoSourcePolicy
import com.gympro.app.domain.model.DownloadFailure
import com.gympro.app.domain.model.DownloadStartResult
import com.gympro.app.domain.model.DownloadState
import com.gympro.app.domain.model.StorageInfo
import com.gympro.app.domain.model.VideoItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Offline downloads on top of Media3's DownloadManager (resumable HTTP range requests, per-file cache in app storage).
 * Nothing is downloaded unless [start] is called from a user action. The download state is mirrored into Room
 * (`downloaded_media`) so every screen simply observes the database, also when there is no network.
 */
@Singleton
class VideoDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cache: Cache,
    private val sources: MediaDataSources,
    databaseProvider: DatabaseProvider,
    private val downloadedDao: DownloadedMediaDao,
    private val mediaDao: ExerciseMediaDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var polling: Job? = null

    val manager: DownloadManager = DownloadManager(context, databaseProvider, cache, sources.upstream, Executors.newFixedThreadPool(2)).apply {
        maxParallelDownloads = 2
        // Without a network the downloads wait (and continue by themselves when it is back while the app process is alive).
        requirements = Requirements(Requirements.NETWORK)
        addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(downloadManager: DownloadManager, download: Download, finalException: Exception?) {
                scope.launch { mirror(download, finalException) }
                startPolling()
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                scope.launch { mediaDao.getByKey(download.request.id)?.let { downloadedDao.deleteFor(it.id) } }
            }

            override fun onRequirementsStateChanged(downloadManager: DownloadManager, requirements: Requirements, notMetRequirements: Int) {
                scope.launch { downloadManager.currentDownloads.forEach { mirror(it, null) } }
            }
        })
    }

    // ------------------------------------------------------------------ user actions

    suspend fun start(video: VideoItem, qualityHeight: Int?): DownloadStartResult = withContext(Dispatchers.IO) {
        val key = video.mediaKey
        val existing = runCatching { manager.downloadIndex.getDownload(key) }.getOrNull()
        when (existing?.state) {
            Download.STATE_COMPLETED -> return@withContext DownloadStartResult.AlreadyDownloaded
            Download.STATE_QUEUED, Download.STATE_DOWNLOADING, Download.STATE_RESTARTING -> return@withContext DownloadStartResult.AlreadyInProgress
            Download.STATE_STOPPED -> { resume(video.mediaKey); return@withContext DownloadStartResult.Started }
            else -> Unit
        }
        val free = MediaStorage.freeBytes(MediaStorage.dir(context))
        if (free < MediaStorage.MIN_FREE_BYTES) return@withContext DownloadStartResult.InsufficientStorage(free)
        if (!VideoSourcePolicy.isAllowed(video.videoUrl, null)) return@withContext DownloadStartResult.NotAvailable

        val request = buildRequest(video, qualityHeight) ?: return@withContext DownloadStartResult.Error
        // Row first, so the UI reacts immediately and a fast listener callback cannot be overwritten afterwards.
        downloadedDao.upsert(
            DownloadedMediaEntity(video.mediaId, DownloadState.QUEUED.name, 0L, -1L, 0f, qualityHeight, null, System.currentTimeMillis())
        )
        try {
            DownloadService.sendAddDownload(context, VideoDownloadService::class.java, request, Download.STOP_REASON_NONE, false)
        } catch (_: Exception) {
            manager.addDownload(request) // service could not be started (e.g. restricted background start): run in-process
        }
        startPolling()
        DownloadStartResult.Started
    }

    fun pause(key: String) = send(
        { DownloadService.sendSetStopReason(context, VideoDownloadService::class.java, key, USER_PAUSED, false) },
        { manager.setStopReason(key, USER_PAUSED) }
    )

    fun resume(key: String) {
        send(
            { DownloadService.sendSetStopReason(context, VideoDownloadService::class.java, key, Download.STOP_REASON_NONE, false) },
            { manager.setStopReason(key, Download.STOP_REASON_NONE) }
        )
        startPolling()
    }

    /** Cancels a running download or deletes a finished one, including its file. */
    fun remove(key: String) = send(
        { DownloadService.sendRemoveDownload(context, VideoDownloadService::class.java, key, false) },
        { manager.removeDownload(key) }
    )

    private fun send(viaService: () -> Unit, direct: () -> Unit) {
        try { viaService() } catch (_: Exception) { direct() }
    }

    // ------------------------------------------------------------------ queries

    fun storageInfo(): StorageInfo {
        val dir = MediaStorage.dir(context)
        return StorageInfo(MediaStorage.freeBytes(dir), MediaStorage.totalBytes(dir), cache.cacheSpace)
    }

    /** What the player should load: the offline copy when the download is complete and intact, otherwise the HTTPS URL. */
    suspend fun mediaItemFor(video: VideoItem): MediaItem = withContext(Dispatchers.IO) {
        if (video.isDownloaded) {
            val d = runCatching { manager.downloadIndex.getDownload(video.mediaKey) }.getOrNull()
            if (d != null && d.state == Download.STATE_COMPLETED) return@withContext d.request.toMediaItem()
        }
        MediaItem.Builder().setMediaId(video.mediaKey).setUri(video.videoUrl).build()
    }

    /**
     * Video heights (only the standard 360/480/720/1080 ones) that the source really offers. Empty for a plain MP4 or when the
     * source cannot be inspected, so no quality the source lacks is ever shown.
     */
    suspend fun availableHeights(video: VideoItem): List<Int> = withContext(Dispatchers.Main) {
        if (Util.inferContentType(Uri.parse(video.videoUrl)) == C.CONTENT_TYPE_OTHER) return@withContext emptyList()
        val helper = withTimeoutOrNull(15_000) { prepareHelper(video) } ?: return@withContext emptyList()
        try {
            val heights = HashSet<Int>()
            val info = helper.getMappedTrackInfo(0)
            for (r in 0 until info.rendererCount) {
                if (info.getRendererType(r) != C.TRACK_TYPE_VIDEO) continue
                val groups = info.getTrackGroups(r)
                for (g in 0 until groups.length) for (t in 0 until groups[g].length) heights += groups[g].getFormat(t).height
            }
            VideoSourcePolicy.standardQualities(heights).takeIf { it.size >= 2 } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        } finally {
            helper.release()
        }
    }

    // ------------------------------------------------------------------ housekeeping

    /** Brings Room in line with Media3's own download index (after a process restart, or files removed by the system). */
    suspend fun reconcile() = withContext(Dispatchers.IO) {
        val known = HashMap<String, Download>()
        try {
            manager.downloadIndex.getDownloads().use { cursor -> while (cursor.moveToNext()) cursor.download.let { known[it.request.id] = it } }
        } catch (_: IOException) {
            return@withContext
        }
        downloadedDao.getAll().forEach { row ->
            val media = mediaDao.getById(row.mediaId)
            if (media == null || known[media.mediaKey] == null) downloadedDao.deleteFor(row.mediaId)
        }
        known.values.forEach { mirror(it, null) }
        if (manager.currentDownloads.isNotEmpty()) startPolling()
    }

    // ------------------------------------------------------------------ internals

    private suspend fun buildRequest(video: VideoItem, quality: Int?): DownloadRequest? {
        val uri = Uri.parse(video.videoUrl)
        if (Util.inferContentType(uri) == C.CONTENT_TYPE_OTHER) return DownloadRequest.Builder(video.mediaKey, uri).build()
        return withContext(Dispatchers.Main) {
            val helper = prepareHelper(video) ?: return@withContext null
            try {
                if (quality != null) {
                    val params = DefaultTrackSelector.Parameters.getDefaults(context).buildUpon().setMaxVideoSize(Int.MAX_VALUE, quality).build()
                    for (p in 0 until helper.periodCount) {
                        helper.clearTrackSelections(p)
                        helper.addTrackSelection(p, params)
                    }
                }
                helper.getDownloadRequest(video.mediaKey, null)
            } catch (_: Exception) {
                null
            } finally {
                helper.release()
            }
        }
    }

    private suspend fun prepareHelper(video: VideoItem): DownloadHelper? = suspendCancellableCoroutine { cont ->
        val item = MediaItem.Builder().setUri(video.videoUrl).setMediaId(video.mediaKey).build()
        val helper = DownloadHelper.forMediaItem(context, item, DefaultRenderersFactory(context), sources.upstream)
        cont.invokeOnCancellation { helper.release() }
        helper.prepare(object : DownloadHelper.Callback {
            override fun onPrepared(helper: DownloadHelper) { if (cont.isActive) cont.resume(helper) }
            override fun onPrepareError(helper: DownloadHelper, e: IOException) { helper.release(); if (cont.isActive) cont.resume(null) }
        })
    }

    private fun startPolling() {
        if (polling?.isActive == true) return
        // Media3 reports progress only through polling; 700 ms keeps the progress bar smooth without hammering the database.
        polling = scope.launch {
            while (true) {
                val active = manager.currentDownloads
                if (active.isEmpty()) break
                active.forEach { mirror(it, null) }
                delay(700)
            }
        }
    }

    private suspend fun mirror(download: Download, error: Exception?) {
        if (download.state == Download.STATE_REMOVING) return
        val media = mediaDao.getByKey(download.request.id) ?: return
        val existing = downloadedDao.get(media.id)
        var state = when (download.state) {
            Download.STATE_COMPLETED -> DownloadState.COMPLETED
            Download.STATE_FAILED -> DownloadState.FAILED
            Download.STATE_DOWNLOADING -> DownloadState.DOWNLOADING
            Download.STATE_STOPPED -> DownloadState.PAUSED
            else -> if (manager.notMetRequirements != 0) DownloadState.WAITING_FOR_NETWORK else DownloadState.QUEUED
        }
        var failure: DownloadFailure? = null
        if (state == DownloadState.COMPLETED && !verify(download)) {
            state = DownloadState.FAILED
            failure = DownloadFailure.INTEGRITY
        } else if (state == DownloadState.FAILED) {
            failure = failureOf(error) ?: DownloadFailure.from(existing?.failureReason) ?: DownloadFailure.UNKNOWN
        }
        val total = download.contentLength.takeIf { it > 0 } ?: -1L
        val pct = if (state == DownloadState.COMPLETED) 100f else download.percentDownloaded.takeIf { it >= 0f } ?: 0f
        val now = System.currentTimeMillis()
        downloadedDao.upsert(
            DownloadedMediaEntity(
                mediaId = media.id, state = state.name, bytesDownloaded = download.bytesDownloaded, totalBytes = total,
                percent = pct, qualityHeight = existing?.qualityHeight, failureReason = failure?.name, updatedAt = now,
                completedAt = if (state == DownloadState.COMPLETED) existing?.completedAt ?: now else null
            )
        )
    }

    private fun failureOf(error: Exception?): DownloadFailure? {
        if (MediaStorage.freeBytes(MediaStorage.dir(context)) < MediaStorage.LOW_STORAGE_BYTES) return DownloadFailure.STORAGE
        if (error == null) return null
        val chain = generateSequence<Throwable>(error) { it.cause }.toList()
        return when {
            chain.any { it.message?.contains("ENOSPC", true) == true || it.message?.contains("No space left", true) == true } -> DownloadFailure.STORAGE
            chain.any { it is HttpDataSource.HttpDataSourceException || it is java.net.UnknownHostException || it is java.net.SocketException } -> DownloadFailure.NETWORK
            else -> DownloadFailure.UNKNOWN
        }
    }

    /** A completed download must hold as many bytes as the server announced, and (for plain files) the cache must cover the whole file. */
    private fun verify(d: Download): Boolean {
        if (d.bytesDownloaded <= 0L) return false
        if (d.contentLength > 0 && d.bytesDownloaded < d.contentLength) return false
        if (Util.inferContentType(d.request.uri, d.request.mimeType) == C.CONTENT_TYPE_OTHER) {
            val key = d.request.customCacheKey ?: d.request.uri.toString()
            val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
            if (length > 0 && !cache.isCached(key, 0, length)) return false
        }
        return true
    }

    companion object { const val USER_PAUSED = 1 }
}
