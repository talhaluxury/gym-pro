package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.BodyMuscle
import com.gympro.app.domain.logic.MuscleExerciseHit
import com.gympro.app.domain.logic.MuscleInvolvement
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.anatomy.AnatomyView
import com.gympro.app.presentation.components.anatomy.SideToggle
import com.gympro.app.presentation.components.anatomy.anatomyDescription
import com.gympro.app.presentation.components.anatomy.muscleInvolvement
import com.gympro.app.presentation.theme.GymColors

/**
 * Tap a muscle on the front or back diagram (or pick it from the list) to see every library exercise that trains it,
 * split into beginner / intermediate / advanced, with a flag showing which ones have a video. Works offline.
 */
@Composable
fun MuscleMapScreen(onBack: () -> Unit, onOpenExercise: (Long) -> Unit, vm: MuscleMapViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val urdu = currentLocale().language == "ur"
    val muscles = BodyMuscle.values().filter { it.isOn(state.side) }
    val selected = state.selected

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.muscle_map_title), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.muscle_map_subtitle), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            SideToggle(state.side, vm::setSide)

            val inv = MuscleInvolvement(primary = setOfNotNull(selected), secondary = emptySet())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                AnatomyView(
                    side = state.side, primary = inv.primary, secondary = inv.secondary,
                    description = anatomyDescription(state.side, inv),
                    modifier = Modifier.weight(1f).heightIn(max = 340.dp), onMuscleTap = vm::select
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot(GymColors.MusclePrimary, stringResource(R.string.anatomy_primary))
                    LegendDot(GymColors.MuscleSecondary, stringResource(R.string.anatomy_secondary))
                    GymSurfaceCard(borderColor = GymColors.MusclePrimary.copy(alpha = 0.4f)) {
                        if (selected == null) {
                            Text(stringResource(R.string.muscle_map_pick), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                        } else {
                            Text(if (urdu) selected.nameUr else selected.nameEn, style = MaterialTheme.typography.titleLarge)
                            Text(if (urdu) selected.nameEn else selected.nameUr, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                            if (state.total > 0) {
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.muscle_map_count_fmt, state.total), style = MaterialTheme.typography.bodySmall, color = GymColors.Orange)
                            }
                        }
                    }
                }
            }

            // The same choices as a list: easier to hit than a small region, and the only route for screen-reader users.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(muscles, key = { it.name }) { m ->
                    ChoicePill(if (urdu) m.shortUr else m.nameEn, m == selected, { vm.select(m) }, Modifier.widthIn(min = 96.dp))
                }
            }

            if (selected != null) MuscleResults(selected, state, onOpenExercise)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MuscleResults(muscle: BodyMuscle, state: MuscleMapState, onOpenExercise: (Long) -> Unit) {
    if (state.total == 0) {
        GymSurfaceCard { Text(stringResource(R.string.muscle_map_none), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary) }
        return
    }
    state.results.forEach { (level, hits) ->
        Text(difficultyLabel(level), style = MaterialTheme.typography.titleMedium, color = GymColors.Orange)
        hits.forEach { hit -> ExerciseHitRow(hit, hit.exercise.id in state.withVideo, onOpenExercise) }
    }
}

@Composable
private fun ExerciseHitRow(hit: MuscleExerciseHit, hasVideo: Boolean, onOpen: (Long) -> Unit) {
    val e = hit.exercise
    GymSurfaceCard(onClick = { onOpen(e.id) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val inv = remember(e.id) { e.muscleInvolvement() }
            Box(
                Modifier.size(width = 56.dp, height = 72.dp).clip(RoundedCornerShape(12.dp)).background(GymColors.Background.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                AnatomyView(side = inv.preferredSide(), primary = inv.primary, secondary = inv.secondary, description = "", modifier = Modifier.height(66.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(e.displayName(), style = MaterialTheme.typography.titleMedium)
                e.equipment?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    InfoChip(
                        stringResource(if (hit.isPrimary) R.string.muscle_map_main else R.string.muscle_map_assist),
                        color = if (hit.isPrimary) GymColors.Orange else GymColors.PurpleLight
                    )
                    InfoChip(muscleLabel(e.muscleGroup), color = GymColors.TextSecondary)
                }
            }
            val tint = if (hasVideo) GymColors.Success else GymColors.TextSecondary
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (hasVideo) Icons.Filled.Videocam else Icons.Filled.VideocamOff, null, tint = tint)
                Text(
                    stringResource(if (hasVideo) R.string.muscle_map_has_video else R.string.muscle_map_no_video),
                    style = MaterialTheme.typography.labelSmall, color = tint
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(color)
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
