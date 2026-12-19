package com.gympro.app.presentation.screens.nutrition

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.NutritionInput
import com.gympro.app.domain.logic.NutritionReports
import com.gympro.app.domain.model.WaterDay
import com.gympro.app.domain.model.WaterEntry
import com.gympro.app.domain.usecase.AddWaterUseCase
import com.gympro.app.domain.usecase.DeleteWaterUseCase
import com.gympro.app.domain.usecase.ObserveWaterGoalUseCase
import com.gympro.app.domain.usecase.ObserveWaterUseCase
import com.gympro.app.domain.usecase.SetWaterGoalUseCase
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.ProgressRing
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.TargetBarChart
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

const val DEFAULT_WATER_GOAL_ML = 2500
private val WaterBlue = Color(0xFF4FC3F7)

data class WaterUiState(
    val epochDay: Long = NutritionDates.today(),
    val goalMl: Int? = null,
    val entries: List<WaterEntry> = emptyList(),
    val history: List<WaterDay> = emptyList() // last 7 days, oldest first, ending today
) {
    val totalMl: Int get() = entries.sumOf { it.amountMl }
    val effectiveGoalMl: Int get() = goalMl ?: DEFAULT_WATER_GOAL_ML
}

/**
 * Today's water. The day is driven by the date ticker, so at midnight the tracker starts from 0 again while earlier
 * days stay in the history (nothing is ever deleted or reset in the database).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WaterViewModel @Inject constructor(
    observeWater: ObserveWaterUseCase,
    observeGoal: ObserveWaterGoalUseCase,
    private val addWater: AddWaterUseCase,
    private val deleteWater: DeleteWaterUseCase,
    private val setGoal: SetWaterGoalUseCase
) : ViewModel() {
    val state: StateFlow<WaterUiState> = NutritionDates.todayTicker().flatMapLatest { today ->
        combine(observeWater(today - 6, today).catch { emit(emptyList()) }, observeGoal().catch { emit(null) }) { week, goal ->
            WaterUiState(
                epochDay = today, goalMl = goal,
                entries = week.filter { NutritionDates.epochDayOf(it.loggedAt) == today },
                history = NutritionReports.waterByDay(week, today - 6, today)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WaterUiState())

    var customText by mutableStateOf("")
        private set
    var customError by mutableStateOf(false)
        private set

    @JvmName("updateCustomText") fun setCustomText(t: String) { customText = t.take(5); customError = false }

    fun add(ml: Int) {
        viewModelScope.launch { runCatching { addWater(ml, state.value.epochDay) } }
    }

    fun addCustom() {
        val ml = NutritionInput.parseInt(customText)
        if (ml == null || ml <= 0 || ml > 5000) { customError = true; return }
        add(ml)
        customText = ""
    }

    fun remove(id: Long) { viewModelScope.launch { runCatching { deleteWater(id) } } }

    /** Returns false when [ml] is outside 500..10000. */
    fun saveGoal(ml: Int?): Boolean {
        if (ml == null || ml !in 500..10_000) return false
        viewModelScope.launch { runCatching { setGoal(ml) } }
        return true
    }
}

@Composable
fun WaterScreen(onBack: () -> Unit, vm: WaterViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editGoal by remember { mutableStateOf(false) }
    val goal = state.effectiveGoalMl
    val total = state.totalMl

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.diet_water), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GymSurfaceCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ProgressRing(progress = total.toFloat() / goal, diameter = 130.dp, colors = listOf(WaterBlue, Color(0xFF81D4FA))) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatLitres(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.unit_litres), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.value_of_target_ml, total.toString(), goal.toString()), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (total >= goal) stringResource(R.string.water_goal_reached)
                            else stringResource(R.string.water_remaining, (goal - total).toString()),
                            style = MaterialTheme.typography.bodyMedium, color = if (total >= goal) GymColors.Success else GymColors.TextSecondary
                        )
                        if (state.goalMl == null) {
                            Text(stringResource(R.string.water_default_goal_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        }
                        TextButton(onClick = { editGoal = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = GymColors.Orange)
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text(stringResource(R.string.water_edit_goal), color = GymColors.Orange)
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(100, 250, 500).forEach { ml ->
                    SecondaryButton(stringResource(R.string.water_add_ml, ml), onClick = { vm.add(ml) }, modifier = Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CustomTextField(
                    vm.customText, vm::setCustomText, stringResource(R.string.water_custom), suffix = stringResource(R.string.unit_ml),
                    keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f),
                    errorText = if (vm.customError) stringResource(R.string.error_water_amount) else null
                )
                PrimaryButton(stringResource(R.string.water_add), onClick = vm::addCustom, leadingIcon = Icons.Filled.Add, modifier = Modifier.weight(0.7f).padding(top = 4.dp))
            }

            SectionHeader(stringResource(R.string.water_today_entries))
            if (state.entries.isEmpty()) {
                Text(stringResource(R.string.diet_water_empty), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            } else {
                GymSurfaceCard {
                    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
                    state.entries.asReversed().forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = GymColors.Border)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                java.time.Instant.ofEpochMilli(e.loggedAt).atZone(java.time.ZoneId.systemDefault()).format(timeFmt),
                                style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f)
                            )
                            Text(stringResource(R.string.unit_value_ml, e.amountMl.toString()), style = MaterialTheme.typography.titleSmall)
                            IconButton(onClick = { vm.remove(e.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = GymColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            SectionHeader(stringResource(R.string.water_history))
            GymSurfaceCard {
                val locale = LocalConfiguration.current.locales[0]
                TargetBarChart(
                    values = state.history.map { it.totalMl.toFloat() },
                    labels = state.history.map { LocalDate.ofEpochDay(it.epochDay).format(DateTimeFormatter.ofPattern("d MMM", locale)) },
                    target = goal.toFloat(), barColor = WaterBlue
                )
                Spacer(Modifier.height(8.dp))
                state.history.asReversed().forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(LocalDate.ofEpochDay(d.epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM", locale)), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        Text(
                            stringResource(R.string.water_day_total, d.totalMl.toString(), formatLitres(d.totalMl)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (editGoal) {
        var text by remember { mutableStateOf(goal.toString()) }
        var bad by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editGoal = false },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.water_edit_goal)) },
            text = {
                CustomTextField(
                    text, { text = it.take(5); bad = false }, stringResource(R.string.water_goal_label), suffix = stringResource(R.string.unit_ml),
                    keyboardType = KeyboardType.Number, errorText = if (bad) stringResource(R.string.error_water_goal) else null
                )
            },
            confirmButton = {
                TextButton(onClick = { if (vm.saveGoal(NutritionInput.parseInt(text))) editGoal = false else bad = true }) {
                    Text(stringResource(R.string.action_save), color = GymColors.Orange)
                }
            },
            dismissButton = { TextButton(onClick = { editGoal = false }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}
