package com.gympro.app.presentation.screens.video

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gympro.app.R
import com.gympro.app.domain.model.DownloadFailure
import com.gympro.app.domain.model.DownloadState
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients
import java.util.Locale

@Composable
fun formatBytes(bytes: Long): String = Formatter.formatFileSize(LocalContext.current, bytes.coerceAtLeast(0L))

fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

/** English or Urdu exercise name, whichever the app language needs. */
@Composable
fun VideoItem.displayName(): String {
    val ur = androidx.compose.ui.platform.LocalConfiguration.current.locales.get(0).language == "ur"
    return title?.takeIf { it.isNotBlank() } ?: if (ur && !exerciseNameUr.isNullOrBlank()) exerciseNameUr else exerciseName
}

/** Thumbnail from the source when it has one (needs a network the first time), otherwise a gradient with a play icon. */
@Composable
fun VideoThumbnail(video: VideoItem, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(GymGradients.Hero), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.PlayCircle, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(36.dp))
        if (video.thumbnailUrl != null) {
            AsyncImage(model = video.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
        video.durationMs?.let {
            Text(
                formatDuration(it), style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/** "Downloaded" / "Online only" / progress text: always makes clear whether the video works without internet. */
@Composable
fun VideoAvailabilityChip(video: VideoItem) {
    val (icon, text, color) = when (video.downloadState) {
        DownloadState.COMPLETED -> Triple(Icons.Filled.DownloadDone, stringResource(R.string.video_downloaded), GymColors.Success)
        DownloadState.DOWNLOADING -> Triple(Icons.Filled.Download, stringResource(R.string.video_downloading_pct, video.downloadPercent.toInt()), GymColors.Orange)
        DownloadState.QUEUED -> Triple(Icons.Filled.Download, stringResource(R.string.video_queued), GymColors.Orange)
        DownloadState.WAITING_FOR_NETWORK -> Triple(Icons.Filled.CloudOff, stringResource(R.string.video_waiting_network), GymColors.Orange)
        DownloadState.PAUSED -> Triple(Icons.Filled.Pause, stringResource(R.string.video_paused), GymColors.PurpleLight)
        DownloadState.FAILED -> Triple(Icons.Filled.ErrorOutline, stringResource(R.string.video_failed), GymColors.Error)
        null -> Triple(Icons.Filled.Cloud, stringResource(R.string.video_online_only), GymColors.TextSecondary)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

@Composable
fun failureText(f: DownloadFailure?): String = stringResource(
    when (f) {
        DownloadFailure.STORAGE -> R.string.download_err_storage
        DownloadFailure.NETWORK -> R.string.download_err_network
        DownloadFailure.INTEGRITY -> R.string.download_err_integrity
        else -> R.string.download_err_unknown
    }
)
