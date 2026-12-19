package com.gympro.app.presentation.screens.recovery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.SleepConsistency
import com.gympro.app.domain.model.SleepEntry
import com.gympro.app.domain.model.SleepSaveResult
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.workout.DayPickerDialog
import com.gympro.app.presentation.screens.workout.currentLocale
import com.gympro.app.presentation.screens.workout.weekdayName
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
class SleepViewModel @Inject constructor(
    observeSleep: ObserveSleepUseCase,
    private val saveSleep: SaveSleepUseCase,
    private val deleteSleep: DeleteSleepUseCase
) : ViewModel() {
    val state: StateFlow<SleepSummaryWithEntries?> = observeSleep().map<SleepSummaryWithEntries, SleepSummaryWithEntries?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(id: Long, wakeDate: LocalDate, bed: Int, wake: Int, quality: Int?, note: String, onResult: (SleepSaveResult) -> Unit) {
        viewModelScope.launch { onResult(saveSleep(id, wakeDate, bed, wake, quality, note)) }
    }

    fun delete(id: Long) { viewModelScope.launch { deleteSleep(id) } }
}

@Composable
fun formatSleep(minutes: Int): String = stringResource(R.string.sleep_hm, minutes / 60, minutes % 60)

@Composable
fun SleepScreen(onBack: () -> Unit, vm: SleepViewModel = hiltViewModel()) {
    val data by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SleepEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<SleepEntry?>(null) }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.title_sleep), onBack = onBack)
        val d = data
        if (d == null) { LoadingState(); return@Column }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(stringResource(R.string.sleep_manual_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
            item {
                GymSurfaceCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SummaryStat(stringResource(R.string.sleep_last_night), d.summary.lastNightMinutes?.let { formatSleep(it) } ?: "—")
                        SummaryStat(stringResource(R.string.sleep_average), d.summary.averageMinutes?.let { formatSleep(it) } ?: "—")
                        SummaryStat(stringResource(R.string.sleep_avg_quality), d.summary.averageQuality?.let { String.format(java.util.Locale.US, "%.1f / 5", it) } ?: "—")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.sleep_consistency_line, stringResource(consistencyRes(d.summary.consistency))),
                        style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                    )
                    d.summary.bedtimeSpreadMinutes?.takeIf { d.summary.consistency != SleepConsistency.NOT_ENOUGH_DATA }?.let {
                        Text(stringResource(R.string.sleep_spread_line, it), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    }
                }
            }
            item {
                GymSurfaceCard {
                    Text(stringResource(R.string.sleep_week_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    WeekBars(d.summary.days.map { it.date to it.minutes })
                }
            }
            item { PrimaryButton(stringResource(R.string.sleep_add), { adding = true }, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Add) }
            if (d.entries.isEmpty()) item { EmptyState(stringResource(R.string.sleep_empty_title), stringResource(R.string.sleep_empty_body), Icons.Filled.Bedtime) }
            items(d.entries, key = { it.id }) { e -> SleepRow(e, onEdit = { editing = e }, onDelete = { toDelete = e }) }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    if (adding) SleepEditor(null, vm, onDismiss = { adding = false })
    editing?.let { SleepEditor(it, vm, onDismiss = { editing = null }) }
    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null }, containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.sleep_delete_title)) },
            text = { Text(stringResource(R.string.sleep_delete_message)) },
            confirmButton = { TextButton(onClick = { vm.delete(e.id); toDelete = null }) { Text(stringResource(R.string.action_delete), color = GymColors.Error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}

private fun consistencyRes(c: SleepConsistency): Int = when (c) {
    SleepConsistency.HIGH -> R.string.sleep_consistency_high
    SleepConsistency.MEDIUM -> R.string.sleep_consistency_medium
    SleepConsistency.LOW -> R.string.sleep_consistency_low
    SleepConsistency.NOT_ENOUGH_DATA -> R.string.sleep_consistency_none
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
    }
}

@Composable
private fun WeekBars(days: List<Pair<LocalDate, Int>>) {
    val maxMinutes = maxOf(10 * 60, days.maxOfOrNull { it.second } ?: 0).toFloat()
    val bar = GymColors.Purple
    val empty = GymColors.Border
    Column {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val slot = size.width / days.size.coerceAtLeast(1)
            val barW = slot * 0.5f
            days.forEachIndexed { i, (_, minutes) ->
                val h = (minutes / maxMinutes) * size.height
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(empty, Offset(x, 0f), Size(barW, size.height), CornerRadius(8f, 8f), alpha = 0.35f)
                if (h > 0f) drawRoundRect(bar, Offset(x, size.height - h), Size(barW, h), CornerRadius(8f, 8f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { (date, minutes) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(weekdayName(date.dayOfWeek.value - 1, short = true), style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary, maxLines = 1)
                    Text(if (minutes > 0) String.format(java.util.Locale.US, "%.1f", minutes / 60f) else "–", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SleepRow(e: SleepEntry, onEdit: () -> Unit, onDelete: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val locale = currentLocale()
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val start = Instant.ofEpochMilli(e.sleepStart).atZone(zone)
    val end = Instant.ofEpochMilli(e.sleepEnd).atZone(zone)
    GymSurfaceCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Bedtime, null, tint = GymColors.PurpleLight)
            Column(Modifier.weight(1f)) {
                Text(date.format(end), style = MaterialTheme.typography.titleSmall)
                Text("${time.format(start)} → ${time.format(end)} · ${formatSleep(e.durationMinutes)}", style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                e.quality?.let { Text(stringResource(R.string.sleep_quality_value, it), style = MaterialTheme.typography.bodySmall, color = GymColors.Orange) }
                e.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 2) }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = GymColors.TextSecondary) }
        }
    }
}

@Composable
private fun SleepEditor(entry: SleepEntry?, vm: SleepViewModel, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val locale = currentLocale()
    val end = entry?.let { Instant.ofEpochMilli(it.sleepEnd).atZone(zone) }
    val start = entry?.let { Instant.ofEpochMilli(it.sleepStart).atZone(zone) }
    var wakeDate by remember { mutableStateOf(end?.toLocalDate() ?: LocalDate.now()) }
    var bed by remember { mutableIntStateOf(start?.let { it.hour * 60 + it.minute } ?: (23 * 60)) }
    var wake by remember { mutableIntStateOf(end?.let { it.hour * 60 + it.minute } ?: (7 * 60)) }
    var quality by remember { mutableStateOf(entry?.quality) }
    var note by remember { mutableStateOf(entry?.note.orEmpty()) }
    var error by remember { mutableStateOf<Int?>(null) }
    var pick by remember { mutableStateOf<String?>(null) }

    // live preview of the duration that will be saved
    val preview = remember(wakeDate, bed, wake) {
        val (s, e) = com.gympro.app.domain.logic.SleepLogic.resolve(wakeDate, bed, wake, zone)
        ((e - s) / 60_000L).toInt()
    }

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = GymColors.Card,
        title = { Text(stringResource(if (entry == null) R.string.sleep_add else R.string.sleep_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    stringResource(R.string.sleep_woke_on, java.time.format.DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(wakeDate)),
                    { pick = "date" }, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.CalendarMonth
                )
                SecondaryButton(stringResource(R.string.sleep_bedtime_at, formatMinutesOfDay(bed, locale)), { pick = "bed" }, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.Bedtime)
                SecondaryButton(stringResource(R.string.sleep_wake_at, formatMinutesOfDay(wake, locale)), { pick = "wake" }, Modifier.fillMaxWidth(), leadingIcon = Icons.Filled.WbSunny)
                Text(stringResource(R.string.sleep_total_line, formatSleep(preview)), style = MaterialTheme.typography.titleSmall, color = GymColors.Orange)
                Text(stringResource(R.string.sleep_quality_title), style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..5).toList()) { q -> ChoicePill(q.toString(), quality == q, { quality = if (quality == q) null else q }) }
                }
                CustomTextField(note, { note = it.take(300) }, stringResource(R.string.sleep_note_optional), singleLine = false)
                error?.let { Text(stringResource(it), color = GymColors.Error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.save(entry?.id ?: 0L, wakeDate, bed, wake, quality, note) { r ->
                    when (r) {
                        SleepSaveResult.SAVED -> onDismiss()
                        SleepSaveResult.INVALID_DURATION -> error = R.string.sleep_err_duration
                        SleepSaveResult.OVERLAP -> error = R.string.sleep_err_overlap
                        SleepSaveResult.IN_FUTURE -> error = R.string.sleep_err_future
                    }
                }
            }) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
    when (pick) {
        "date" -> DayPickerDialog(wakeDate.toEpochDay(), { wakeDate = LocalDate.ofEpochDay(it); pick = null }, { pick = null })
        "bed" -> GymTimePickerDialog(bed, { bed = it; pick = null }, { pick = null })
        "wake" -> GymTimePickerDialog(wake, { wake = it; pick = null }, { pick = null })
    }
}
