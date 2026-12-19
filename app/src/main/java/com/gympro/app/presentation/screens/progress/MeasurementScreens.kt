package com.gympro.app.presentation.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.MeasurementComparison
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.NumberInput
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.ProgressValidation
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.usecase.SaveMeasurementUseCase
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

// ---------------------------------------------------------------------------------------------------------------------
// List + comparison
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun BodyMeasurementsScreen(onBack: () -> Unit, onAdd: () -> Unit, onEdit: (Long) -> Unit, vm: MeasurementsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val format = rememberDateFormatter()
    var deleting by remember { mutableStateOf<BodyMeasurement?>(null) }
    if (!state.loaded) { LoadingState(); return }
    val unit = state.units.length

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.progress_measurements), onBack = onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { LengthUnitToggle(unit, vm::setUnit) }
            item { PrimaryButton(stringResource(R.string.progress_add_measurement), onClick = onAdd, leadingIcon = Icons.Filled.Add) }

            if (state.entries.size >= 2) item { CompareCard(state.entries, unit) }

            item { SectionHeader(stringResource(R.string.meas_history)) }
            if (state.entries.isEmpty()) {
                item {
                    GymSurfaceCard {
                        EmptyState(stringResource(R.string.meas_empty_title), stringResource(R.string.meas_empty_body), Icons.Filled.Straighten)
                    }
                }
            } else {
                items(state.entries, key = { it.id }) { m ->
                    GymSurfaceCard(contentPadding = PaddingValues(start = 16.dp, top = 8.dp, bottom = 12.dp, end = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(format(m.epochDay), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onEdit(m.id) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit), tint = GymColors.PurpleLight) }
                            IconButton(onClick = { deleting = m }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = GymColors.Error) }
                        }
                        Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MeasurementField.values().filter { m[it] != null }.forEach { f ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(f.labelRes()), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                                    Text("${NumberFormats.length(m[f]!!, unit)} ${lengthUnitLabel(unit)}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            m.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    deleting?.let { m ->
        ConfirmationDialog(
            title = stringResource(R.string.meas_delete_title),
            message = stringResource(R.string.meas_delete_message, format(m.epochDay)),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(m.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

/** Compare any two measuring sessions: shows each measurement they have in common and the difference. */
@Composable
private fun CompareCard(entries: List<BodyMeasurement>, unit: LengthUnit) {
    val format = rememberDateFormatter()
    // Defaults: oldest vs newest. Ids survive rotation; if an entry is deleted the defaults apply again.
    var beforeId by rememberSaveable { mutableLongStateOf(0L) }
    var afterId by rememberSaveable { mutableLongStateOf(0L) }
    val before = entries.firstOrNull { it.id == beforeId } ?: entries.last()
    val after = entries.firstOrNull { it.id == afterId } ?: entries.first()
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = choosing "before"

    SectionHeader(stringResource(R.string.meas_compare))
    GymSurfaceCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateChip(stringResource(R.string.compare_earlier), format(before.epochDay), Modifier.weight(1f)) { picking = true }
            DateChip(stringResource(R.string.compare_later), format(after.epochDay), Modifier.weight(1f)) { picking = false }
        }
        Spacer(Modifier.height(12.dp))
        val rows = MeasurementComparison.compare(before, after)
        if (before.id == after.id) {
            Text(stringResource(R.string.compare_pick_two), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        } else if (rows.isEmpty()) {
            Text(stringResource(R.string.meas_compare_nothing), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(r.field.labelRes()), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1.4f))
                        Text(r.before?.let { NumberFormats.length(it, unit) } ?: "\u2014", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(r.after?.let { NumberFormats.length(it, unit) } ?: "\u2014", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(
                            r.delta?.let { NumberFormats.signed1(UnitConverter.cmToDisplay(it, unit)) } ?: "\u2014",
                            style = MaterialTheme.typography.titleSmall, color = GymColors.Orange,
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                        )
                    }
                }
                Text(stringResource(R.string.meas_compare_unit, lengthUnitLabel(unit)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
        }
    }
    picking?.let { choosingBefore ->
        AlertDialog(
            onDismissRequest = { picking = null },
            containerColor = GymColors.Card,
            title = { Text(stringResource(if (choosingBefore) R.string.compare_earlier else R.string.compare_later)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(entries, key = { it.id }) { m ->
                        Text(
                            format(m.epochDay),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (choosingBefore) beforeId = m.id else afterId = m.id
                                picking = null
                            }.padding(vertical = 14.dp)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { picking = null }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}

@Composable
internal fun DateChip(caption: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .androidxClip()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(caption, style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

private fun Modifier.androidxClip(): Modifier =
    this.then(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)))

// ---------------------------------------------------------------------------------------------------------------------
// Editor (add / edit)
// ---------------------------------------------------------------------------------------------------------------------

private val measurementTextsSaver = Saver<androidx.compose.runtime.snapshots.SnapshotStateMap<MeasurementField, String>, List<String>>(
    save = { map -> map.entries.flatMap { listOf(it.key.name, it.value) } },
    restore = { list ->
        mutableStateMapOf<MeasurementField, String>().apply {
            list.chunked(2).forEach { put(MeasurementField.valueOf(it[0]), it[1]) }
        }
    }
)

private val editorGroups: List<List<MeasurementField>> = listOf(
    listOf(MeasurementField.SHOULDERS, MeasurementField.NECK, MeasurementField.CHEST, MeasurementField.WAIST, MeasurementField.HIPS),
    listOf(MeasurementField.LEFT_ARM, MeasurementField.RIGHT_ARM),
    listOf(MeasurementField.LEFT_THIGH, MeasurementField.RIGHT_THIGH),
    listOf(MeasurementField.LEFT_CALF, MeasurementField.RIGHT_CALF)
)

@Composable
fun MeasurementEditorScreen(onBack: () -> Unit, onSaved: () -> Unit, vm: MeasurementEditorViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (!state.loaded) { LoadingState(); return }
    if (state.notFound) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(stringResource(R.string.meas_edit), onBack = onBack)
            EmptyState(stringResource(R.string.meas_not_found), "", Icons.Filled.Straighten)
        }
        return
    }

    var unit by rememberSaveable { mutableStateOf(state.units.length) }
    val existing = state.existing
    // Typed values survive rotation / process death.
    val texts = rememberSaveable(existing, saver = measurementTextsSaver) {
        mutableStateMapOf<MeasurementField, String>().apply {
            existing?.values?.forEach { (f, cm) -> put(f, NumberFormats.length(cm, state.units.length)) }
        }
    }
    var day by rememberSaveable { mutableLongStateOf(existing?.epochDay ?: NutritionDates.today()) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var result by remember { mutableStateOf<SaveMeasurementUseCase.Result?>(null) }
    var saving by remember { mutableStateOf(false) }

    ProgressPage(stringResource(if (existing == null) R.string.progress_add_measurement else R.string.meas_edit), onBack) {
        LengthUnitToggle(unit, onSelect = { newUnit ->
            if (newUnit != unit) {
                // Convert what was already typed so the numbers keep meaning the same length.
                MeasurementField.values().forEach { f ->
                    val typed = texts[f]?.let { NumberInput.parse(it) } ?: return@forEach
                    texts[f] = NumberFormats.length(UnitConverter.displayToCm(typed, unit), newUnit)
                }
                unit = newUnit
                vm.setUnit(newUnit)
            }
        })
        Text(stringResource(R.string.meas_optional_hint), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        DateField(stringResource(R.string.field_date), day, { day = it })

        val min = NumberFormats.length(ProgressValidation.MIN_MEASUREMENT_CM, unit)
        val max = NumberFormats.length(ProgressValidation.MAX_MEASUREMENT_CM, unit)
        editorGroups.forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (group.size == 2) {
                    group.forEach { f -> MeasureField(f, texts, unit, result, min, max, Modifier.weight(1f)) }
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { f -> MeasureField(f, texts, unit, result, min, max, Modifier) }
                    }
                }
            }
        }
        CustomTextField(note, { note = it.take(500) }, stringResource(R.string.field_note_optional), imeAction = ImeAction.Done)
        ErrorText(
            when (val r = result) {
                SaveMeasurementUseCase.Result.NothingEntered -> stringResource(R.string.meas_error_nothing)
                SaveMeasurementUseCase.Result.InvalidDate -> stringResource(R.string.error_invalid_date)
                SaveMeasurementUseCase.Result.NoteTooLong -> stringResource(R.string.error_note_too_long)
                SaveMeasurementUseCase.Result.Failed -> stringResource(R.string.error_save_failed)
                else -> null
            }
        )
        PrimaryButton(stringResource(R.string.action_save), loading = saving, onClick = {
            saving = true
            vm.save(day, texts.toMap(), unit, note) { r ->
                saving = false
                if (r is SaveMeasurementUseCase.Result.Saved) onSaved() else result = r
            }
        })
        SecondaryButton(stringResource(R.string.action_cancel), onClick = onBack)
    }
}

@Composable
private fun MeasureField(
    field: MeasurementField,
    texts: androidx.compose.runtime.snapshots.SnapshotStateMap<MeasurementField, String>,
    unit: LengthUnit,
    result: SaveMeasurementUseCase.Result?,
    min: String,
    max: String,
    modifier: Modifier
) {
    val error = when {
        result is SaveMeasurementUseCase.Result.NotANumber && result.field == field -> stringResource(R.string.error_not_a_number)
        result is SaveMeasurementUseCase.Result.OutOfRange && result.field == field ->
            stringResource(R.string.error_measure_range, min, max, lengthUnitLabel(unit))
        else -> null
    }
    CustomTextField(
        value = texts[field] ?: "",
        onValueChange = { texts[field] = it },
        label = stringResource(field.labelRes()),
        modifier = modifier,
        suffix = lengthUnitLabel(unit),
        keyboardType = KeyboardType.Decimal,
        errorText = error
    )
}
