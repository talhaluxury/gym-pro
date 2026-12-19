package com.gympro.app.presentation.screens.recovery

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.RecoveryAdvice
import com.gympro.app.domain.model.RecoveryDraft
import com.gympro.app.domain.model.RecoveryEntry
import com.gympro.app.domain.model.RestDayResult
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.workout.currentLocale
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
class RecoveryViewModel @Inject constructor(
    observeDashboard: ObserveRecoveryDashboardUseCase,
    private val saveRecovery: SaveRecoveryUseCase,
    private val deleteRecovery: DeleteRecoveryUseCase,
    private val markRest: MarkRestDayUseCase,
    private val clearRest: ClearRestDayUseCase
) : ViewModel() {
    val dashboard: StateFlow<RecoveryDashboard?> = observeDashboard().map<RecoveryDashboard, RecoveryDashboard?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableSharedFlow<Int>(extraBufferCapacity = 2)
    val message: SharedFlow<Int> = _message.asSharedFlow()

    fun save(soreness: Int, energy: Int, recovery: Int, note: String) {
        viewModelScope.launch {
            saveRecovery(RecoveryDraft(LocalDate.now().toEpochDay(), soreness, energy, recovery, note))
            _message.tryEmit(R.string.recovery_saved)
        }
    }

    fun delete(id: Long) { viewModelScope.launch { deleteRecovery(id) } }

    fun toggleRestToday(isRestNow: Boolean) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            if (isRestNow) clearRest(today) else when (markRest(today)) {
                RestDayResult.MARKED -> _message.tryEmit(R.string.rest_marked)
                RestDayResult.HAS_SCHEDULED_WORKOUT -> _message.tryEmit(R.string.rest_has_workout)
                RestDayResult.HAS_COMPLETED_WORKOUT -> _message.tryEmit(R.string.rest_has_completed)
            }
        }
    }

    fun markTomorrow() {
        viewModelScope.launch {
            when (markRest(LocalDate.now().plusDays(1).toEpochDay())) {
                RestDayResult.MARKED -> _message.tryEmit(R.string.rest_marked)
                else -> _message.tryEmit(R.string.rest_has_workout)
            }
        }
    }
}

@Composable
fun RecoveryScreen(onBack: () -> Unit, onOpenSleep: () -> Unit, onOpenCalendar: () -> Unit, onOpenReminders: () -> Unit, vm: RecoveryViewModel = hiltViewModel()) {
    val dash by vm.dashboard.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(context.getString(it)) } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(stringResource(R.string.title_recovery), onBack = onBack)
            val d = dash
            if (d == null) { LoadingState(); return@Column }
            LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(stringResource(R.string.recovery_disclaimer), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
                item { CheckInCard(d.today, vm) }
                item {
                    GymSurfaceCard {
                        Text(stringResource(R.string.recovery_suggestions), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        d.advice.forEach { Text("• " + stringResource(adviceRes(it)), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.padding(vertical = 2.dp)) }
                    }
                }
                item {
                    GymSurfaceCard {
                        Text(stringResource(R.string.recovery_training_title), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Stat(stringResource(R.string.recovery_days_7), "${d.load.daysTrainedLast7}")
                            Stat(stringResource(R.string.recovery_per_week), String.format(java.util.Locale.US, "%.1f", d.load.perWeekAverage))
                            Stat(stringResource(R.string.recovery_streak), "${d.load.currentStreak}")
                            Stat(stringResource(R.string.recovery_since_last), d.load.daysSinceLast?.toString() ?: "—")
                        }
                    }
                }
                item {
                    GymSurfaceCard(onClick = onOpenSleep) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Filled.Bedtime, null, tint = GymColors.PurpleLight)
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.recovery_sleep_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    d.sleep.averageMinutes?.let { stringResource(R.string.recovery_sleep_avg, formatSleep(it)) } ?: stringResource(R.string.recovery_sleep_none),
                                    style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                                )
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = GymColors.TextSecondary)
                        }
                    }
                }
                item { RestDayCard(d, vm, onOpenCalendar) }
                item { SecondaryButton(stringResource(R.string.recovery_rest_reminder), onOpenReminders, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Notifications) }
                if (d.recent.isNotEmpty()) {
                    item { Text(stringResource(R.string.recovery_history), style = MaterialTheme.typography.titleMedium) }
                    items(d.recent.take(7), key = { it.id }) { e -> HistoryRow(e, onDelete = { vm.delete(e.id) }) }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

private fun adviceRes(a: RecoveryAdvice): Int = when (a) {
    RecoveryAdvice.REST_SUGGESTED_STREAK -> R.string.advice_streak
    RecoveryAdvice.TAKE_IT_EASY -> R.string.advice_easy
    RecoveryAdvice.SLEEP_LOW -> R.string.advice_sleep
    RecoveryAdvice.GET_MOVING -> R.string.advice_move
    RecoveryAdvice.LOOKING_GOOD -> R.string.advice_good
    RecoveryAdvice.NO_DATA -> R.string.advice_nodata
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun CheckInCard(today: RecoveryEntry?, vm: RecoveryViewModel) {
    var soreness by remember(today?.id, today?.soreness) { mutableIntStateOf(today?.soreness ?: 0) }
    var energy by remember(today?.id, today?.energy) { mutableIntStateOf(today?.energy ?: 0) }
    var recovery by remember(today?.id, today?.recovery) { mutableIntStateOf(today?.recovery ?: 0) }
    var note by remember(today?.id) { mutableStateOf(today?.note.orEmpty()) }
    GymSurfaceCard {
        Text(stringResource(R.string.recovery_checkin_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        RatingRow(stringResource(R.string.recovery_soreness), stringResource(R.string.recovery_soreness_scale), soreness) { soreness = it }
        RatingRow(stringResource(R.string.recovery_energy), stringResource(R.string.recovery_energy_scale), energy) { energy = it }
        RatingRow(stringResource(R.string.recovery_felt), stringResource(R.string.recovery_felt_scale), recovery) { recovery = it }
        CustomTextField(note, { note = it.take(300) }, stringResource(R.string.recovery_notes), singleLine = false)
        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            stringResource(if (today == null) R.string.action_save else R.string.recovery_update), { vm.save(soreness, energy, recovery, note) },
            Modifier.fillMaxWidth(), enabled = soreness > 0 && energy > 0 && recovery > 0
        )
    }
}

@Composable
private fun RatingRow(title: String, scale: String, value: Int, onChange: (Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        items((1..5).toList()) { n -> ChoicePill(n.toString(), value == n, { onChange(n) }) }
    }
    Text(scale, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun RestDayCard(d: RecoveryDashboard, vm: RecoveryViewModel, onOpenCalendar: () -> Unit) {
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale())
    GymSurfaceCard {
        Text(stringResource(R.string.recovery_rest_planning), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (d.todayIsRestDay) SecondaryButton(stringResource(R.string.rest_unmark_today), { vm.toggleRestToday(true) }, Modifier.weight(1f))
            else PrimaryButton(stringResource(R.string.rest_mark_today), { vm.toggleRestToday(false) }, Modifier.weight(1f), leadingIcon = Icons.Filled.SelfImprovement)
            SecondaryButton(stringResource(R.string.rest_mark_tomorrow), vm::markTomorrow, Modifier.weight(1f))
        }
        if (d.upcomingRestDays.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.rest_upcoming), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
            d.upcomingRestDays.forEach { Text("• " + fmt.format(LocalDate.ofEpochDay(it)), style = MaterialTheme.typography.bodyMedium) }
        }
        TextButton(onClick = onOpenCalendar) { Text(stringResource(R.string.rest_open_calendar), color = GymColors.PurpleLight) }
    }
}

@Composable
private fun HistoryRow(e: RecoveryEntry, onDelete: () -> Unit) {
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale())
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(fmt.format(LocalDate.ofEpochDay(e.epochDay)), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.recovery_history_line, e.soreness, e.energy, e.recovery), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                e.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 2) }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = GymColors.TextSecondary) }
        }
    }
}
