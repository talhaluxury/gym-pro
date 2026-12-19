package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.WorkoutDay
import com.gympro.app.domain.model.WorkoutPlan
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

sealed interface PlanEvent {
    data class OpenActive(val alreadyRunning: Boolean) : PlanEvent
    data class OpenBuilder(val planId: Long, val day: Int) : PlanEvent
    object Deleted : PlanEvent
    data class Message(val resId: Int) : PlanEvent
}

data class PlanDetailState(val loaded: Boolean = false, val plan: WorkoutPlan? = null)

@HiltViewModel
class PlanDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    observePlan: ObservePlanUseCase,
    private val observeActive: ObserveActiveWorkoutUseCase,
    private val startWorkout: StartWorkoutUseCase,
    private val followProgram: FollowProgramUseCase,
    private val scheduleWorkout: ScheduleWorkoutUseCase,
    private val duplicatePlan: DuplicatePlanUseCase,
    private val deletePlan: DeletePlanUseCase
) : ViewModel() {
    private val planId: Long = handle.get<Long>(Routes.ARG_PLAN_ID) ?: -1L

    val state: StateFlow<PlanDetailState> = observePlan(planId)
        .map { PlanDetailState(true, it) }.catch { emit(PlanDetailState(true, null)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanDetailState())

    private val _events = Channel<PlanEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun start(dayIndex: Int) = viewModelScope.launch {
        runCatching {
            val running = observeActive().first()
            if (running != null) {
                _events.send(PlanEvent.OpenActive(alreadyRunning = true))
            } else {
                startWorkout(planId, dayIndex)
                _events.send(PlanEvent.OpenActive(alreadyRunning = false))
            }
        }.onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }

    fun follow() = viewModelScope.launch {
        runCatching { followProgram(planId, LocalDate.now().toEpochDay()) }
            .onSuccess { _events.send(PlanEvent.Message(R.string.program_followed)) }
            .onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }

    fun schedule(dayIndex: Int, epochDay: Long) = viewModelScope.launch {
        runCatching { scheduleWorkout(planId, dayIndex, epochDay) }
            .onSuccess { _events.send(PlanEvent.Message(R.string.workout_scheduled)) }
            .onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }

    /** Built-in programs are read-only: editing first creates the user's own copy. */
    fun edit(dayIndex: Int, copySuffix: String) = viewModelScope.launch {
        val plan = state.value.plan ?: return@launch
        runCatching {
            val id = if (plan.isCustom) plan.id else duplicatePlan(plan.id, plan.name + copySuffix)
            _events.send(PlanEvent.OpenBuilder(id, dayIndex))
        }.onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }

    fun duplicate(copySuffix: String) = viewModelScope.launch {
        val plan = state.value.plan ?: return@launch
        runCatching { duplicatePlan(plan.id, plan.name + copySuffix) }
            .onSuccess { _events.send(PlanEvent.Message(R.string.workout_duplicated)) }
            .onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }

    fun delete() = viewModelScope.launch {
        runCatching { deletePlan(planId) }
            .onSuccess { if (it) _events.send(PlanEvent.Deleted) }
            .onFailure { _events.send(PlanEvent.Message(R.string.error_generic)) }
    }
}

@Composable
fun PlanDetailScreen(
    onBack: () -> Unit,
    onOpenActive: () -> Unit,
    onOpenBuilder: (planId: Long, day: Int) -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: PlanDetailViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var scheduleDay by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showRunning by remember { mutableStateOf(false) }
    val copySuffix = stringResource(R.string.copy_suffix)
    val messages = remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is PlanEvent.OpenActive -> if (e.alreadyRunning) showRunning = true else onOpenActive()
                is PlanEvent.OpenBuilder -> onOpenBuilder(e.planId, e.day)
                PlanEvent.Deleted -> onBack()
                is PlanEvent.Message -> messages.value = e.resId
            }
        }
    }
    messages.value?.let { res ->
        val text = stringResource(res)
        LaunchedEffect(res, text) { snackbar.showSnackbar(text); messages.value = null }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(state.plan?.name ?: stringResource(R.string.workout_programs), onBack = onBack)
            val plan = state.plan
            when {
                !state.loaded -> LoadingState()
                plan == null -> EmptyState(stringResource(R.string.plan_not_found), "", Icons.Filled.FitnessCenter)
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GymSurfaceCard {
                        plan.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary) }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoChip(difficultyLabel(plan.difficulty), color = GymColors.Orange)
                            goalText(plan.goal)?.let { InfoChip(it) }
                            InfoChip(stringResource(R.string.days_per_week, plan.trainingDays.size))
                        }
                        if (plan.trainingDays.size >= 2) {
                            Spacer(Modifier.height(14.dp))
                            PrimaryButton(stringResource(R.string.follow_program), onClick = vm::follow, leadingIcon = Icons.Filled.Event)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(stringResource(R.string.action_duplicate), { vm.duplicate(copySuffix) }, Modifier.weight(1f), leadingIcon = Icons.Filled.ContentCopy)
                            if (plan.isCustom) {
                                SecondaryButton(stringResource(R.string.action_delete), { confirmDelete = true }, Modifier.weight(1f), leadingIcon = Icons.Filled.Delete)
                            }
                        }
                    }
                    plan.days.forEach { day ->
                        DayCard(
                            day = day, singleDay = plan.days.size <= 1,
                            onStart = { vm.start(day.dayIndex) },
                            onSchedule = { scheduleDay = day.dayIndex },
                            onEdit = { vm.edit(day.dayIndex, copySuffix) }
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    scheduleDay?.let { dayIndex ->
        DayPickerDialog(
            initialEpochDay = LocalDate.now().toEpochDay(),
            onConfirm = { vm.schedule(dayIndex, it); scheduleDay = null },
            onDismiss = { scheduleDay = null }
        )
    }
    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.delete_workout_title), message = stringResource(R.string.delete_workout_message),
            confirmText = stringResource(R.string.action_delete), dismissText = stringResource(R.string.action_cancel),
            onConfirm = { confirmDelete = false; vm.delete() }, onDismiss = { confirmDelete = false }
        )
    }
    if (showRunning) {
        ConfirmationDialog(
            title = stringResource(R.string.workout_running_title), message = stringResource(R.string.workout_running_message),
            confirmText = stringResource(R.string.resume_workout), dismissText = stringResource(R.string.action_cancel),
            onConfirm = { showRunning = false; onOpenActive() }, onDismiss = { showRunning = false }
        )
    }
}

@Composable
private fun DayCard(day: WorkoutDay, singleDay: Boolean, onStart: () -> Unit, onSchedule: () -> Unit, onEdit: () -> Unit) {
    GymSurfaceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (!singleDay) Text(weekdayName(day.dayIndex), style = MaterialTheme.typography.labelMedium, color = GymColors.PurpleLight)
                Text(
                    if (day.isTrainingDay) day.name else stringResource(R.string.rest_day),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            TextButton(onClick = onEdit) {
                Text(stringResource(if (day.isTrainingDay) R.string.action_edit else R.string.add_workout), color = GymColors.Orange)
            }
        }
        if (!day.isTrainingDay) {
            Text(stringResource(R.string.rest_day_hint), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            return@GymSurfaceCard
        }
        Spacer(Modifier.height(8.dp))
        day.exercises.forEach { pe ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(pe.exercise.displayName(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                Text(
                    targetSummary(pe.exercise, pe.targetSets, pe.targetReps) +
                        (pe.targetWeightKg?.let { " @ ${formatWeight(it)} kg" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(stringResource(R.string.start_workout), onStart, Modifier.weight(1f), leadingIcon = Icons.Filled.PlayArrow)
            SecondaryButton(stringResource(R.string.schedule), onSchedule, Modifier.weight(1f), leadingIcon = Icons.Filled.Event)
        }
    }
}
