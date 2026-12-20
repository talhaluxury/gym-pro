package com.gympro.app.presentation.screens.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymProgressBar
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.IconBadge
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.screens.workout.StatTile
import com.gympro.app.presentation.screens.workout.displayName
import com.gympro.app.presentation.screens.workout.formatClock
import com.gympro.app.presentation.theme.GymColors

private const val PREVIEW_LIMIT = 6

@Composable
fun CoachDashboardScreen(
    onBack: () -> Unit,
    onOpenSession: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBeginnerGuide: () -> Unit,
    vm: CoachDashboardViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                CoachDashboardEvent.Started -> onOpenSession()
                CoachDashboardEvent.Error -> failed = true
            }
        }
    }
    if (failed) {
        val text = stringResource(R.string.error_generic)
        LaunchedEffect(failed) { snackbar.showSnackbar(text); failed = false }
    }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.coach_title), onBack = onBack)
        if (state.loading) {
            LoadingState()
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(stringResource(R.string.coach_subtitle), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)

                val active = state.active
                val today = state.today
                when {
                    active != null -> ActiveCard(active, onResume = onOpenSession)
                    today != null -> TodayCard(today, starting = state.starting, onStart = vm::start)
                    else -> GymSurfaceCard {
                        EmptyState(
                            stringResource(R.string.coach_no_workout_title), stringResource(R.string.coach_no_workout_body),
                            Icons.Filled.CalendarMonth, actionLabel = stringResource(R.string.title_calendar), onAction = onOpenCalendar
                        )
                    }
                }

                BeginnerCard(state.beginnerMode, onToggle = vm::setBeginnerMode, onOpenGuide = onOpenBeginnerGuide)
                SafetyCard()
                Spacer(Modifier.height(24.dp))
            }
        }
        SnackbarHost(snackbar, Modifier.padding(16.dp))
    }
}

@Composable
private fun TodayCard(today: TodayWorkout, starting: Boolean, onStart: () -> Unit) {
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.SupportAgent, GymColors.Orange, badgeSize = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.coach_today), style = MaterialTheme.typography.labelLarge, color = GymColors.Orange)
                Text(today.title, style = MaterialTheme.typography.titleLarge)
            }
        }
        Spacer(Modifier.height(14.dp))
        StatRows(
            first = stringResource(R.string.coach_stat_duration) to stringResource(R.string.coach_minutes_approx, today.estimatedMinutes),
            second = stringResource(R.string.coach_stat_exercises) to today.exercises.size.toString(),
            third = stringResource(R.string.coach_stat_completed) to
                stringResource(R.string.coach_of_fmt, if (today.isCompleted) today.exercises.size else 0, today.exercises.size),
            fourth = stringResource(R.string.coach_stat_progress) to if (today.isCompleted) "100%" else "0%"
        )
        Spacer(Modifier.height(12.dp))
        GymProgressBar(progress = if (today.isCompleted) 1f else 0f, color = GymColors.Purple)

        Spacer(Modifier.height(14.dp))
        today.exercises.take(PREVIEW_LIMIT).forEachIndexed { index, e ->
            Text("${index + 1}. ${e.displayName()}", style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        }
        if (today.exercises.size > PREVIEW_LIMIT) {
            Text(
                stringResource(R.string.coach_more_exercises, today.exercises.size - PREVIEW_LIMIT),
                style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
            )
        }

        Spacer(Modifier.height(16.dp))
        if (today.isCompleted) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Icon(Icons.Filled.CheckCircle, null, tint = GymColors.Success)
                Text(stringResource(R.string.coach_done_today), style = MaterialTheme.typography.bodyMedium, color = GymColors.Success)
            }
        } else {
            PrimaryButton(
                stringResource(R.string.coach_start_workout), onStart, loading = starting,
                leadingIcon = Icons.Filled.PlayArrow
            )
        }
    }
}

@Composable
private fun ActiveCard(active: ActiveSummary, onResume: () -> Unit) {
    val p = active.progress
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.PlayArrow, GymColors.Orange, badgeSize = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (active.isPaused) R.string.workout_paused else R.string.workout_in_progress),
                    style = MaterialTheme.typography.labelLarge, color = GymColors.Orange
                )
                Text(active.name, style = MaterialTheme.typography.titleLarge)
                active.currentExercise?.let {
                    Text(
                        stringResource(R.string.coach_now_on, it.displayName()),
                        style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        StatRows(
            first = stringResource(R.string.coach_stat_time_so_far) to formatClock(active.elapsedMs / 1000),
            second = stringResource(R.string.coach_stat_exercises) to p.totalExercises.toString(),
            third = stringResource(R.string.coach_stat_completed) to stringResource(R.string.coach_of_fmt, p.completedExercises, p.totalExercises),
            fourth = stringResource(R.string.coach_stat_progress) to "${p.percent}%"
        )
        Spacer(Modifier.height(12.dp))
        GymProgressBar(progress = p.fraction, color = GymColors.Purple)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.coach_sets_and_left, p.completedSets, p.totalSets, p.estimatedRemainingMinutes),
            style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.resume_workout), onResume, leadingIcon = Icons.Filled.PlayArrow)
    }
}

@Composable
private fun StatRows(first: Pair<String, String>, second: Pair<String, String>, third: Pair<String, String>, fourth: Pair<String, String>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(first.first, first.second, Modifier.weight(1f))
            StatTile(second.first, second.second, Modifier.weight(1f), accent = GymColors.PurpleLight)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(third.first, third.second, Modifier.weight(1f), accent = GymColors.Success)
            StatTile(fourth.first, fourth.second, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BeginnerCard(enabled: Boolean, onToggle: (Boolean) -> Unit, onOpenGuide: () -> Unit) {
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.School, GymColors.PurpleLight, badgeSize = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.coach_beginner_mode), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.coach_beginner_mode_body), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(12.dp))
        SecondaryButton(stringResource(R.string.coach_open_beginner_guide), onOpenGuide, leadingIcon = Icons.Filled.School)
    }
}

@Composable
private fun SafetyCard() {
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.HealthAndSafety, GymColors.Success, badgeSize = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.coach_safety_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.coach_safety_body), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
        }
    }
}
