package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.TrainingStatsCalculator
import com.gympro.app.domain.model.HistoryItem
import com.gympro.app.domain.model.ScheduledWorkout
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class DayStatus { NONE, COMPLETED, SCHEDULED, MISSED, REST }

data class DayCell(val date: LocalDate, val inMonth: Boolean, val status: DayStatus)

enum class CalendarMode { MONTH, WEEK }

/** One row of the weekly schedule: what is planned / done on that day. */
data class WeekDayRow(val date: LocalDate, val status: DayStatus, val planned: List<String>, val done: List<String>)

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val selected: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val weeks: List<List<DayCell>> = emptyList(),
    val selectedScheduled: List<ScheduledWorkout> = emptyList(),
    val selectedCompleted: List<HistoryItem> = emptyList(),
    val selectedIsRest: Boolean = false,
    val weekPlanned: Int = 0,
    val weekCompleted: Int = 0,
    // ---- Agent 6 ----
    val mode: CalendarMode = CalendarMode.MONTH,
    val weekDays: List<WeekDayRow> = emptyList(),
    val selectedIsManualRest: Boolean = false
)

sealed interface CalendarEvent {
    object OpenActive : CalendarEvent
    object ActiveAlreadyRunning : CalendarEvent
    object Error : CalendarEvent
    data class Message(val res: Int) : CalendarEvent
}

@HiltViewModel
class CalendarViewModel @Inject constructor(
    observeScheduled: ObserveScheduledWorkoutsUseCase,
    observeHistory: ObserveWorkoutHistoryUseCase,
    observeRange: ObserveProgramRangeUseCase,
    private val observeActive: ObserveActiveWorkoutUseCase,
    private val startWorkout: StartWorkoutUseCase,
    private val updateScheduled: UpdateScheduledWorkoutUseCase,
    private val deleteScheduled: DeleteScheduledWorkoutUseCase,
    private val observeRestDays: ObserveRestDaysUseCase,
    private val markRest: MarkRestDayUseCase,
    private val clearRest: ClearRestDayUseCase
) : ViewModel() {
    private val mode = MutableStateFlow(CalendarMode.MONTH)
    private val month = MutableStateFlow(YearMonth.now())
    private val selected = MutableStateFlow(LocalDate.now())
    private val zone: ZoneId = ZoneId.systemDefault()

    private val _events = Channel<CalendarEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private fun gridStart(m: YearMonth) = m.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private fun gridEnd(m: YearMonth) = m.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scheduled = month.flatMapLatest { m ->
        observeScheduled(gridStart(m).toEpochDay(), gridEnd(m).toEpochDay()).catch { emit(emptyList()) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val manualRest = month.flatMapLatest { m ->
        observeRestDays(gridStart(m).toEpochDay(), gridEnd(m).toEpochDay()).map { it.toSet() }.catch { emit(emptySet()) }
    }

    private val scheduledAndRest = combine(scheduled, manualRest, mode) { sched, rest, md -> Triple(sched, rest, md) }

    val state: StateFlow<CalendarUiState> = combine(month, selected, scheduledAndRest, observeHistory().catch { emit(emptyList()) }, observeRange()) { m, sel, triple, history, range ->
        val (sched, restDays, viewMode) = triple
        val today = LocalDate.now()
        val byDate = history.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        val schedByDay = sched.groupBy { it.epochDay }

        fun statusOf(d: LocalDate): DayStatus {
            if (byDate[d].orEmpty().isNotEmpty()) return DayStatus.COMPLETED
            val pending = schedByDay[d.toEpochDay()].orEmpty().filter { !it.isCompleted }
            if (pending.isNotEmpty()) return if (d.isBefore(today)) DayStatus.MISSED else DayStatus.SCHEDULED
            if (d.toEpochDay() in restDays) return DayStatus.REST // marked by the user
            if (range != null && d.toEpochDay() in range) return DayStatus.REST
            return DayStatus.NONE
        }

        val start = gridStart(m)
        val end = gridEnd(m)
        val days = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
        val weeks = days.chunked(7).map { week -> week.map { DayCell(it, YearMonth.from(it) == m, statusOf(it)) } }

        val weekStart = TrainingStatsCalculator.weekStart(sel)
        val weekEnd = weekStart.plusDays(6)
        val weekDays = (0..6).map { i ->
            val d = weekStart.plusDays(i.toLong())
            WeekDayRow(d, statusOf(d), schedByDay[d.toEpochDay()].orEmpty().filter { !it.isCompleted }.map { it.title }, byDate[d].orEmpty().map { it.name })
        }
        CalendarUiState(
            month = m, selected = sel, today = today, weeks = weeks,
            selectedScheduled = schedByDay[sel.toEpochDay()].orEmpty(),
            selectedCompleted = byDate[sel].orEmpty(),
            selectedIsRest = statusOf(sel) == DayStatus.REST,
            mode = viewMode, weekDays = weekDays, selectedIsManualRest = sel.toEpochDay() in restDays,
            weekPlanned = sched.count { it.epochDay in weekStart.toEpochDay()..weekEnd.toEpochDay() },
            weekCompleted = history.count {
                val d = Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
                !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            }
        )
    }.catch { emit(CalendarUiState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun previousMonth() { month.update { it.minusMonths(1) } }
    fun nextMonth() { month.update { it.plusMonths(1) } }
    fun select(date: LocalDate) {
        selected.value = date
        if (YearMonth.from(date) != month.value) month.value = YearMonth.from(date)
    }
    fun goToday() { LocalDate.now().let { selected.value = it; month.value = YearMonth.from(it) } }

    fun setMode(m: CalendarMode) { mode.value = m }
    fun previousWeek() = select(selected.value.minusDays(7))
    fun nextWeek() = select(selected.value.plusDays(7))

    /** Reschedule keeps plan, day, reminder time and note; the reminder is moved with it. */
    fun move(entry: ScheduledWorkout, epochDay: Long) = viewModelScope.launch {
        val ok = runCatching { updateScheduled(entry.id, entry.planId, entry.dayIndex, epochDay, entry.reminderMinutes, entry.note) }.getOrDefault(false)
        if (ok) selected.value = LocalDate.ofEpochDay(epochDay) else _events.send(CalendarEvent.Message(R.string.schedule_err_duplicate))
    }
    fun delete(id: Long) = viewModelScope.launch { runCatching { deleteScheduled(id) }.onFailure { _events.send(CalendarEvent.Error) } }

    fun markSelectedRest() = viewModelScope.launch {
        when (markRest(selected.value.toEpochDay())) {
            com.gympro.app.domain.model.RestDayResult.MARKED -> _events.send(CalendarEvent.Message(R.string.rest_marked))
            com.gympro.app.domain.model.RestDayResult.HAS_SCHEDULED_WORKOUT -> _events.send(CalendarEvent.Message(R.string.rest_has_workout))
            com.gympro.app.domain.model.RestDayResult.HAS_COMPLETED_WORKOUT -> _events.send(CalendarEvent.Message(R.string.rest_has_completed))
        }
    }
    fun clearSelectedRest() = viewModelScope.launch { clearRest(selected.value.toEpochDay()) }

    fun start(entry: ScheduledWorkout) = viewModelScope.launch {
        runCatching {
            if (observeActive().first() != null) _events.send(CalendarEvent.ActiveAlreadyRunning)
            else {
                startWorkout(entry.planId, entry.dayIndex, entry.id)
                _events.send(CalendarEvent.OpenActive)
            }
        }.onFailure { _events.send(CalendarEvent.Error) }
    }
}

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenActive: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenPlan: (Long) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    vm: CalendarViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val message = remember { mutableStateOf<Int?>(null) }
    var moving by remember { mutableStateOf<ScheduledWorkout?>(null) }
    var confirmRemove by remember { mutableStateOf<ScheduledWorkout?>(null) }
    var scheduleDialog by remember { mutableStateOf<ScheduleDialogRequest?>(null) }
    val locale = currentLocale()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                CalendarEvent.OpenActive -> onOpenActive()
                CalendarEvent.ActiveAlreadyRunning -> message.value = R.string.workout_running_message
                CalendarEvent.Error -> message.value = R.string.error_generic
                is CalendarEvent.Message -> message.value = e.res
            }
        }
    }
    message.value?.let { res ->
        val text = stringResource(res)
        LaunchedEffect(res, text) { snackbar.showSnackbar(text); message.value = null }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(stringResource(R.string.title_calendar), onBack = onBack)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(stringResource(R.string.calendar_month), state.mode == CalendarMode.MONTH, { vm.setMode(CalendarMode.MONTH) }, Modifier.weight(1f))
                    ChoicePill(stringResource(R.string.calendar_week), state.mode == CalendarMode.WEEK, { vm.setMode(CalendarMode.WEEK) }, Modifier.weight(1f))
                }
                if (state.mode == CalendarMode.WEEK) WeekSchedule(state, locale, vm)
                else GymSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(vm::previousMonth) { Icon(Icons.Filled.ChevronLeft, stringResource(R.string.previous_month)) }
                        Text(
                            state.month.month.getDisplayName(TextStyle.FULL, locale) + " " + state.month.year,
                            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
                        )
                        IconButton(vm::nextMonth) { Icon(Icons.Filled.ChevronRight, stringResource(R.string.next_month)) }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        (0..6).forEach { i ->
                            Text(
                                DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, locale), Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary, textAlign = TextAlign.Center, maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    state.weeks.forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { cell ->
                                DayCellView(cell, cell.date == state.selected, cell.date == state.today, Modifier.weight(1f)) { vm.select(cell.date) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Legend()
                }

                WeekCard(state)

                // ---- selected day ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDate(state.selected), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (state.selected != state.today) {
                        TextButton(onClick = vm::goToday) { Text(stringResource(R.string.today), color = GymColors.Orange) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        stringResource(R.string.schedule_workout), { scheduleDialog = ScheduleDialogRequest(null, state.selected.toEpochDay()) },
                        Modifier.weight(1f), leadingIcon = Icons.Filled.Add
                    )
                    if (state.selectedIsManualRest) SecondaryButton(stringResource(R.string.rest_unmark_day), vm::clearSelectedRest, Modifier.weight(1f))
                    else SecondaryButton(stringResource(R.string.rest_mark_day), vm::markSelectedRest, Modifier.weight(1f), leadingIcon = Icons.Filled.SelfImprovement)
                }
                val nothing = state.selectedScheduled.isEmpty() && state.selectedCompleted.isEmpty()
                state.selectedCompleted.forEach { h ->
                    GymSurfaceCard(onClick = { onOpenSession(h.sessionId) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = GymColors.Success)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.completed_summary, formatClock(h.durationSec.toLong()), h.totalSets),
                                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                                )
                            }
                        }
                    }
                }
                state.selectedScheduled.forEach { s ->
                    GymSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Event, null, tint = if (s.isCompleted) GymColors.Success else GymColors.Orange)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(if (s.isCompleted) R.string.status_completed else R.string.status_scheduled),
                                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                                )
                                s.reminderMinutes?.takeIf { !s.isCompleted }?.let {
                                    Text(
                                        stringResource(R.string.schedule_reminder_at, com.gympro.app.presentation.components.formatMinutesOfDay(it, locale)),
                                        style = MaterialTheme.typography.bodySmall, color = GymColors.PurpleLight
                                    )
                                }
                                s.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 2) }
                            }
                            TextButton(onClick = { onOpenPlan(s.planId) }) { Text(stringResource(R.string.schedule_open_workout), color = GymColors.PurpleLight) }
                        }
                        if (!s.isCompleted) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton(stringResource(R.string.start_workout), { vm.start(s) }, Modifier.weight(1f), leadingIcon = Icons.Filled.PlayArrow)
                                SecondaryButton(stringResource(R.string.reschedule), { moving = s }, Modifier.weight(1f), leadingIcon = Icons.Filled.Event)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { scheduleDialog = ScheduleDialogRequest(s, s.epochDay) }) {
                                    Text(stringResource(R.string.action_edit), color = GymColors.PurpleLight)
                                }
                                TextButton(onClick = { confirmRemove = s }) {
                                    Text(stringResource(R.string.remove_from_calendar), color = GymColors.Error)
                                }
                            }
                        }
                    }
                }
                if (nothing) {
                    GymSurfaceCard {
                        EmptyState(
                            title = stringResource(if (state.selectedIsRest) R.string.rest_day else R.string.nothing_planned),
                            body = stringResource(if (state.selectedIsRest) R.string.rest_day_hint else R.string.nothing_planned_body),
                            icon = if (state.selectedIsRest) Icons.Filled.SelfImprovement else Icons.Filled.Event
                        )
                    }
                }
                TextButton(onClick = onOpenReminders, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Notifications, null, tint = GymColors.PurpleLight)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_reminders), color = GymColors.PurpleLight)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    moving?.let { entry ->
        DayPickerDialog(
            initialEpochDay = entry.epochDay,
            onConfirm = { vm.move(entry, it); moving = null },
            onDismiss = { moving = null }
        )
    }
    scheduleDialog?.let { req ->
        ScheduleWorkoutDialog(
            request = req, onDismiss = { scheduleDialog = null },
            onSaved = { day -> scheduleDialog = null; vm.select(LocalDate.ofEpochDay(day)) }
        )
    }
    confirmRemove?.let { entry ->
        ConfirmationDialog(
            stringResource(R.string.remove_from_calendar), stringResource(R.string.remove_scheduled_message),
            stringResource(R.string.action_delete), stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(entry.id); confirmRemove = null }, onDismiss = { confirmRemove = null }
        )
    }
}

private fun statusColor(s: DayStatus): Color = when (s) {
    DayStatus.COMPLETED -> GymColors.Success
    DayStatus.SCHEDULED -> GymColors.Orange
    DayStatus.MISSED -> GymColors.Error
    DayStatus.REST -> GymColors.PurpleLight
    DayStatus.NONE -> Color.Transparent
}

@Composable
private fun DayCellView(cell: DayCell, selected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.padding(2.dp).heightIn(min = 48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .then(if (selected) Modifier.background(GymColors.Purple) else Modifier)
            .then(if (isToday && !selected) Modifier.border(1.dp, GymColors.Orange, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick)
            .alpha(if (cell.inMonth) 1f else 0.4f),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("${cell.date.dayOfMonth}", style = MaterialTheme.typography.bodyMedium)
        Box(Modifier.padding(top = 3.dp).size(6.dp).clip(CircleShape).background(statusColor(cell.status)))
    }
}

@Composable
private fun Legend() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        LegendItem(DayStatus.COMPLETED, R.string.status_completed)
        LegendItem(DayStatus.SCHEDULED, R.string.status_scheduled)
        LegendItem(DayStatus.MISSED, R.string.status_missed)
        LegendItem(DayStatus.REST, R.string.rest_day)
    }
}

@Composable
private fun LegendItem(status: DayStatus, label: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(status)))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1)
    }
}

@Composable
private fun WeekCard(state: CalendarUiState) {
    val planned = maxOf(state.weekPlanned, state.weekCompleted)
    GymSurfaceCard {
        Text(stringResource(R.string.weekly_consistency), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (planned == 0) {
            Text(stringResource(R.string.week_nothing), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        } else {
            Text(
                stringResource(R.string.week_progress, state.weekCompleted, planned),
                style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            GymProgressBar(progress = state.weekCompleted.toFloat() / planned, color = GymColors.Success)
        }
    }
}

@Composable
private fun WeekSchedule(state: CalendarUiState, locale: java.util.Locale, vm: CalendarViewModel) {
    val first = state.weekDays.firstOrNull()?.date
    val last = state.weekDays.lastOrNull()?.date
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(vm::previousWeek) { Icon(Icons.Filled.ChevronLeft, stringResource(R.string.previous_week)) }
            Text(
                if (first != null && last != null) formatDate(first) + " – " + formatDate(last) else "",
                Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center
            )
            IconButton(vm::nextWeek) { Icon(Icons.Filled.ChevronRight, stringResource(R.string.next_week)) }
        }
        state.weekDays.forEach { row ->
            val selected = row.date == state.selected
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .then(if (selected) Modifier.background(GymColors.Purple.copy(alpha = 0.35f)) else Modifier)
                    .clickable { vm.select(row.date) }.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(row.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary, maxLines = 1)
                    Text("${row.date.dayOfMonth}", style = MaterialTheme.typography.titleMedium)
                }
                Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(row.status)))
                Column(Modifier.weight(1f)) {
                    row.done.forEach { Text("✓ $it", style = MaterialTheme.typography.bodyMedium, color = GymColors.Success, maxLines = 1) }
                    row.planned.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
                    if (row.done.isEmpty() && row.planned.isEmpty()) Text(
                        stringResource(if (row.status == DayStatus.REST) R.string.rest_day else R.string.week_free_day),
                        style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Legend()
    }
}
