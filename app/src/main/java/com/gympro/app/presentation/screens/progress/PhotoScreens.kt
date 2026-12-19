package com.gympro.app.presentation.screens.progress

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.AddPhotoResult
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.usecase.PhotoComparison
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.theme.GymColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------------------------------------------------------------
// Photo timeline
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun ProgressPhotosScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onCompare: (Long, Long) -> Unit,
    vm: ProgressPhotosViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val locale: Locale = LocalConfiguration.current.locales[0]
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val dayFormat = rememberDateFormatter(java.time.format.FormatStyle.SHORT)
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    if (!state.loaded) { LoadingState(); return }

    // Newest first, grouped by month: a chronological timeline.
    val groups = remember(state.photos) { state.photos.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) } }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.progress_photos), onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = GymColors.Success, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.photos_privacy_line), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            PrimaryButton(stringResource(R.string.progress_add_photo), onClick = onAdd, leadingIcon = Icons.Filled.Add)
            if (state.photos.size >= 2) {
                if (!selecting) {
                    SecondaryButton(stringResource(R.string.photos_compare), onClick = { selecting = true; selected = emptyList() }, leadingIcon = Icons.Filled.CompareArrows)
                } else {
                    Text(stringResource(R.string.photos_select_two, selected.size), style = MaterialTheme.typography.bodyMedium, color = GymColors.Orange)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(stringResource(R.string.action_cancel), onClick = { selecting = false; selected = emptyList() }, modifier = Modifier.weight(1f))
                        PrimaryButton(
                            stringResource(R.string.photos_compare_now), enabled = selected.size == 2,
                            onClick = { onCompare(selected[0], selected[1]); selecting = false; selected = emptyList() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (state.photos.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.progress_photos_empty_title), stringResource(R.string.progress_photos_empty_body), Icons.Filled.PhotoCamera)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groups.forEach { (month, photos) ->
                    item(key = "h-$month", span = { GridItemSpan(maxLineSpan) }) {
                        Text(monthFormat.format(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    }
                    items(photos, key = { it.id }) { p ->
                        val index = selected.indexOf(p.id)
                        Box(
                            Modifier
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(12.dp))
                                .then(if (index >= 0) Modifier.border(BorderStroke(3.dp, GymColors.Orange), RoundedCornerShape(12.dp)) else Modifier)
                                .clickable {
                                    if (!selecting) onOpenPhoto(p.id)
                                    else selected = if (p.id in selected) selected - p.id else if (selected.size < 2) selected + p.id else selected
                                }
                        ) {
                            PrivatePhoto(p.filePath, p.fileExists, Modifier.fillMaxSize(), contentDescription = stringResource(R.string.photo_open), maxEdge = 360)
                            Text(
                                dayFormat(p.epochDay),
                                style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            if (index >= 0) Icon(Icons.Filled.CheckCircle, null, tint = GymColors.Orange, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Add photo
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun AddPhotoScreen(onBack: () -> Unit, onDone: () -> Unit, vm: AddPhotoViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val pickedUri by vm.pickedUri.collectAsStateWithLifecycle()
    val captureId by vm.captureId.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    var day by rememberSaveable { mutableLongStateOf(NutritionDates.today()) }
    var note by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<Int?>(null) }
    var duplicateOf by remember { mutableStateOf<Long?>(null) }

    // Android Photo Picker: no storage permission is needed (the system lets the user hand over just this picture).
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> vm.onPicked(uri?.toString()) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> vm.onCaptureFinished(ok) }
    val cameraAvailable = remember { cameraSupported(context) }

    ProgressPage(stringResource(R.string.progress_add_photo), onBack) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = GymColors.Success, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.photos_privacy_detail), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }

        val hasPhoto = pickedUri != null || captureId != null
        if (hasPhoto) {
            val captureFile = captureId?.let { File(File(context.cacheDir, "camera"), "$it.jpg") }
            Box(Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(18.dp)).background(GymColors.Card), contentAlignment = Alignment.Center) {
                when {
                    captureFile != null && captureFile.exists() ->
                        PrivatePhoto(captureFile.path, true, Modifier.fillMaxWidth().heightIn(max = 420.dp), contentScale = ContentScale.Fit, maxEdge = 1200)
                    pickedUri != null -> UriPreview(pickedUri!!, Modifier.fillMaxWidth().heightIn(max = 420.dp))
                    else -> Text(stringResource(R.string.photo_no_capture), color = GymColors.TextSecondary, modifier = Modifier.padding(24.dp))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                stringResource(R.string.photo_from_gallery),
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                leadingIcon = Icons.Filled.PhotoLibrary, modifier = Modifier.weight(1f)
            )
            if (cameraAvailable) {
                SecondaryButton(
                    stringResource(R.string.photo_from_camera),
                    onClick = {
                        runCatching { camera.launch(Uri.parse(vm.prepareCapture())) }.onFailure { message = R.string.photo_camera_unavailable }
                    },
                    leadingIcon = Icons.Filled.PhotoCamera, modifier = Modifier.weight(1f)
                )
            }
        }
        if (!cameraAvailable) Text(stringResource(R.string.photo_camera_not_supported), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)

        DateField(stringResource(R.string.field_date), day, { day = it })
        CustomTextField(note, { note = it.take(500) }, stringResource(R.string.field_note_optional), singleLine = false)

        message?.let { ErrorText(stringResource(it)) }
        duplicateOf?.let { existing ->
            Text(stringResource(R.string.photo_duplicate), style = MaterialTheme.typography.bodyMedium, color = GymColors.Orange)
            SecondaryButton(stringResource(R.string.photo_open), onClick = onDone)
        }
        PrimaryButton(stringResource(R.string.action_save), enabled = hasPhoto, loading = saving, onClick = {
            message = null; duplicateOf = null
            vm.save(day, note) { r ->
                when (r) {
                    is AddPhotoResult.Added -> onDone()
                    is AddPhotoResult.Duplicate -> { duplicateOf = r.existingId; vm.clearSelection() }
                    AddPhotoResult.Failed -> message = R.string.photo_save_failed
                }
            }
        })
        SecondaryButton(stringResource(R.string.action_cancel), onClick = { vm.clearSelection(); onBack() })
    }
}

private fun cameraSupported(context: Context): Boolean {
    val pm = context.packageManager
    if (!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) return false
    return Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(pm) != null
}

/** Preview of a picked image (not stored anywhere yet). Orientation is applied so it looks like the saved copy. */
@Composable
private fun UriPreview(uri: String, modifier: Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val u = Uri.parse(uri)
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 1200 && bounds.outHeight / (sample * 2) >= 1200) sample *= 2
                val bmp = resolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                val orientation = resolver.openInputStream(u)?.use { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } ?: 1
                val degrees = when (orientation) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
                if (bmp != null && degrees != 0f) Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true) else bmp
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit) }
}

// ---------------------------------------------------------------------------------------------------------------------
// Full-screen viewer
// ---------------------------------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PhotoViewerScreen(onBack: () -> Unit, onCompare: (Long) -> Unit, vm: PhotoViewerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val format = rememberDateFormatter()
    if (!state.loaded) { LoadingState(); return }
    val photos = state.photos
    if (photos.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(stringResource(R.string.progress_photos), onBack = onBack)
            EmptyState(stringResource(R.string.progress_photos_empty_title), stringResource(R.string.progress_photos_empty_body), Icons.Filled.PhotoCamera)
        }
        return
    }
    val start = photos.indexOfFirst { it.id == vm.initialId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { photos.size }
    val current = photos[pager.currentPage.coerceIn(0, photos.size - 1)]
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { photos[it].id }) { page ->
            ZoomablePhoto(photos[page])
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(format(current.epochDay), style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("${pager.currentPage + 1} / ${photos.size}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
            }
            IconButton(onClick = { onCompare(current.id) }) { Icon(Icons.Filled.CompareArrows, stringResource(R.string.photos_compare), tint = Color.White) }
            IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit), tint = Color.White) }
            IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = Color.White) }
        }
        current.note?.let {
            Text(
                it, style = MaterialTheme.typography.bodyMedium, color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).padding(16.dp)
            )
        }
    }

    if (editing) {
        var day by remember(current.id) { mutableLongStateOf(current.epochDay) }
        var note by remember(current.id) { mutableStateOf(current.note ?: "") }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.photo_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DateField(stringResource(R.string.field_date), day, { day = it })
                    CustomTextField(note, { note = it.take(500) }, stringResource(R.string.field_note_optional), singleLine = false)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.update(current.id, day, note) { ok -> if (ok) editing = false } }) {
                    Text(stringResource(R.string.action_save), color = GymColors.Orange)
                }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
    if (deleting) {
        ConfirmationDialog(
            title = stringResource(R.string.photo_delete_title),
            message = stringResource(R.string.photo_delete_message),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(current.id); deleting = false },
            onDismiss = { deleting = false }
        )
    }
}

/** Pinch to zoom (up to 5x) and pan while zoomed. At 1x one-finger swipes still go to the pager. */
@Composable
private fun ZoomablePhoto(photo: ProgressPhoto) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size >= 2 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            val maxX = box.width * (scale - 1f) / 2f
                            val maxY = box.height * (scale - 1f) / 2f
                            val next = offset + event.calculatePan()
                            offset = if (scale > 1f) Offset(next.x.coerceIn(-maxX, maxX), next.y.coerceIn(-maxY, maxY)) else Offset.Zero
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        PrivatePhoto(
            photo.filePath, photo.fileExists,
            Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            contentDescription = null, contentScale = ContentScale.Fit, maxEdge = 2048
        )
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Before / after comparison
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun PhotoCompareScreen(onBack: () -> Unit, vm: PhotoCompareViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (!state.loaded) { LoadingState(); return }
    var picking by remember { mutableStateOf<Int?>(null) } // 0 = first slot, 1 = second slot

    ProgressPage(stringResource(R.string.compare_title), onBack) {
        if (state.photos.size < 2) {
            GymSurfaceCard { EmptyState(stringResource(R.string.compare_need_two_title), stringResource(R.string.compare_need_two_body), Icons.Filled.PhotoCamera) }
            return@ProgressPage
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PickSlot(stringResource(R.string.compare_earlier), state.photos.firstOrNull { it.id == state.firstId }, Modifier.weight(1f)) { picking = 0 }
            PickSlot(stringResource(R.string.compare_later), state.photos.firstOrNull { it.id == state.secondId }, Modifier.weight(1f)) { picking = 1 }
        }
        val c = state.comparison
        if (c == null) {
            Text(stringResource(R.string.compare_pick_two), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        } else {
            ComparisonView(c, state, vm)
        }
    }

    picking?.let { slot ->
        AlertDialog(
            onDismissRequest = { picking = null },
            containerColor = GymColors.Card,
            title = { Text(stringResource(if (slot == 0) R.string.compare_earlier else R.string.compare_later)) },
            text = {
                val format = rememberDateFormatter(java.time.format.FormatStyle.SHORT)
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 380.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.photos, key = { it.id }) { p ->
                        Box(Modifier.aspectRatio(0.75f).clip(RoundedCornerShape(10.dp)).clickable {
                            if (slot == 0) vm.select(p.id, state.secondId) else vm.select(state.firstId, p.id)
                            picking = null
                        }) {
                            PrivatePhoto(p.filePath, p.fileExists, Modifier.fillMaxSize(), maxEdge = 300)
                            Text(format(p.epochDay), style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 4.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { picking = null }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}

@Composable
private fun PickSlot(caption: String, photo: ProgressPhoto?, modifier: Modifier, onClick: () -> Unit) {
    val format = rememberDateFormatter()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(caption, style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(16.dp)).background(GymColors.Card)
                .border(BorderStroke(1.dp, GymColors.Border), RoundedCornerShape(16.dp)).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) PrivatePhoto(photo.filePath, photo.fileExists, Modifier.fillMaxSize(), maxEdge = 700)
            else Text(stringResource(R.string.compare_tap_choose), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
        }
        if (photo != null) Text(format(photo.epochDay), style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun ComparisonView(c: PhotoComparison, state: CompareUiState, vm: PhotoCompareViewModel) {
    val format = rememberDateFormatter()
    val units = state.units
    val wUnit = weightUnitLabel(units.weight)
    val lUnit = lengthUnitLabel(units.length)
    var note by rememberSaveable(c.earlier.photo.id, c.later.photo.id) { mutableStateOf("") }
    LaunchedEffect(c.earlier.photo.id, c.later.photo.id, state.savedNote) { note = state.savedNote ?: "" }

    // Side by side, exactly as stored: no cropping filters, no retouching.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(c.earlier to R.string.compare_earlier, c.later to R.string.compare_later).forEach { (snap, label) ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PrivatePhoto(snap.photo.filePath, snap.photo.fileExists, Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Fit, maxEdge = 900)
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                Text(format(snap.photo.epochDay), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    Text(stringResource(R.string.compare_days_between, c.daysBetween.toInt()), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)

    SectionHeader(stringResource(R.string.compare_recorded))
    GymSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CompareLine(
                stringResource(R.string.weight_title),
                c.earlier.weight?.let { NumberFormats.weight(it.weightKg, units.weight) },
                c.later.weight?.let { NumberFormats.weight(it.weightKg, units.weight) },
                c.weightChangeKg?.let { NumberFormats.signed1(UnitConverter.kgToDisplay(it, units.weight)) + " " + wUnit }
            )
            c.rows.forEach { r ->
                CompareLine(
                    stringResource(r.field.labelRes()),
                    r.before?.let { NumberFormats.length(it.second, units.length) },
                    r.after?.let { NumberFormats.length(it.second, units.length) },
                    r.deltaCm?.let { NumberFormats.signed1(UnitConverter.cmToDisplay(it, units.length)) + " " + lUnit }
                )
            }
            if (c.earlier.weight == null && c.later.weight == null && c.rows.isEmpty()) {
                Text(stringResource(R.string.compare_no_records), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            }
            Text(stringResource(R.string.compare_nearest_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }

    CustomTextField(note, { note = it.take(500) }, stringResource(R.string.compare_note), singleLine = false)
    SecondaryButton(stringResource(R.string.compare_save_note), onClick = { vm.saveNote(note) })
    Text(stringResource(R.string.compare_disclaimer), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
}

@Composable
private fun CompareLine(label: String, before: String?, after: String?, change: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1.3f))
        Text(before ?: "\u2014", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Text(after ?: "\u2014", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Text(change ?: "\u2014", style = MaterialTheme.typography.titleSmall, color = GymColors.Orange, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
    }
}
