package com.gympro.app.presentation.screens.video

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.StorageInfo
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.usecase.ObserveVideoLibraryUseCase
import com.gympro.app.domain.usecase.VideoDownloadUseCase
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadsUiState(val loaded: Boolean = false, val items: List<VideoItem> = emptyList(), val storage: StorageInfo? = null)

@HiltViewModel
class DownloadManagerViewModel @Inject constructor(
    observeLibrary: ObserveVideoLibraryUseCase,
    private val downloads: VideoDownloadUseCase
) : ViewModel() {
    private val storage = MutableStateFlow<StorageInfo?>(null)

    val state: StateFlow<DownloadsUiState> = combine(observeLibrary().catch { emit(emptyList()) }, storage) { all, s ->
        DownloadsUiState(true, all.filter { it.hasDownloadRecord }.sortedWith(compareBy({ !it.isDownloadActive }, { it.exerciseName })), s)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    init {
        viewModelScope.launch { while (true) { storage.value = downloads.storage(); delay(3_000) } }
    }

    fun pause(id: Long) { viewModelScope.launch { downloads.pause(id) } }
    fun resume(id: Long) { viewModelScope.launch { downloads.resume(id) } }
    fun remove(id: Long) { viewModelScope.launch { downloads.remove(id) } }
    fun retry(id: Long) { viewModelScope.launch { downloads.start(id, null) } }
}

@Composable
fun DownloadManagerScreen(onBack: () -> Unit, onOpenVideo: (Long) -> Unit, vm: DownloadManagerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<VideoItem?>(null) }
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.title_video_downloads), onBack = onBack)
        if (!state.loaded) { LoadingState(); return@Column }
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                state.storage?.let { s ->
                    GymSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Filled.Storage, null, tint = GymColors.PurpleLight)
                            Column {
                                Text(stringResource(R.string.storage_title), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(R.string.storage_free_line, formatBytes(s.freeBytes)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                                Text(stringResource(R.string.storage_videos_line, formatBytes(s.videosBytes)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                            }
                        }
                    }
                }
            }
            if (state.items.isEmpty()) item {
                EmptyState(stringResource(R.string.downloads_empty_title), stringResource(R.string.downloads_empty_body), Icons.Filled.Download)
            }
            items(state.items, key = { it.mediaId }) { v ->
                GymSurfaceCard(onClick = { onOpenVideo(v.mediaId) }, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VideoThumbnail(v, Modifier.width(96.dp).aspectRatio(16f / 9f))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(v.displayName(), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            VideoAvailabilityChip(v)
                            if (v.isDownloaded) Text(formatBytes(v.bytesDownloaded), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                            if (v.isFailed) Text(failureText(v.failure), style = MaterialTheme.typography.bodySmall, color = GymColors.Error)
                            if (v.isDownloadActive || v.isPaused) LinearProgressIndicator(
                                progress = { (v.downloadPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(), color = GymColors.Orange, trackColor = GymColors.Border
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        when {
                            v.isDownloadActive -> IconButton(onClick = { vm.pause(v.mediaId) }) { Icon(Icons.Filled.Pause, stringResource(R.string.action_pause), tint = GymColors.PurpleLight) }
                            v.isPaused -> IconButton(onClick = { vm.resume(v.mediaId) }) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.action_resume), tint = GymColors.PurpleLight) }
                            v.isFailed -> IconButton(onClick = { vm.retry(v.mediaId) }) { Icon(Icons.Filled.Refresh, stringResource(R.string.action_retry), tint = GymColors.PurpleLight) }
                        }
                        IconButton(onClick = { if (v.isDownloaded) toDelete = v else vm.remove(v.mediaId) }) {
                            Icon(if (v.isDownloaded) Icons.Filled.Delete else Icons.Filled.Close, stringResource(if (v.isDownloaded) R.string.action_delete else R.string.action_cancel), tint = GymColors.TextSecondary)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    toDelete?.let { v ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.video_delete_download)) },
            text = { Text(stringResource(R.string.video_delete_download_msg)) },
            confirmButton = { TextButton(onClick = { vm.remove(v.mediaId); toDelete = null }) { Text(stringResource(R.string.action_delete), color = GymColors.Error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}
