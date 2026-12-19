package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.PlanSummary
import com.gympro.app.domain.model.ScheduleResult
import com.gympro.app.domain.model.ScheduledWorkout
import com.gympro.app.domain.model.WorkoutDay
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.ScheduleWorkoutWithReminderUseCase
import com.gympro.app.domain.usecase.UpdateScheduledWorkoutUseCase
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [entry] == null: schedule a new workout on [epochDay]; otherwise edit that entry. */
data class ScheduleDialogRequest(val entry: ScheduledWorkout?, val epochDay: Long)

@HiltViewModel
class ScheduleWorkoutViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val schedule: ScheduleWorkoutWithReminderUseCase,
    private val update: UpdateScheduledWorkoutUseCase
) : ViewModel() {
    val plans: StateFlow<List<PlanSummary>?> = workouts.observePlans().map<List<PlanSummary>, List<PlanSummary>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _days = MutableStateFlow<List<WorkoutDay>>(emptyList())
    val trainingDays: StateFlow<List<WorkoutDay>> = _days.asStateFlow()

    fun loadPlan(planId: Long) {
        viewModelScope.launch { _days.value = workouts.getPlan(planId)?.days?.filter { it.isTrainingDay }.orEmpty() }
    }

    /** Returns null on success, or the string resource of the problem. */
    fun save(entry: ScheduledWorkout?, planId: Long, dayIndex: Int, epochDay: Long, reminderMinutes: Int?, note: String, onResult: (Int?) -> Unit) {
        viewModelScope.launch {
            val error = if (entry == null) when (schedule(planId, dayIndex, epochDay, reminderMinutes, note)) {
                is ScheduleResult.Scheduled -> null
                ScheduleResult.Duplicate -> R.string.schedule_err_duplicate
                ScheduleResult.InvalidDay -> R.string.schedule_err_invalid
            } else if (update(entry.id, planId, dayIndex, epochDay, reminderMinutes, note)) null else R.string.schedule_err_duplicate
            onResult(error)
        }
    }
}

@Composable
fun ScheduleWorkoutDialog(request: ScheduleDialogRequest, onDismiss: () -> Unit, onSaved: (Long) -> Unit, vm: ScheduleWorkoutViewModel = hiltViewModel()) {
    val plans by vm.plans.collectAsState()
    val days by vm.trainingDays.collectAsState()
    val entry = request.entry
    var planId by remember { mutableStateOf(entry?.planId) }
    var dayIndex by remember { mutableStateOf(entry?.dayIndex) }
    var epochDay by remember { mutableLongStateOf(request.epochDay) }
    var remind by remember { mutableStateOf(entry?.reminderMinutes != null) }
    var reminderMinutes by remember { mutableIntStateOf(entry?.reminderMinutes ?: (18 * 60)) }
    var note by remember { mutableStateOf(entry?.note.orEmpty()) }
    var error by remember { mutableStateOf<Int?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val locale = currentLocale()

    LaunchedEffect(planId) { planId?.let { vm.loadPlan(it) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = { Text(stringResource(if (entry == null) R.string.schedule_workout else R.string.schedule_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.schedule_pick_plan), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
                when {
                    plans == null -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = GymColors.Purple)
                    plans!!.isEmpty() -> Text(stringResource(R.string.schedule_no_plans), color = GymColors.TextSecondary)
                    else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(plans!!, key = { it.id }) { p ->
                            ChoicePill(p.name, planId == p.id, { if (planId != p.id) { planId = p.id; dayIndex = null; error = null } })
                        }
                    }
                }
                if (planId != null && days.isNotEmpty()) {
                    Text(stringResource(R.string.schedule_pick_day), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(days, key = { it.dayIndex }) { d -> ChoicePill(d.name.ifBlank { weekdayName(d.dayIndex) }, dayIndex == d.dayIndex, { dayIndex = d.dayIndex; error = null }) }
                    }
                }
                SecondaryButton(formatDate(java.time.LocalDate.ofEpochDay(epochDay)), { pickDate = true }, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.CalendarMonth)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.schedule_remind_me), Modifier.weight(1f))
                    Switch(remind, { remind = it }, colors = SwitchDefaults.colors(checkedTrackColor = GymColors.Purple))
                }
                if (remind) SecondaryButton(
                    stringResource(R.string.reminder_time_at, formatMinutesOfDay(reminderMinutes, locale)), { pickTime = true },
                    Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Schedule
                )
                CustomTextField(note, { note = it.take(200) }, stringResource(R.string.schedule_note), singleLine = false)
                error?.let { Text(stringResource(it), color = GymColors.Error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = planId != null && dayIndex != null,
                onClick = {
                    vm.save(entry, planId!!, dayIndex!!, epochDay, if (remind) reminderMinutes else null, note) { err ->
                        if (err == null) onSaved(epochDay) else error = err
                    }
                }
            ) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
    if (pickDate) DayPickerDialog(epochDay, { epochDay = it; pickDate = false }, { pickDate = false })
    if (pickTime) GymTimePickerDialog(reminderMinutes, { reminderMinutes = it; pickTime = false }, { pickTime = false })
}
