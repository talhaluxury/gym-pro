@file:OptIn(UnstableApi::class)

package com.gympro.app.presentation.screens.video

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.gympro.app.R
import com.gympro.app.data.media.PlaybackController
import com.gympro.app.domain.logic.VideoSourcePolicy
import com.gympro.app.domain.model.DownloadStartResult
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.StorageInfo
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PlayerError { NETWORK, SOURCE, OTHER }

data class PlayerUiState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val ended: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val error: PlayerError? = null,
    /** Standard heights the stream really offers (empty for a plain MP4 => no quality menu). */
    val qualities: List<Int> = emptyList(),
    /** null = Auto */
    val selectedQuality: Int? = null
) { val muted: Boolean get() = volume == 0f }

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val playback: PlaybackController,
    observeVideo: ObserveVideoUseCase,
    workouts: WorkoutRepository,
    private val toggleFavoriteUc: ToggleFavoriteVideoUseCase,
    private val recordWatchUc: RecordVideoWatchUseCase,
    private val resumePosition: GetResumePositionUseCase,
    private val downloads: VideoDownloadUseCase
) : ViewModel() {
    private val mediaId: Long = savedState.get<Long>(Routes.ARG_MEDIA_ID) ?: -1L

    /** Owned by the ViewModel so rotation / fullscreen changes never restart playback. Released in [onCleared]. */
    val player: ExoPlayer = playback.createPlayer()

    val video: StateFlow<VideoItem?> = observeVideo(mediaId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val exercise: StateFlow<Exercise?> = video.map { it?.exerciseId }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else workouts.observeExercise(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _ui = MutableStateFlow(PlayerUiState())
    val ui: StateFlow<PlayerUiState> = _ui.asStateFlow()

    private val _preparingDownload = MutableStateFlow(false)
    val preparingDownload: StateFlow<Boolean> = _preparingDownload.asStateFlow()
    private val _qualityChoices = MutableStateFlow<List<Int>?>(null)
    val qualityChoices: StateFlow<List<Int>?> = _qualityChoices.asStateFlow()
    private val _storage = MutableStateFlow<StorageInfo?>(null)
    val storage: StateFlow<StorageInfo?> = _storage.asStateFlow()
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private var sourceReady = false
    private var firstReady = false
    private var watchRecorded = false
    private var loadedKey: String? = null
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _ui.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) recordWatch()
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) firstReady = true
            _ui.update {
                it.copy(
                    isBuffering = state == Player.STATE_BUFFERING,
                    ended = state == Player.STATE_ENDED,
                    loading = !firstReady && it.error == null,
                    durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET } ?: it.durationMs,
                    error = if (state == Player.STATE_READY) null else it.error
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val kind = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> PlayerError.NETWORK
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> PlayerError.SOURCE
                else -> PlayerError.OTHER
            }
            _ui.update { it.copy(error = kind, loading = false, isBuffering = false, isPlaying = false) }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val heights = HashSet<Int>()
            tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { g ->
                for (i in 0 until g.length) if (g.isTrackSupported(i)) heights += g.getTrackFormat(i).height
            }
            _ui.update { it.copy(qualities = VideoSourcePolicy.standardQualities(heights).takeIf { q -> q.size >= 2 } ?: emptyList()) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            _ui.update { it.copy(speed = playbackParameters.speed) }
        }

        override fun onVolumeChanged(volume: Float) { _ui.update { it.copy(volume = volume) } }
    }

    init {
        player.addListener(listener)
        viewModelScope.launch {
            val first = kotlinx.coroutines.withTimeoutOrNull(3_000) { video.filterNotNull().first() }
            if (first == null) _ui.update { it.copy(loading = false, notFound = true) } else load(first, resume = true)
        }
        viewModelScope.launch {
            // The download finishing mid-playback must not interrupt the stream; the offline copy is used the next time it is opened.
            while (isActive) {
                if (sourceReady) _ui.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0), bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                        durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET } ?: it.durationMs
                    )
                }
                delay(400)
            }
        }
    }

    private suspend fun load(v: VideoItem, resume: Boolean, startAt: Long? = null) {
        val item = playback.mediaItemFor(v)
        val position = startAt ?: if (resume) resumePosition(v.mediaId).let { p -> if (p in 5_000L..Long.MAX_VALUE) p - 2_000L else 0L } else 0L
        loadedKey = v.mediaKey
        firstReady = false
        _ui.update { it.copy(loading = true, error = null, ended = false) }
        player.setMediaItem(item, position)
        player.prepare()
        player.playWhenReady = true
        sourceReady = true
    }

    // ---- controls (called from the UI on the main thread)
    fun togglePlay() {
        if (_ui.value.error != null) return retry()
        if (player.playbackState == Player.STATE_ENDED) { player.seekTo(0); player.play(); return }
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekBy(deltaMs: Long) {
        val d = player.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0, d))
    }

    fun seekTo(positionMs: Long) { player.seekTo(positionMs.coerceAtLeast(0)) }
    fun setSpeed(speed: Float) { player.setPlaybackSpeed(speed) }
    fun setVolume(volume: Float) { player.volume = volume.coerceIn(0f, 1f) }
    fun toggleMute() { player.volume = if (player.volume == 0f) 1f else 0f }

    fun setQuality(height: Int?) {
        val builder = player.trackSelectionParameters.buildUpon()
        player.trackSelectionParameters = if (height == null) builder.clearVideoSizeConstraints().build()
        else builder.setMaxVideoSize(Int.MAX_VALUE, height).build()
        _ui.update { it.copy(selectedQuality = height) }
    }

    /** Re-prepares the source from where it stopped (works after a network loss or a bad download). */
    fun retry() {
        val v = video.value ?: return
        val at = player.currentPosition.coerceAtLeast(0)
        viewModelScope.launch { load(v, resume = false, startAt = at) }
    }

    /** Called when the screen is no longer visible (lifecycle ON_STOP). */
    fun onScreenStopped() {
        player.pause()
        saveWatch()
    }

    fun toggleFavorite() {
        val v = video.value ?: return
        viewModelScope.launch { toggleFavoriteUc(v.mediaId, !v.isFavorite) }
    }

    // ---- downloads
    fun onDownloadClick() {
        val v = video.value ?: return
        if (_preparingDownload.value) return
        viewModelScope.launch {
            _preparingDownload.value = true
            val heights = downloads.probeQualities(v.mediaId)
            _preparingDownload.value = false
            if (heights.size >= 2) _qualityChoices.value = heights else startDownload(null)
        }
    }

    fun dismissQualityChoices() { _qualityChoices.value = null }

    fun startDownload(height: Int?) {
        val v = video.value ?: return
        _qualityChoices.value = null
        viewModelScope.launch {
            val msg = when (downloads.start(v.mediaId, height)) {
                DownloadStartResult.Started -> R.string.download_started
                DownloadStartResult.AlreadyDownloaded -> R.string.download_already_done
                DownloadStartResult.AlreadyInProgress -> R.string.download_already_running
                is DownloadStartResult.InsufficientStorage -> R.string.download_insufficient_storage
                DownloadStartResult.NotAvailable -> R.string.download_not_available
                DownloadStartResult.Error -> R.string.download_err_unknown
            }
            _messages.tryEmit(msg)
            refreshStorage()
        }
    }

    fun pauseDownload() { video.value?.let { v -> viewModelScope.launch { downloads.pause(v.mediaId) } } }
    fun resumeDownload() { video.value?.let { v -> viewModelScope.launch { downloads.resume(v.mediaId) } } }
    fun removeDownload() { video.value?.let { v -> viewModelScope.launch { downloads.remove(v.mediaId); refreshStorage() } } }
    fun refreshStorage() { viewModelScope.launch { _storage.value = downloads.storage() } }

    // ---- watch history
    private fun recordWatch() {
        if (watchRecorded) return
        watchRecorded = true
        saveWatch()
    }

    private fun saveWatch() {
        val v = video.value ?: return
        if (!sourceReady) return
        val pos = player.currentPosition.coerceAtLeast(0)
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        // Near the end the next visit should start from the beginning again.
        val store = if (duration > 0 && pos > duration - 3_000) 0L else pos
        ioScope.launch(NonCancellable) { recordWatchUc(v.mediaId, store) }
    }

    override fun onCleared() {
        saveWatch()
        player.removeListener(listener)
        player.release()
        super.onCleared()
    }
}
