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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.NutritionReports
import com.gympro.app.domain.model.DayTotals
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.usecase.ObserveMealEntriesUseCase
import com.gympro.app.domain.usecase.ObserveNutritionTargetUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.TargetBarChart
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class HistoryUiState(
    val isLoading: Boolean = true,
    val rangeDays: Int = 7,
    val days: List<DayTotals> = emptyList(), // oldest first
    val target: NutritionTarget? = null,
    val avgKcal: Float? = null,
    val avgProtein: Float? = null,
    val avgCarbs: Float? = null,
    val avgFat: Float? = null,
    val loggedDays: Int = 0
)

/** 7-day / 30-day report built from locally stored meals. Averages only count days where something was logged. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NutritionHistoryViewModel @Inject constructor(
    observeEntries: ObserveMealEntriesUseCase,
    observeTarget: ObserveNutritionTargetUseCase
) : ViewModel() {
    private val range = MutableStateFlow(7)

    val state: StateFlow<HistoryUiState> = combine(range, NutritionDates.todayTicker()) { r, today -> r to today }
        .flatMapLatest { (r, today) ->
            val from = today - (r - 1)
            combine(observeEntries(from, today).catch { emit(emptyList()) }, observeTarget().catch { emit(null) }) { entries, target ->
                val days = NutritionReports.dailyTotals(entries, from, today)
                HistoryUiState(
                    isLoading = false, rangeDays = r, days = days, target = target,
                    avgKcal = NutritionReports.averageOverLoggedDays(days) { it.kcal },
                    avgProtein = NutritionReports.averageOverLoggedDays(days) { it.protein },
                    avgCarbs = NutritionReports.averageOverLoggedDays(days) { it.carbs },
                    avgFat = NutritionReports.averageOverLoggedDays(days) { it.fat },
                    loggedDays = days.count { it.hasData }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setRange(days: Int) { range.value = days }
}

@Composable
fun NutritionHistoryScreen(onBack: () -> Unit, onOpenDay: (Long) -> Unit, vm: NutritionHistoryViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.nutrition_history_title), onBack = onBack)
        if (state.isLoading) {
            LoadingState()
            return@Column
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(stringResource(R.string.range_7_days), state.rangeDays == 7, { vm.setRange(7) }, Modifier.weight(1f))
                ChoicePill(stringResource(R.string.range_30_days), state.rangeDays == 30, { vm.setRange(30) }, Modifier.weight(1f))
            }

            if (state.loggedDays == 0) {
                Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            }

            val labels = state.days.map { LocalDate.ofEpochDay(it.epochDay).format(DateTimeFormatter.ofPattern("d MMM", locale)) }
            GymSurfaceCard {
                Text(stringResource(R.string.history_calories_chart), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.target != null) stringResource(R.string.history_target_line, state.target!!.calories)
                    else stringResource(R.string.history_no_target),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                TargetBarChart(
                    values = state.days.map { if (it.hasData) it.nutrients.kcal else null }, labels = labels,
                    target = state.target?.calories?.toFloat(), barColor = GymColors.Orange
                )
            }
            GymSurfaceCard {
                Text(stringResource(R.string.history_protein_chart), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.target != null) stringResource(R.string.history_protein_target_line, state.target!!.proteinG)
                    else stringResource(R.string.history_no_target),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                TargetBarChart(
                    values = state.days.map { if (it.hasData) it.nutrients.protein else null }, labels = labels,
                    target = state.target?.proteinG?.toFloat(), barColor = GymColors.Purple
                )
            }

            GymSurfaceCard {
                Text(stringResource(R.string.history_averages, state.loggedDays), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                AvgLine(stringResource(R.string.diet_calories), state.avgKcal?.let { stringResource(R.string.unit_value_kcal, formatKcal(it)) }, state.target?.calories?.let { state.avgKcal?.let { a -> a / it } })
                AvgLine(stringResource(R.string.macro_protein), state.avgProtein?.let { stringResource(R.string.unit_value_g, formatGrams(it)) }, state.target?.proteinG?.let { state.avgProtein?.let { a -> a / it } })
                AvgLine(stringResource(R.string.macro_carbs), state.avgCarbs?.let { stringResource(R.string.unit_value_g, formatGrams(it)) }, state.target?.carbsG?.let { state.avgCarbs?.let { a -> a / it } })
                AvgLine(stringResource(R.string.macro_fat), state.avgFat?.let { stringResource(R.string.unit_value_g, formatGrams(it)) }, state.target?.fatG?.let { state.avgFat?.let { a -> a / it } })
            }

            SectionHeader(stringResource(R.string.history_daily_totals))
            state.days.asReversed().forEach { d ->
                GymSurfaceCard(onClick = { onOpenDay(d.epochDay) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                LocalDate.ofEpochDay(d.epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM", locale)),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                if (d.hasData) stringResource(R.string.history_day_macros, formatGrams(d.nutrients.protein), formatGrams(d.nutrients.carbs), formatGrams(d.nutrients.fat))
                                else stringResource(R.string.history_nothing_logged),
                                style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                            )
                        }
                        if (d.hasData) {
                            val pct = state.target?.let { Math.round(d.nutrients.kcal / it.calories * 100f) }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.unit_value_kcal, formatKcal(d.nutrients.kcal)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (pct != null) Text(stringResource(R.string.history_percent_of_target, pct), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.nutrition_estimate_disclaimer), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AvgLine(label: String, value: String?, ratioToTarget: Float?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Text(
            buildString {
                append(value ?: "\u2014")
                if (value != null && ratioToTarget != null) append("  (").append(Math.round(ratioToTarget * 100f)).append("%)")
            },
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold
        )
    }
}
