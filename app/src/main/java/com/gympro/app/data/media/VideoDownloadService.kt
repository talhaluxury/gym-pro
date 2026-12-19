@file:OptIn(UnstableApi::class)

package com.gympro.app.data.media

import android.app.Notification
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import com.gympro.app.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Keeps user-started downloads running while the app is in the background (foreground service of type dataSync, with an ongoing
 * notification). No scheduler: nothing restarts by itself after a reboot, downloads only run because the user started them.
 */
@AndroidEntryPoint
class VideoDownloadService : DownloadService(
    NOTIFICATION_ID, DownloadService.DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL, CHANNEL_ID,
    R.string.download_channel_name, R.string.download_channel_description
) {
    @Inject lateinit var videoDownloads: VideoDownloadManager

    override fun getDownloadManager(): DownloadManager = videoDownloads.manager

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(downloads: MutableList<Download>, notMetRequirements: Int): Notification =
        DownloadNotificationHelper(this, CHANNEL_ID)
            .buildProgressNotification(this, R.drawable.ic_notification, null, null, downloads, notMetRequirements)

    companion object {
        const val CHANNEL_ID = "gympro_downloads"
        const val NOTIFICATION_ID = 7106
    }
}
