@file:OptIn(UnstableApi::class)

package com.gympro.app.presentation.screens.video

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.gympro.app.R
import com.gympro.app.domain.model.DownloadState
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.workout.InfoChip
import com.gympro.app.presentation.screens.workout.difficultyLabel
import com.gympro.app.presentation.screens.workout.muscleLabel
import com.gympro.app.presentation.theme.GymColors
import kotlinx.coroutines.delay

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private fun speedLabel(speed: Float): String = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()

@Composable
fun VideoPlayerScreen(onBack: () -> Unit, onOpenExercise: (Long) -> Unit, vm: VideoPlayerViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val video by vm.video.collectAsStateWithLifecycle()
    val exercise by vm.exercise.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val snackbar = remember { SnackbarHostState() }

    // ---- fullscreen = user toggle or a landscape device. Rotation is never blocked.
    var userFullscreen by rememberSaveable { mutableStateOf(false) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val fullscreen = userFullscreen || landscape
    fun exitFullscreen() {
        userFullscreen = false
        if (landscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    LaunchedEffect(userFullscreen, landscape) {
        if (!userFullscreen && !landscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    DisposableEffect(fullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(Unit) { onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED } }
    BackHandler(enabled = fullscreen) { exitFullscreen() }

    // ---- lifecycle-aware: pause and save the position whenever the screen leaves the foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.onScreenStopped() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(context.getString(it)) } }
    LaunchedEffect(video?.downloadState) { vm.refreshStorage() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (!fullscreen) GymTopBar(video?.displayName() ?: stringResource(R.string.title_video_library), onBack = onBack)
            PlayerBox(
                vm = vm, ui = ui, fullscreen = fullscreen,
                onToggleFullscreen = {
                    if (fullscreen) exitFullscreen() else { userFullscreen = true; activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
                },
                modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                video = video
            )
            if (!fullscreen) {
                when {
                    ui.notFound -> EmptyState(stringResource(R.string.video_not_found), "", Icons.Filled.OndemandVideo)
                    video != null -> VideoDetails(vm, video!!, exercise, onOpenExercise)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    val choices by vm.qualityChoices.collectAsStateWithLifecycle()
    choices?.let { heights ->
        AlertDialog(
            onDismissRequest = vm::dismissQualityChoices,
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.video_choose_quality)) },
            text = {
                Column {
                    TextButton(onClick = { vm.startDownload(null) }) { Text(stringResource(R.string.video_quality_best), color = GymColors.PurpleLight) }
                    heights.sortedDescending().forEach { h ->
                        TextButton(onClick = { vm.startDownload(h) }) { Text(stringResource(R.string.video_quality_p, h), color = GymColors.PurpleLight) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::dismissQualityChoices) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}

@Composable
private fun PlayerBox(
    vm: VideoPlayerViewModel, ui: PlayerUiState, fullscreen: Boolean, onToggleFullscreen: () -> Unit,
    modifier: Modifier, video: VideoItem?
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var touch by remember { mutableIntStateOf(0) }
    val alwaysShow = !ui.isPlaying || ui.error != null || ui.ended
    LaunchedEffect(controlsVisible, ui.isPlaying, touch) {
        if (controlsVisible && ui.isPlaying) { delay(3_000); controlsVisible = false }
    }
    val showControls = controlsVisible || alwaysShow

    Box(modifier.background(Color.Black).clickable { controlsVisible = !controlsVisible; touch++ }) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = vm.player
                }
            },
            update = { it.player = vm.player; it.keepScreenOn = ui.isPlaying },
            onRelease = { it.player = null },
            modifier = Modifier.matchParentSize()
        )
        if ((ui.loading || ui.isBuffering) && ui.error == null) {
            CircularProgressIndicator(color = GymColors.Orange, modifier = Modifier.align(Alignment.Center))
        }
        ui.error?.let { err ->
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (err == PlayerError.NETWORK) Icons.Filled.CloudOff else Icons.Filled.ErrorOutline, null, tint = GymColors.Orange, modifier = Modifier.size(36.dp))
                Text(
                    stringResource(
                        when {
                            err == PlayerError.NETWORK && video?.isDownloaded != true -> R.string.player_err_offline
                            err == PlayerError.NETWORK -> R.string.player_err_network
                            err == PlayerError.SOURCE -> R.string.player_err_source
                            else -> R.string.player_err_generic
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                PrimaryButton(stringResource(R.string.action_retry), vm::retry, leadingIcon = Icons.Filled.Refresh)
            }
        }
        if (showControls && ui.error == null && !ui.loading) PlayerControls(vm, ui, fullscreen, onToggleFullscreen) { touch++ }
    }
}

@Composable
private fun BoxScope.PlayerControls(vm: VideoPlayerViewModel, ui: PlayerUiState, fullscreen: Boolean, onToggleFullscreen: () -> Unit, onInteract: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var speedMenu by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var volumeMenu by remember { mutableStateOf(false) }
    val duration = ui.durationMs.coerceAtLeast(1)
    val fraction = if (dragging) dragValue else (ui.positionMs.toFloat() / duration).coerceIn(0f, 1f)

    Box(Modifier.matchParentSize().background(Color(0x66000000)))
    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.seekBy(-10_000); onInteract() }) { Icon(Icons.Filled.Replay10, stringResource(R.string.player_back_10), tint = Color.White, modifier = Modifier.size(36.dp)) }
        IconButton(onClick = { vm.togglePlay(); onInteract() }, modifier = Modifier.size(64.dp)) {
            Icon(
                if (ui.isPlaying) Icons.Filled.Pause else if (ui.ended) Icons.Filled.Replay else Icons.Filled.PlayArrow,
                stringResource(if (ui.isPlaying) R.string.action_pause else R.string.action_start), tint = Color.White, modifier = Modifier.size(48.dp)
            )
        }
        IconButton(onClick = { vm.seekBy(10_000); onInteract() }) { Icon(Icons.Filled.Forward10, stringResource(R.string.player_forward_10), tint = Color.White, modifier = Modifier.size(36.dp)) }
    }
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp)) {
        Slider(
            value = fraction,
            onValueChange = { dragging = true; dragValue = it; onInteract() },
            onValueChangeFinished = { vm.seekTo((dragValue * duration).toLong()); dragging = false },
            colors = SliderDefaults.colors(thumbColor = GymColors.Orange, activeTrackColor = GymColors.Orange, inactiveTrackColor = Color(0x55FFFFFF))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${formatDuration(if (dragging) (dragValue * duration).toLong() else ui.positionMs)} / ${formatDuration(ui.durationMs)}", style = MaterialTheme.typography.labelMedium, color = Color.White)
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { volumeMenu = true; onInteract() }) {
                    Icon(if (ui.muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, stringResource(R.string.player_volume), tint = Color.White)
                }
                DropdownMenu(volumeMenu, { volumeMenu = false }) {
                    Column(Modifier.width(200.dp).padding(horizontal = 12.dp)) {
                        Slider(ui.volume, { vm.setVolume(it) })
                        TextButton(onClick = { vm.toggleMute() }) { Text(stringResource(if (ui.muted) R.string.player_unmute else R.string.player_mute)) }
                    }
                }
            }
            Box {
                TextButton(onClick = { speedMenu = true; onInteract() }) { Text(stringResource(R.string.player_speed_x, speedLabel(ui.speed)), color = Color.White) }
                DropdownMenu(speedMenu, { speedMenu = false }) {
                    SPEEDS.forEach { sp ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_speed_x, speedLabel(sp)), color = if (sp == ui.speed) GymColors.Orange else Color.Unspecified) },
                            onClick = { vm.setSpeed(sp); speedMenu = false }
                        )
                    }
                }
            }
            if (ui.qualities.isNotEmpty()) Box {
                IconButton(onClick = { qualityMenu = true; onInteract() }) { Icon(Icons.Filled.HighQuality, stringResource(R.string.player_quality), tint = Color.White) }
                DropdownMenu(qualityMenu, { qualityMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.video_quality_auto), color = if (ui.selectedQuality == null) GymColors.Orange else Color.Unspecified) },
                        onClick = { vm.setQuality(null); qualityMenu = false }
                    )
                    ui.qualities.sortedDescending().forEach { h ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.video_quality_p, h), color = if (ui.selectedQuality == h) GymColors.Orange else Color.Unspecified) },
                            onClick = { vm.setQuality(h); qualityMenu = false }
                        )
                    }
                }
            }
            IconButton(onClick = { onToggleFullscreen(); onInteract() }) {
                Icon(if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, stringResource(R.string.player_fullscreen), tint = Color.White)
            }
        }
    }
}

@Composable
private fun VideoDetails(vm: VideoPlayerViewModel, video: VideoItem, exercise: Exercise?, onOpenExercise: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(video.displayName(), style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoChip(muscleLabel(video.muscleGroup))
                    InfoChip(difficultyLabel(video.difficulty), color = GymColors.Orange)
                    video.equipment?.let { InfoChip(it, color = GymColors.TextSecondary) }
                }
                VideoAvailabilityChip(video)
            }
            IconButton(onClick = vm::toggleFavorite) {
                Icon(
                    if (video.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    stringResource(if (video.isFavorite) R.string.video_unfavorite else R.string.video_favorite),
                    tint = if (video.isFavorite) GymColors.Orange else GymColors.TextSecondary
                )
            }
        }
        DownloadPanel(vm, video)
        exercise?.let { ex ->
            GymSurfaceCard {
                Text(stringResource(R.string.video_how_to), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                TextBlock(ex.instructions, numbered = true)
                if (ex.formGuidance.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.video_form_tips), style = MaterialTheme.typography.titleSmall, color = GymColors.Success)
                    Spacer(Modifier.height(4.dp))
                    TextBlock(ex.formGuidance, numbered = false)
                }
                if (ex.commonMistakes.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.video_mistakes), style = MaterialTheme.typography.titleSmall, color = GymColors.Orange)
                    Spacer(Modifier.height(4.dp))
                    TextBlock(ex.commonMistakes, numbered = false)
                }
            }
            SecondaryButton(stringResource(R.string.video_open_exercise), { onOpenExercise(ex.id) }, leadingIcon = Icons.Filled.FitnessCenter)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TextBlock(lines: List<String>, numbered: Boolean) {
    lines.forEachIndexed { i, line ->
        Text(
            (if (numbered) "${i + 1}. " else "• ") + line,
            style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.padding(vertical = 2.dp)
        )
    }
}

/** Download / pause / resume / cancel / delete for one video, with progress, size and free-storage info. */
@Composable
private fun DownloadPanel(vm: VideoPlayerViewModel, video: VideoItem) {
    val preparing by vm.preparingDownload.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    GymSurfaceCard {
        Text(stringResource(R.string.video_offline_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        when (video.downloadState) {
            null -> {
                Text(stringResource(R.string.video_offline_hint), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                Spacer(Modifier.height(10.dp))
                PrimaryButton(stringResource(R.string.video_download), vm::onDownloadClick, loading = preparing, leadingIcon = Icons.Filled.Download)
            }
            DownloadState.COMPLETED -> {
                Text(
                    stringResource(R.string.video_saved_offline_size, formatBytes(video.bytesDownloaded)) +
                        (video.qualityHeight?.let { " · " + stringResource(R.string.video_quality_p, it) } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = GymColors.Success
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton(stringResource(R.string.video_delete_download), { confirmDelete = true }, leadingIcon = Icons.Filled.Delete)
            }
            DownloadState.FAILED -> {
                Text(failureText(video.failure), style = MaterialTheme.typography.bodyMedium, color = GymColors.Error)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(stringResource(R.string.action_retry), vm::onDownloadClick, Modifier.weight(1f), loading = preparing, leadingIcon = Icons.Filled.Refresh)
                    SecondaryButton(stringResource(R.string.action_cancel), vm::removeDownload, Modifier.weight(1f))
                }
            }
            else -> {
                LinearProgressIndicator(
                    progress = { (video.downloadPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), color = GymColors.Orange, trackColor = GymColors.Border
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.video_progress_line, video.downloadPercent.toInt(), formatBytes(video.bytesDownloaded)),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (video.isPaused) PrimaryButton(stringResource(R.string.action_resume), vm::resumeDownload, Modifier.weight(1f), leadingIcon = Icons.Filled.PlayArrow)
                    else SecondaryButton(stringResource(R.string.action_pause), vm::pauseDownload, Modifier.weight(1f), leadingIcon = Icons.Filled.Pause)
                    SecondaryButton(stringResource(R.string.action_cancel), vm::removeDownload, Modifier.weight(1f), leadingIcon = Icons.Filled.Close)
                }
            }
        }
        storage?.let {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.storage_free_line, formatBytes(it.freeBytes)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.video_delete_download)) },
            text = { Text(stringResource(R.string.video_delete_download_msg)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.removeDownload() }) { Text(stringResource(R.string.action_delete), color = GymColors.Error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}
