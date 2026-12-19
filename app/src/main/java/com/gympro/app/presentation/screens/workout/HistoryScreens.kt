package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.TrainingStats
import com.gympro.app.domain.model.*
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

// ------------------------------------------------------------------ history list

/** null = loading. Only COMPLETED sessions ever reach this list. */
@HiltViewModel
class HistoryViewModel @Inject constructor(observeHistory: ObserveWorkoutHistoryUseCase) : ViewModel() {
    val items: StateFlow<List<HistoryItem>?> = observeHistory()
        .map<List<HistoryItem>, List<HistoryItem>?> { it }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun HistoryScreen(onBack: () -> Unit, onOpenSession: (Long) -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val sessions by vm.items.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.workout_history), onBack = onBack)
        val list = sessions
        when {
            list == null -> LoadingState()
            list.isEmpty() -> EmptyState(
                stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body), Icons.Filled.History
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.sessionId }) { h ->
                    GymSurfaceCard(onClick = { onOpenSession(h.sessionId) }) {
                        Text(h.name, style = MaterialTheme.typography.titleMedium)
                        Text(formatDateTime(h.startedAt), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        Spacer(Modifier.height(10.dp))
                        SummaryTiles(h)
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SummaryTiles(h: HistoryItem) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(stringResource(R.string.stat_duration), formatClock(h.durationSec.toLong()), Modifier.weight(1f))
        StatTile(stringResource(R.string.stat_exercises), h.exercisesCompleted.toString(), Modifier.weight(1f))
        StatTile(stringResource(R.string.label_sets), h.totalSets.toString(), Modifier.weight(1f))
        StatTile(stringResource(R.string.field_reps), h.totalReps.toString(), Modifier.weight(1f))
    }
}

// ------------------------------------------------------------------ session detail

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    observeDetail: ObserveSessionDetailUseCase
) : ViewModel() {
    private val id: Long = handle.get<Long>(Routes.ARG_SESSION_ID) ?: -1L
    val state: StateFlow<Pair<Boolean, SessionDetail?>> = observeDetail(id)
        .map { true to it }.catch { emit(true to null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false to null)
}

@Composable
fun SessionDetailScreen(onBack: () -> Unit, onOpenExercise: (Long) -> Unit, vm: SessionDetailViewModel = hiltViewModel()) {
    val (loaded, detail) = vm.state.collectAsStateWithLifecycle().value
    Column(Modifier.fillMaxSize()) {
        GymTopBar(detail?.summary?.name ?: stringResource(R.string.workout_history), onBack = onBack)
        when {
            !loaded -> LoadingState()
            detail == null -> EmptyState(stringResource(R.string.session_not_found), "", Icons.Filled.History)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GymSurfaceCard {
                    Text(formatDateTime(detail.summary.startedAt), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    SummaryTiles(detail.summary)
                    if (detail.summary.totalVolumeKg > 0f) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.total_volume, formatWeight(detail.summary.totalVolumeKg)),
                            style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                        )
                    }
                }
                detail.exercises.forEach { item ->
                    GymSurfaceCard(onClick = { onOpenExercise(item.exercise.id) }) {
                        Text(item.exercise.displayName(), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        item.sets.forEach { s -> SetLine(item.exercise, s) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SetLine(exercise: Exercise, set: SessionSet) {
    val value = when {
        exercise.trackingType == TrackingType.DURATION -> durationLabel(set.durationSec ?: 0)
        (set.weightKg ?: 0f) > 0f -> stringResource(R.string.fmt_weight_reps, formatWeight(set.weightKg), set.reps ?: 0)
        else -> stringResource(R.string.fmt_reps_only, set.reps ?: 0)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(stringResource(R.string.set_number, set.setNumber), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

// ------------------------------------------------------------------ records & consistency

data class RecordsUiState(val loaded: Boolean = false, val records: List<ExerciseWithRecords> = emptyList(), val stats: TrainingStats? = null)

@HiltViewModel
class RecordsViewModel @Inject constructor(
    observeRecords: ObservePersonalRecordsUseCase,
    observeStats: ObserveTrainingStatsUseCase
) : ViewModel() {
    val state: StateFlow<RecordsUiState> = combine(observeRecords(), observeStats()) { r, s -> RecordsUiState(true, r, s) }
        .catch { emit(RecordsUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordsUiState())
}

@Composable
fun RecordsScreen(onBack: () -> Unit, onOpenExercise: (Long) -> Unit, vm: RecordsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.personal_records), onBack = onBack)
        val stats = state.stats
        if (!state.loaded || stats == null) {
            LoadingState()
        } else if (stats.totalSessions == 0) {
            EmptyState(stringResource(R.string.records_empty_title), stringResource(R.string.records_empty_body), Icons.Filled.EmojiEvents)
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConsistencyCard(stats)
                SectionHeader(stringResource(R.string.personal_records))
                if (state.records.isEmpty()) {
                    Text(stringResource(R.string.records_none_yet), color = GymColors.TextSecondary)
                }
                state.records.forEach { r -> RecordCard(r, onClick = { onOpenExercise(r.exercise.id) }) }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ConsistencyCard(stats: TrainingStats) {
    GymSurfaceCard {
        Text(stringResource(R.string.consistency), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(stringResource(R.string.stat_total_sessions), stats.totalSessions.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.stat_this_week), stats.sessionsThisWeek.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.stat_active_weeks), "${stats.activeWeeks}/${stats.weeks.size}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        // sessions per week, oldest -> newest
        val max = (stats.weeks.maxOfOrNull { it.sessions } ?: 0).coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            stats.weeks.forEachIndexed { i, w ->
                val isCurrent = i == stats.weeks.lastIndex
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(w.sessions.toString(), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                    Box(
                        Modifier.fillMaxWidth().height((50f * w.sessions / max).coerceAtLeast(3f).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) GymColors.Orange else GymColors.Purple)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val goal = stats.goalPerWeek
        Text(
            if (goal != null) stringResource(R.string.goal_met_weeks, stats.goalMetWeeks ?: 0, stats.weeks.size, goal)
            else stringResource(R.string.goal_not_set),
            style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
        )
    }
}

@Composable
private fun RecordCard(r: ExerciseWithRecords, onClick: () -> Unit) {
    val rec = r.records
    GymSurfaceCard(onClick = onClick) {
        Text(r.exercise.displayName(), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        rec.maxWeight?.let {
            RecordLine(
                stringResource(R.string.record_max_weight),
                stringResource(R.string.fmt_weight_reps, formatWeight(it.weightKg), it.reps), formatDate(it.achievedAt)
            )
        }
        rec.longestDuration?.let {
            RecordLine(stringResource(R.string.record_longest), durationLabel(it.seconds), formatDate(it.achievedAt))
        }
        if (rec.trackingType != TrackingType.DURATION) {
            // best reps per load; only the same load is ever compared
            rec.bestRepsAtWeight.take(3).forEach {
                val label = if (it.weightKg > 0f) stringResource(R.string.record_best_reps_at, formatWeight(it.weightKg)) else stringResource(R.string.record_best_reps_bw)
                RecordLine(label, stringResource(R.string.fmt_reps_only, it.reps), formatDate(it.achievedAt))
            }
        }
        Text(stringResource(R.string.record_total_sets, rec.totalSets), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun RecordLine(label: String, value: String, date: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            Text(date, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
        Text(value, style = MaterialTheme.typography.titleSmall, color = GymColors.Orange)
    }
}
