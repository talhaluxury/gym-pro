package com.gympro.app.presentation.screens.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.NumberInput
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.GoalDraft
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.usecase.GoalItem
import com.gympro.app.domain.usecase.GoalsData
import com.gympro.app.domain.usecase.SaveGoalUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymProgressBar
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.screens.nutrition.isUrdu
import com.gympro.app.presentation.theme.GymColors

@Composable
fun GoalsScreen(onBack: () -> Unit, vm: GoalsViewModel = hiltViewModel()) {
    val data by vm.state.collectAsStateWithLifecycle()
    val d = data
    if (d == null) { LoadingState(); return }
    var editing by remember { mutableStateOf<GoalItem?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<GoalItem?>(null) }
    var showCompleted by rememberSaveable { mutableStateOf(false) }

    ProgressPage(stringResource(R.string.goals_title), onBack) {
        PrimaryButton(stringResource(R.string.goal_add), onClick = { creating = true }, leadingIcon = Icons.Filled.Add)
        if (d.active.isEmpty() && d.completed.isEmpty()) {
            GymSurfaceCard { EmptyState(stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_body), Icons.Filled.Flag) }
        }
        if (d.active.isNotEmpty()) {
            SectionHeader(stringResource(R.string.goals_active))
            d.active.forEach { g -> GoalCard(g, d, onEdit = { editing = g }, onToggle = { vm.setCompleted(g.goal.id, true) }, onDelete = { deleting = g }) }
        }
        if (d.completed.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(stringResource(R.string.goals_completed_count, d.completed.size), showCompleted, { showCompleted = !showCompleted })
            }
            if (showCompleted) d.completed.forEach { g -> GoalCard(g, d, onEdit = { editing = g }, onToggle = { vm.setCompleted(g.goal.id, false) }, onDelete = { deleting = g }) }
        }
    }

    if (creating || editing != null) {
        GoalDialog(d, editing, onDismiss = { creating = false; editing = null }, onSave = { draft, onResult -> vm.save(draft, onResult) },
            onSaved = { creating = false; editing = null })
    }
    deleting?.let { g ->
        ConfirmationDialog(
            title = stringResource(R.string.goal_delete_title), message = stringResource(R.string.goal_delete_message, goalTitle(g)),
            confirmText = stringResource(R.string.action_delete), dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.delete(g.goal.id); deleting = null }, onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun goalTitle(g: GoalItem): String = g.goal.title.ifBlank { stringResource(g.goal.type.labelRes()) }

@Composable
private fun GoalCard(item: GoalItem, d: GoalsData, onEdit: () -> Unit, onToggle: () -> Unit, onDelete: () -> Unit) {
    val g = item.goal
    val units = d.units
    val urdu = isUrdu()
    val format = rememberDateFormatter()
    val w = weightUnitLabel(units.weight)
    val l = lengthUnitLabel(units.length)
    GymSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(goalTitle(item), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(g.type.labelRes()), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            // Current vs target, in the user's units.
            val (cur, tgt) = when (g.type) {
                GoalType.TARGET_WEIGHT, GoalType.STRENGTH ->
                    item.progress.current?.let { NumberFormats.weight(it, units.weight) + " $w" } to g.targetValue?.let { NumberFormats.weight(it, units.weight) + " $w" }
                GoalType.WAIST ->
                    item.progress.current?.let { NumberFormats.length(it, units.length) + " $l" } to g.targetValue?.let { NumberFormats.length(it, units.length) + " $l" }
                GoalType.WORKOUT_CONSISTENCY ->
                    item.progress.current?.let { stringResource(R.string.goal_sessions_this_week, it.toInt()) } to g.targetValue?.let { stringResource(R.string.goal_sessions_per_week, it.toInt()) }
                GoalType.GENERAL -> null to null
            }
            if (tgt != null) {
                Text(stringResource(R.string.goal_current_target, cur ?: "\u2014", tgt), style = MaterialTheme.typography.bodyMedium)
            }
            val fraction = item.progress.fraction
            if (fraction != null) {
                GymProgressBar(fraction, color = if (item.progress.reached) GymColors.Success else GymColors.Purple)
                Text(stringResource(R.string.goal_percent, (fraction * 100).toInt()), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            } else if (g.type != GoalType.GENERAL) {
                Text(stringResource(R.string.goal_no_data), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            item.exercise?.let { ex ->
                Text(if (urdu && ex.nameUr != null) ex.nameUr else ex.name, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            g.targetEpochDay?.let { Text(stringResource(R.string.goal_target_date, format(it)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary) }
            g.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (!g.isCompleted && item.progress.reached) {
                Text(stringResource(R.string.goal_reached_hint), style = MaterialTheme.typography.bodyMedium, color = GymColors.Success)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton(stringResource(if (g.isCompleted) R.string.goal_reopen else R.string.goal_complete), onClick = onToggle, modifier = Modifier.weight(1.4f))
                SecondaryButton(stringResource(R.string.action_edit), onClick = onEdit, modifier = Modifier.weight(1f))
            }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = GymColors.Error) }
        }
    }
}

@Composable
private fun GoalDialog(
    d: GoalsData,
    existing: GoalItem?,
    onDismiss: () -> Unit,
    onSave: (GoalDraft, (SaveGoalUseCase.Result) -> Unit) -> Unit,
    onSaved: () -> Unit
) {
    val units = d.units
    val urdu = isUrdu()
    val edit = existing?.goal
    var type by rememberSaveable { mutableStateOf(edit?.type ?: GoalType.TARGET_WEIGHT) }
    var title by rememberSaveable { mutableStateOf(edit?.title ?: "") }
    var note by rememberSaveable { mutableStateOf(edit?.note ?: "") }
    var targetText by rememberSaveable {
        mutableStateOf(
            edit?.targetValue?.let {
                when (edit?.type) {
                    GoalType.TARGET_WEIGHT, GoalType.STRENGTH -> NumberFormats.weight(it, units.weight)
                    GoalType.WAIST -> NumberFormats.length(it, units.length)
                    GoalType.WORKOUT_CONSISTENCY -> it.toInt().toString()
                    GoalType.GENERAL, null -> ""
                }
            } ?: ""
        )
    }
    var exerciseId by rememberSaveable { mutableStateOf(edit?.exerciseId) }
    var dateDay by rememberSaveable { mutableStateOf(edit?.targetEpochDay) }
    var error by remember { mutableStateOf<Int?>(null) }
    val noStrength = type == GoalType.STRENGTH && d.strengthChoices.isEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = { Text(stringResource(if (edit == null) R.string.goal_add else R.string.goal_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (edit == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GoalType.values().toList()) { t -> ChoicePill(stringResource(t.labelRes()), type == t, { type = t; error = null }) }
                    }
                } else Text(stringResource(type.labelRes()), style = MaterialTheme.typography.titleSmall)
                CustomTextField(title, { title = it.take(80) }, stringResource(R.string.goal_title_hint))
                if (type != GoalType.GENERAL) {
                    if (type == GoalType.STRENGTH) {
                        if (noStrength) Text(stringResource(R.string.goal_no_strength_data), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(d.strengthChoices) { c ->
                                ChoicePill(if (urdu && c.exercise.nameUr != null) c.exercise.nameUr else c.exercise.name, exerciseId == c.exercise.id, { exerciseId = c.exercise.id })
                            }
                        }
                    }
                    val suffix = when (type) {
                        GoalType.TARGET_WEIGHT, GoalType.STRENGTH -> weightUnitLabel(units.weight)
                        GoalType.WAIST -> lengthUnitLabel(units.length)
                        else -> stringResource(R.string.goal_sessions_unit)
                    }
                    CustomTextField(
                        targetText, { targetText = it; error = null }, stringResource(R.string.goal_target_value),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, suffix = suffix,
                        errorText = error?.let { stringResource(it) }
                    )
                }
                if (type == GoalType.TARGET_WEIGHT || type == GoalType.WAIST || type == GoalType.STRENGTH || type == GoalType.GENERAL) {
                    DateField(stringResource(R.string.goal_date_optional), dateDay ?: com.gympro.app.domain.logic.NutritionDates.today(), { dateDay = it })
                    if (dateDay != null) TextButton(onClick = { dateDay = null }) { Text(stringResource(R.string.goal_clear_date), color = GymColors.TextSecondary) }
                }
                CustomTextField(note, { note = it.take(300) }, stringResource(R.string.field_note_optional), singleLine = false)
                Text(stringResource(R.string.goal_no_promise), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val target: Float? = when (type) {
                    GoalType.GENERAL -> null
                    GoalType.WORKOUT_CONSISTENCY -> NumberInput.parse(targetText)?.takeIf { it in 1f..14f }
                    GoalType.TARGET_WEIGHT, GoalType.STRENGTH -> NumberInput.parse(targetText)?.let { UnitConverter.displayToKg(it, units.weight) }
                    GoalType.WAIST -> NumberInput.parse(targetText)?.let { UnitConverter.displayToCm(it, units.length) }
                }
                if (type != GoalType.GENERAL && (target == null || target <= 0f)) { error = R.string.error_enter_value; return@TextButton }
                if (type == GoalType.GENERAL && title.isBlank()) { error = R.string.goal_general_needs_title; return@TextButton }
                if (type == GoalType.STRENGTH && exerciseId == null) { error = R.string.goal_pick_exercise; return@TextButton }
                val draft = GoalDraft(
                    id = edit?.id ?: 0L, type = type, title = title.trim(), startValue = edit?.startValue, targetValue = target,
                    exerciseId = if (type == GoalType.STRENGTH) exerciseId else null, targetEpochDay = dateDay,
                    note = note.trim().ifBlank { null }
                )
                onSave(draft) { r -> if (r is SaveGoalUseCase.Result.Saved) onSaved() else error = R.string.error_save_failed }
            }, enabled = !noStrength) { Text(stringResource(R.string.action_save), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
}
