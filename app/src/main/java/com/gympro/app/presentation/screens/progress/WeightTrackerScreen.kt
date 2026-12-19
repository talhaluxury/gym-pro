package com.gympro.app.presentation.screens.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.usecase.SaveWeightUseCase
import com.gympro.app.domain.usecase.SetTargetWeightUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.domain.logic.NutritionDates

@Composable
fun WeightTrackerScreen(onBack: () -> Unit, vm: WeightTrackerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val format = rememberDateFormatter()
    var editing by remember { mutableStateOf<WeightEntry?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WeightEntry?>(null) }
    var settingTarget by rememberSaveable { mutableStateOf(false) }

    if (!state.loaded) { LoadingState(); return }
    val unit = state.units.weight
    val unitLabel = weightUnitLabel(unit)

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.weight_title), onBack = onBack)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { WeightUnitToggle(unit, vm::setUnit) }

            item {
                GymSurfaceCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        StatTile(
                            state.stats.current?.let { "${NumberFormats.weight(it.weightKg, unit)} $unitLabel" } ?: "\u2014",
                            stringResource(R.string.card_current_weight), Modifier.weight(1f)
                        )
                        StatTile(
                            state.stats.changeKg?.let { NumberFormats.signed1(UnitConverter.kgToDisplay(it, unit)) + " " + unitLabel } ?: "\u2014",
                            stringResource(R.string.weight_change_since_start), Modifier.weight(1f), GymColors.Orange
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.progress_target_weight), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                            Text(
                                state.targetKg?.let { "${NumberFormats.weight(it, unit)} $unitLabel" } ?: stringResource(R.string.weight_no_target),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(onClick = { settingTarget = true }) {
                            Text(stringResource(if (state.targetKg == null) R.string.weight_set_target else R.string.action_edit), color = GymColors.Orange)
                        }
                    }
                }
            }

            item {
                SectionHeader(stringResource(R.string.weight_over_time))
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChartRange.values().toList()) { r ->
                        ChoicePill(stringResource(r.labelRes()), state.range == r, { vm.selectRange(r) }, Modifier)
                    }
                }
                Spacer(Modifier.height(8.dp))
                GymSurfaceCard {
                    if (state.chartPoints.size >= 2) {
                        DateLineChart(
                            series = listOf(LineSeries("", GymColors.PurpleLight, state.chartPoints.map { it.copy(value = UnitConverter.kgToDisplay(it.value, unit)) })),
                            formatValue = { NumberFormats.decimal1(it) },
                            formatDate = format
                        )
                    } else {
                        EmptyState(
                            stringResource(R.string.progress_chart_empty_title),
                            stringResource(R.string.progress_chart_empty_body),
                            Icons.AutoMirrored.Filled.TrendingUp
                        )
                    }
                }
            }

            item { PrimaryButton(stringResource(R.string.weight_add), onClick = { adding = true }, leadingIcon = Icons.Filled.Add) }

            item { SectionHeader(stringResource(R.string.weight_history)) }
            if (state.entries.isEmpty()) {
                item {
                    GymSurfaceCard {
                        EmptyState(stringResource(R.string.weight_empty_title), stringResource(R.string.weight_empty_body), Icons.Filled.MonitorWeight)
                    }
                }
            } else {
                items(state.entries, key = { it.id }) { entry ->
                    val index = state.entries.indexOf(entry)
                    val older = state.entries.getOrNull(index + 1)
                    GymSurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${NumberFormats.weight(entry.weightKg, unit)} $unitLabel", style = MaterialTheme.typography.titleMedium)
                                Text(format(entry.epochDay), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                                if (older != null) {
                                    Text(
                                        NumberFormats.signed1(UnitConverter.kgToDisplay(entry.weightKg - older.weightKg, unit)) + " " + unitLabel,
                                        style = MaterialTheme.typography.bodySmall, color = GymColors.Orange
                                    )
                                }
                                entry.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
                            }
                            IconButton(onClick = { editing = entry }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = GymColors.PurpleLight) }
                            IconButton(onClick = { deleting = entry }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = GymColors.Error) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (adding || editing != null) {
        WeightDialog(
            existing = editing,
            unit = unit,
            suggestedKg = state.stats.current?.weightKg ?: state.profileWeightKg,
            onSave = { text, day, note, report -> vm.save(editing?.id ?: 0L, text, unit, day, note, report) },
            onDismiss = { adding = false; editing = null }
        )
    }
    deleting?.let { entry ->
        ConfirmationDialog(
            title = stringResource(R.string.weight_delete_title),
            message = stringResource(R.string.weight_delete_message, NumberFormats.weight(entry.weightKg, unit) + " " + unitLabel, format(entry.epochDay)),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(entry.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
    if (settingTarget) {
        TargetWeightDialog(
            currentKg = state.targetKg, unit = unit,
            onSave = { text, report -> vm.saveTarget(text, unit, report) },
            onDismiss = { settingTarget = false }
        )
    }
}

@Composable
private fun WeightDialog(
    existing: WeightEntry?,
    unit: WeightUnit,
    suggestedKg: Float?,
    onSave: (text: String, epochDay: Long, note: String?, report: (SaveWeightUseCase.Result) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable {
        mutableStateOf((existing?.weightKg ?: suggestedKg)?.let { NumberFormats.weight(it, unit) } ?: "")
    }
    var day by rememberSaveable { mutableLongStateOf(existing?.epochDay ?: NutritionDates.today()) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var error by remember { mutableStateOf<SaveWeightUseCase.Result?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        titleContentColor = GymColors.TextPrimary,
        title = { Text(stringResource(if (existing == null) R.string.weight_add else R.string.weight_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CustomTextField(
                    value = text, onValueChange = { text = it; error = null },
                    label = stringResource(R.string.weight_field),
                    suffix = weightUnitLabel(unit),
                    keyboardType = KeyboardType.Decimal,
                    errorText = weightError(error, unit)
                )
                DateField(stringResource(R.string.field_date), day, { day = it })
                CustomTextField(value = note, onValueChange = { note = it.take(500) }, label = stringResource(R.string.field_note_optional), imeAction = ImeAction.Done)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                onSave(text, day, note) { result ->
                    saving = false
                    if (result is SaveWeightUseCase.Result.Saved) onDismiss() else error = result
                }
            }) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
}

@Composable
private fun weightError(result: SaveWeightUseCase.Result?, unit: WeightUnit): String? = when (result) {
    null, is SaveWeightUseCase.Result.Saved -> null
    SaveWeightUseCase.Result.Empty -> stringResource(R.string.error_enter_value)
    SaveWeightUseCase.Result.NotANumber -> stringResource(R.string.error_not_a_number)
    SaveWeightUseCase.Result.OutOfRange -> stringResource(
        R.string.error_progress_weight_range,
        NumberFormats.weight(20f, unit), NumberFormats.weight(500f, unit), weightUnitLabel(unit)
    )
    SaveWeightUseCase.Result.InvalidDate -> stringResource(R.string.error_invalid_date)
    SaveWeightUseCase.Result.NoteTooLong -> stringResource(R.string.error_note_too_long)
    SaveWeightUseCase.Result.Failed -> stringResource(R.string.error_save_failed)
}

@Composable
private fun TargetWeightDialog(
    currentKg: Float?,
    unit: WeightUnit,
    onSave: (String, (SetTargetWeightUseCase.Result) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(currentKg?.let { NumberFormats.weight(it, unit) } ?: "") }
    var error by remember { mutableStateOf<SetTargetWeightUseCase.Result?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        titleContentColor = GymColors.TextPrimary,
        title = { Text(stringResource(R.string.weight_set_target)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(
                    value = text, onValueChange = { text = it; error = null },
                    label = stringResource(R.string.progress_target_weight), suffix = weightUnitLabel(unit),
                    keyboardType = KeyboardType.Decimal,
                    errorText = when (error) {
                        SetTargetWeightUseCase.Result.NotANumber -> stringResource(R.string.error_not_a_number)
                        SetTargetWeightUseCase.Result.OutOfRange -> stringResource(
                            R.string.error_progress_weight_range, NumberFormats.weight(20f, unit), NumberFormats.weight(500f, unit), weightUnitLabel(unit)
                        )
                        else -> null
                    }
                )
                Text(stringResource(R.string.weight_target_hint), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(text) { r ->
                    if (r == SetTargetWeightUseCase.Result.Saved || r == SetTargetWeightUseCase.Result.Cleared) onDismiss() else error = r
                }
            }) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
}
