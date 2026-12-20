package com.gympro.app.presentation.screens.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.CompletionTone
import com.gympro.app.domain.logic.NewRecord
import com.gympro.app.domain.logic.RecordKind
import com.gympro.app.domain.model.SessionDetailExercise
import com.gympro.app.domain.model.SessionSet
import com.gympro.app.domain.model.TrackingType
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.screens.workout.BulletSection
import com.gympro.app.presentation.screens.workout.StatTile
import com.gympro.app.presentation.screens.workout.displayName
import com.gympro.app.presentation.screens.workout.durationLabel
import com.gympro.app.presentation.screens.workout.formatClock
import com.gympro.app.presentation.screens.workout.formatWeight
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients

/** Shown right after a guided workout is finished. The history entry already exists by then (written when the session finished). */
@Composable
fun CoachSummaryScreen(
    onDone: () -> Unit,
    onOpenDetail: (sessionId: Long) -> Unit,
    vm: CoachSummaryViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.coach_summary_title))
        val detail = state.detail
        when {
            state.loading -> LoadingState()
            detail == null -> {
                EmptyState(
                    stringResource(R.string.coach_summary_missing), stringResource(R.string.coach_summary_missing_body),
                    Icons.Filled.History, actionLabel = stringResource(R.string.action_back), onAction = onDone
                )
            }
            else -> {
                val s = detail.summary
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Hero(state.tone, s.name)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(stringResource(R.string.coach_stat_total_time), formatClock(s.durationSec.toLong()), Modifier.weight(1f))
                            StatTile(stringResource(R.string.coach_stat_exercises_done), s.exercisesCompleted.toString(), Modifier.weight(1f), accent = GymColors.PurpleLight)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(stringResource(R.string.coach_stat_sets_done), s.totalSets.toString(), Modifier.weight(1f), accent = GymColors.Success)
                            StatTile(stringResource(R.string.coach_stat_reps_done), s.totalReps.toString(), Modifier.weight(1f))
                        }
                        // Volume only means something when weights were logged.
                        if (s.totalVolumeKg > 0f) {
                            StatTile(
                                stringResource(R.string.coach_stat_volume), stringResource(R.string.coach_volume_fmt, formatWeight(s.totalVolumeKg)),
                                Modifier.fillMaxWidth(), accent = GymColors.PurpleLight
                            )
                        }
                    }

                    if (state.records.isNotEmpty()) RecordsCard(state.records)

                    GymSurfaceCard {
                        Text(stringResource(R.string.coach_what_you_did), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        detail.exercises.forEach { ExerciseLine(it) }
                    }

                    GymSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CheckCircle, null, tint = GymColors.Success)
                            Text(stringResource(R.string.coach_saved_history), style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    GymSurfaceCard {
                        BulletSection(
                            stringResource(R.string.coach_recovery_title),
                            listOf(
                                stringResource(R.string.coach_recovery_cooldown), stringResource(R.string.coach_recovery_water),
                                stringResource(R.string.coach_recovery_rest), stringResource(R.string.coach_recovery_sleep),
                                stringResource(R.string.coach_recovery_pain)
                            ),
                            accent = GymColors.Success
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.gympro.app.presentation.components.GradientButton(stringResource(R.string.coach_view_details), { onOpenDetail(s.sessionId) })
                    PrimaryButton(stringResource(R.string.action_done), onDone)
                }
            }
        }
    }
}

@Composable
private fun Hero(tone: CompletionTone, workoutName: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(GymGradients.Hero).padding(20.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.gympro.app.presentation.components.TrophyArt(Modifier.size(132.dp))
            Text(stringResource(R.string.coach_done_title), style = MaterialTheme.typography.headlineMedium, color = GymColors.Orange, textAlign = TextAlign.Center)
            Text(workoutName, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, textAlign = TextAlign.Center)
            Text(
                stringResource(
                    when (tone) {
                        CompletionTone.PERSONAL_BEST -> R.string.coach_msg_record
                        CompletionTone.STRONG -> R.string.coach_msg_strong
                        CompletionTone.SOLID -> R.string.coach_msg_solid
                        CompletionTone.SHORT -> R.string.coach_msg_short
                    }
                ),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecordsCard(records: List<NewRecord>) {
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.EmojiEvents, null, tint = GymColors.Orange)
            Text(stringResource(R.string.coach_new_records), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        records.forEach { r ->
            Text(
                when (r.kind) {
                    RecordKind.MAX_WEIGHT -> stringResource(
                        R.string.coach_record_weight, r.exercise.displayName(), formatWeight(r.value), r.reps, formatWeight(r.previousValue)
                    )
                    RecordKind.MAX_REPS -> stringResource(R.string.coach_record_reps, r.exercise.displayName(), r.reps, r.previousValue.toInt())
                },
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ExerciseLine(item: SessionDetailExercise) {
    // joinToString is not inline, so the composable labels are built first
    val labels = item.sets.map { setLabel(item.exercise.trackingType, it) }
    Column(Modifier.padding(vertical = 5.dp)) {
        Text(item.exercise.displayName(), style = MaterialTheme.typography.titleSmall)
        Text(
            labels.joinToString("  ·  "),
            style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
        )
    }
}

@Composable
private fun setLabel(type: TrackingType, set: SessionSet): String = when {
    type == TrackingType.DURATION -> durationLabel(set.durationSec ?: 0)
    (set.weightKg ?: 0f) > 0f -> "${formatWeight(set.weightKg)}×${set.reps ?: 0}"
    else -> "${set.reps ?: 0}"
}
