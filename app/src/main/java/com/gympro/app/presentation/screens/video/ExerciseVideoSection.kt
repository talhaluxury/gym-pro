package com.gympro.app.presentation.screens.video

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gympro.app.R
import com.gympro.app.domain.model.AddVideoResult
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.model.VideoSource
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.workout.InfoChip
import com.gympro.app.presentation.theme.GymColors

/** "Demonstration video" card on the exercise detail screen (the exercise library itself is Agent 3's and is only linked to). */
@Composable
fun ExerciseVideoSection(exerciseId: Long, onOpenVideo: (Long) -> Unit, exerciseName: String, vm: VideoLinkViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val videos by remember(exerciseId) { vm.videosFor(exerciseId) }.collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    GymSurfaceCard {
        Text(stringResource(R.string.exercise_video_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        if (videos.isEmpty()) {
            Text(stringResource(R.string.exercise_video_none), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            Spacer(Modifier.height(10.dp))
            SecondaryButton(stringResource(R.string.video_search_youtube), {
                val query = Uri.encode("$exerciseName exercise proper form tutorial")
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$query")))
                }
            }, leadingIcon = Icons.Filled.Search)
            Spacer(Modifier.height(6.dp))
            SecondaryButton(stringResource(R.string.video_add_link), { showAdd = true }, leadingIcon = Icons.Filled.Add)
        } else {
            videos.forEach { v ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VideoThumbnail(v, Modifier.width(112.dp).aspectRatio(16f / 9f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VideoAvailabilityChip(v)
                        PrimaryButton(stringResource(R.string.video_watch), { onOpenVideo(v.mediaId) }, leadingIcon = Icons.Filled.PlayArrow)
                    }
                }
                if (v.source == VideoSource.USER) {
                    Row {
                        TextButton(onClick = { showAdd = true }) { Text(stringResource(R.string.video_replace_link), color = GymColors.Orange) }
                        TextButton(onClick = { vm.remove(v.mediaId) }) { Text(stringResource(R.string.video_remove_link), color = GymColors.TextSecondary) }
                    }
                }
            }
        }
    }
    if (showAdd) AddVideoLinkDialog(exerciseId = exerciseId, onDismiss = { showAdd = false })
}

/**
 * Attach an HTTPS video link to an exercise. Nothing is fetched or downloaded here; the user confirms they may use the video.
 * [exerciseId] == null lets the user pick the exercise first.
 */
@Composable
fun AddVideoLinkDialog(exerciseId: Long?, onDismiss: () -> Unit, vm: VideoLinkViewModel = hiltViewModel()) {
    var pickedId by remember { mutableStateOf(exerciseId) }
    var search by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var allowed by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val matches by vm.exerciseMatches.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = { Text(stringResource(R.string.video_add_link)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (exerciseId == null) {
                    CustomTextField(search, { search = it; vm.search(it); pickedId = null }, stringResource(R.string.search_exercises), leadingIcon = Icons.Filled.Search)
                    if (pickedId == null) matches.forEach { e ->
                        TextButton(onClick = { pickedId = e.id; search = e.name; vm.search("") }) { Text(e.name, color = GymColors.PurpleLight) }
                    }
                }
                CustomTextField(url, { url = it; error = null }, stringResource(R.string.video_url_label), keyboardType = KeyboardType.Uri)
                CustomTextField(title, { title = it }, stringResource(R.string.video_title_optional))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(allowed, { allowed = it })
                    Text(stringResource(R.string.video_rights_confirm), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                }
                error?.let { Text(stringResource(it), color = GymColors.Error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = allowed && pickedId != null && url.isNotBlank(),
                onClick = {
                    vm.save(pickedId!!, url, title) { result ->
                        when (result) {
                            AddVideoResult.ADDED, AddVideoResult.UPDATED -> onDismiss()
                            AddVideoResult.INVALID_URL -> error = R.string.video_url_invalid
                            AddVideoResult.EXERCISE_NOT_FOUND -> error = R.string.exercise_not_found
                        }
                    }
                }
            ) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
}
