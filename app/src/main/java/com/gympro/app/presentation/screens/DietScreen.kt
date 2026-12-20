package com.gympro.app.presentation.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BreakfastDining
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.NutritionReports
import com.gympro.app.domain.model.DayNutrition
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.usecase.DeleteMealEntryUseCase
import com.gympro.app.domain.usecase.ObserveDayNutritionUseCase
import com.gympro.app.domain.usecase.ObserveNutritionTargetUseCase
import com.gympro.app.domain.usecase.ObserveScheduledWorkoutsUseCase
import com.gympro.app.domain.usecase.ObserveWaterGoalUseCase
import com.gympro.app.domain.usecase.ObserveWaterUseCase
import com.gympro.app.domain.usecase.ObserveWorkoutHistoryUseCase
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.IconBadge
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.ProgressCard
import com.gympro.app.presentation.components.ProgressRing
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.SettingsRow
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.screens.nutrition.formatGrams
import com.gympro.app.presentation.screens.nutrition.formatKcal
import com.gympro.app.presentation.screens.nutrition.formatLitres
import com.gympro.app.presentation.screens.nutrition.formatQuantity
import com.gympro.app.presentation.screens.nutrition.isUrdu
import com.gympro.app.presentation.screens.nutrition.labelRes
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

/** [key] matches MealEntryEntity.mealType. */
enum class MealType(val key: String, @StringRes val labelRes: Int, val icon: ImageVector) {
    BREAKFAST("BREAKFAST", R.string.meal_breakfast, Icons.Filled.BreakfastDining),
    LUNCH("LUNCH", R.string.meal_lunch, Icons.Filled.LunchDining),
    DINNER("DINNER", R.string.meal_dinner, Icons.Filled.DinnerDining),
    SNACK("SNACK", R.string.meal_snacks, Icons.Filled.Fastfood);

    companion object {
        fun fromKey(key: String?): MealType? = values().firstOrNull { it.key == key }
    }
}

/** A finished workout shown on the nutrition dashboard. Duration only: calories burned are never estimated here. */
data class DayWorkout(val name: String, val durationMin: Int)

/**
 * Everything the nutrition dashboard shows for one day. [target] is null until the user saves targets, in which case
 * the screen asks them to set targets instead of inventing numbers.
 */
data class DietUiState(
    val isLoading: Boolean = true,
    val epochDay: Long = NutritionDates.today(),
    val isToday: Boolean = true,
    val target: NutritionTarget? = null,
    val day: DayNutrition = NutritionReports.day(NutritionDates.today(), emptyList()),
    val waterMl: Int = 0,
    val waterGoalMl: Int? = null,
    val completedWorkouts: List<DayWorkout> = emptyList(),
    val plannedWorkout: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DietViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val observeDay: ObserveDayNutritionUseCase,
    observeTarget: ObserveNutritionTargetUseCase,
    private val observeWater: ObserveWaterUseCase,
    observeWaterGoal: ObserveWaterGoalUseCase,
    observeHistory: ObserveWorkoutHistoryUseCase,
    private val observeScheduled: ObserveScheduledWorkoutsUseCase,
    private val deleteEntry: DeleteMealEntryUseCase
) : ViewModel() {
    /** null = follow today (rolls over at midnight); otherwise the epoch day the user navigated to. */
    private val pinnedDay = MutableStateFlow(
        handle.get<Long>(Routes.ARG_DATE)?.takeIf { it != Routes.NO_DATE }
    )
    private val today = NutritionDates.todayTicker()

    private val selectedDay = combine(pinnedDay, today) { pinned, now -> pinned ?: now }

    private val target = observeTarget().catch { emit(null) }
    private val waterGoal = observeWaterGoal().catch { emit(null) }
    private val history = observeHistory().catch { emit(emptyList()) }

    val state: StateFlow<DietUiState> = selectedDay.flatMapLatest { d ->
        val meals = observeDay(d).catch { emit(NutritionReports.day(d, emptyList())) }
        val water = observeWater(d, d).catch { emit(emptyList()) }
        val scheduled = observeScheduled(d, d).catch { emit(emptyList()) }
        val zone = ZoneId.systemDefault()
        combine(meals, target, water, waterGoal) { day, t, w, goal ->
            DietUiState(
                isLoading = false, epochDay = d, isToday = d == NutritionDates.today(), target = t, day = day,
                waterMl = w.sumOf { it.amountMl }, waterGoalMl = goal
            )
        }.combine(history) { base, sessions ->
            base.copy(
                completedWorkouts = sessions
                    .filter { NutritionDates.epochDayOf(it.startedAt, zone) == d }
                    .map { DayWorkout(it.name, (it.durationSec + 30) / 60) }
            )
        }.combine(scheduled) { base, planned ->
            base.copy(plannedWorkout = planned.firstOrNull { !it.isCompleted }?.title)
        }
    }
        .catch { emit(DietUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DietUiState())

    fun previousDay() {
        pinnedDay.value = (pinnedDay.value ?: NutritionDates.today()) - 1
    }

    fun nextDay() {
        val next = (pinnedDay.value ?: return) + 1
        pinnedDay.value = if (next >= NutritionDates.today()) null else next
    }

    fun goToToday() {
        pinnedDay.value = null
    }

    fun deleteMealEntry(id: Long) {
        viewModelScope.launch { runCatching { deleteEntry(id) } }
    }
}

private const val NO_VALUE = "\u2014"

private fun fraction(value: Float, target: Int?): Float =
    if (target != null && target > 0) value / target else 0f

/**
 * Nutrition dashboard for one day. The Diet tab shows today (with previous/next day buttons); the same screen is
 * reused with [onBack] for a specific day opened from the history report.
 */
@Composable
fun DietScreen(
    onAddFood: (mealKey: String?, epochDay: Long) -> Unit,
    onEditEntry: (entry: MealEntry, epochDay: Long) -> Unit,
    onOpenWater: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTargets: () -> Unit,
    onBack: (() -> Unit)? = null,
    vm: DietViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<MealEntry?>(null) }

    if (state.isLoading) {
        LoadingState()
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            GymTopBar(stringResource(R.string.nav_diet), onBack = onBack)
            Text(
                stringResource(R.string.diet_subtitle), style = MaterialTheme.typography.bodyMedium,
                color = GymColors.TextSecondary, modifier = Modifier.padding(horizontal = 24.dp)
            )
        }

        DateNavigator(state, onPrevious = vm::previousDay, onNext = vm::nextDay, onToday = vm::goToToday)

        CalorieCard(state, onOpenTargets)
        MacroSection(state)

        WorkoutCard(state)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.diet_meals))
            MealType.values().forEach { meal ->
                MealCard(
                    meal = meal,
                    entries = state.day.entries.filter { it.mealType == meal.key },
                    total = state.day.byMeal[meal.key],
                    onAdd = { onAddFood(meal.key, state.epochDay) },
                    onEdit = { onEditEntry(it, state.epochDay) },
                    onDelete = { pendingDelete = it }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.diet_water))
            val goal = state.waterGoalMl
            ProgressCard(
                title = stringResource(R.string.diet_water),
                valueText = if (goal != null) stringResource(R.string.value_of_target_ml, state.waterMl.toString(), goal.toString())
                else stringResource(R.string.unit_value_ml, state.waterMl.toString()),
                progress = fraction(state.waterMl.toFloat(), goal),
                accent = Color(0xFF4FC3F7),
                supportingText = if (state.waterMl == 0) stringResource(R.string.diet_water_empty) else null
            )
            SecondaryButton(stringResource(R.string.water_open_tracker), onClick = onOpenWater, leadingIcon = Icons.Filled.WaterDrop)
        }

        PrimaryButton(stringResource(R.string.qa_add_food), onClick = { onAddFood(null, state.epochDay) }, leadingIcon = Icons.Filled.Add)

        // Offline food library (roti, daal, biryani ... with English + Urdu names): opens the same food search used to add a meal.
        GymSurfaceCard(onClick = { onAddFood(null, state.epochDay) }, borderColor = GymColors.Success.copy(alpha = 0.4f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconBadge(Icons.Filled.Restaurant, GymColors.Success, badgeSize = 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.diet_library_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.diet_library_body), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GymColors.TextSecondary)
            }
        }

        GymSurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            SettingsRow(Icons.Filled.History, stringResource(R.string.nutrition_history_title), onClick = onOpenHistory)
            HorizontalDivider(color = GymColors.Border)
            SettingsRow(Icons.Filled.Tune, stringResource(R.string.nutrition_targets_title), onClick = onOpenTargets)
        }
        Text(
            stringResource(R.string.nutrition_estimate_disclaimer), style = MaterialTheme.typography.bodySmall,
            color = GymColors.TextSecondary, modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
    }

    pendingDelete?.let { entry ->
        ConfirmationDialog(
            title = stringResource(R.string.meal_delete_title),
            message = stringResource(R.string.meal_delete_message, entry.displayName(isUrdu())),
            confirmText = stringResource(R.string.action_delete),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = { vm.deleteMealEntry(entry.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun DateNavigator(state: DietUiState, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val date = LocalDate.ofEpochDay(state.epochDay)
    val text = if (state.isToday) stringResource(R.string.date_today)
    else date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    GymSurfaceCard(contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.date_previous))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = onNext, enabled = !state.isToday) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.date_next))
            }
        }
        if (!state.isToday) {
            SecondaryButton(stringResource(R.string.date_back_to_today), onClick = onToday, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun CalorieCard(state: DietUiState, onOpenTargets: () -> Unit) {
    val consumed = state.day.total.kcal
    val target = state.target
    GymSurfaceCard(borderColor = GymColors.Orange.copy(alpha = 0.45f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ProgressRing(
                progress = fraction(consumed, target?.calories), diameter = 120.dp,
                colors = listOf(GymColors.Orange, Color(0xFFFFB07A))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatKcal(consumed), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.unit_kcal), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.diet_calories), style = MaterialTheme.typography.titleMedium)
                if (target != null) {
                    StatLine(stringResource(R.string.diet_daily_target), stringResource(R.string.unit_value_kcal, target.calories.toString()))
                    StatLine(stringResource(R.string.diet_consumed), stringResource(R.string.unit_value_kcal, formatKcal(consumed)))
                    val remaining = NutritionReports.remainingKcal(consumed, target.calories)
                    if (remaining >= 0) StatLine(stringResource(R.string.diet_remaining), stringResource(R.string.unit_value_kcal, remaining.toString()), GymColors.Success)
                    else StatLine(stringResource(R.string.diet_over_by), stringResource(R.string.unit_value_kcal, (-remaining).toString()), GymColors.Error)
                } else {
                    StatLine(stringResource(R.string.diet_consumed), stringResource(R.string.unit_value_kcal, formatKcal(consumed)))
                }
            }
        }
        if (target == null) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.diet_no_target_body), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.diet_set_target), onClick = onOpenTargets, leadingIcon = Icons.Filled.Tune)
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.diet_target_estimate_note), style = MaterialTheme.typography.bodySmall,
                color = GymColors.TextSecondary
            )
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: Color = GymColors.TextPrimary) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f, fill = false))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun MacroSection(state: DietUiState) {
    val total = state.day.total
    val t = state.target
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.diet_macros))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MacroTile(R.string.macro_protein, total.protein, t?.proteinG, GymColors.Purple, Modifier.weight(1f))
            MacroTile(R.string.macro_carbs, total.carbs, t?.carbsG, GymColors.Orange, Modifier.weight(1f))
            MacroTile(R.string.macro_fat, total.fat, t?.fatG, GymColors.Success, Modifier.weight(1f))
        }
        val fiber = total.fiber
        ProgressCard(
            title = stringResource(R.string.macro_fiber),
            valueText = when {
                fiber == null -> NO_VALUE
                t != null -> stringResource(R.string.macro_progress, formatGrams(fiber), t.fiberG.toString())
                else -> stringResource(R.string.unit_value_g, formatGrams(fiber))
            },
            progress = fraction(fiber ?: 0f, t?.fiberG),
            accent = Color(0xFF8BC34A),
            supportingText = if (fiber == null) stringResource(R.string.macro_fiber_no_data) else null
        )
    }
}

@Composable
private fun MacroTile(@StringRes title: Int, value: Float, target: Int?, accent: Color, modifier: Modifier) {
    val progress = fraction(value, target)
    GymSurfaceCard(modifier, borderColor = accent.copy(alpha = 0.35f), contentPadding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProgressRing(progress = progress, diameter = 76.dp, strokeWidth = 8.dp, colors = listOf(accent, accent.copy(alpha = 0.6f))) {
                Text(
                    if (target != null) "${(progress * 100).toInt()}%" else NO_VALUE,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold
                )
            }
            Text(stringResource(title), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(
                if (target != null) stringResource(R.string.macro_progress, formatGrams(value), target.toString())
                else stringResource(R.string.unit_value_g, formatGrams(value)),
                style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, textAlign = TextAlign.Center, maxLines = 2
            )
        }
    }
}

@Composable
private fun MacroCard(@StringRes title: Int, value: Float, target: Int?, accent: Color) {
    ProgressCard(
        title = stringResource(title),
        valueText = if (target != null) stringResource(R.string.macro_progress, formatGrams(value), target.toString())
        else stringResource(R.string.unit_value_g, formatGrams(value)),
        progress = fraction(value, target),
        accent = accent
    )
}

/** Workout info from Agent 3's data. Duration only; exercise calories are NOT estimated or added to the food budget. */
@Composable
private fun WorkoutCard(state: DietUiState) {
    if (state.completedWorkouts.isEmpty() && state.plannedWorkout == null) return
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.FitnessCenter, GymColors.Purple)
            Text(stringResource(R.string.diet_workout_today), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        state.completedWorkouts.forEach {
            Text(
                stringResource(R.string.diet_workout_done, it.name, it.durationMin),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        state.plannedWorkout?.let {
            Text(stringResource(R.string.diet_workout_planned, it), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.diet_workout_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun MealCard(
    meal: MealType,
    entries: List<MealEntry>,
    total: Nutrients?,
    onAdd: () -> Unit,
    onEdit: (MealEntry) -> Unit,
    onDelete: (MealEntry) -> Unit
) {
    val label = stringResource(meal.labelRes)
    GymSurfaceCard(borderColor = GymColors.Orange.copy(alpha = 0.25f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(meal.icon, GymColors.Orange)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (total != null) stringResource(
                        R.string.meal_total_line, formatKcal(total.kcal), formatGrams(total.protein), formatGrams(total.carbs), formatGrams(total.fat)
                    ) else stringResource(R.string.meal_empty),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.meal_add_cd, label), tint = GymColors.Orange)
            }
        }
        entries.forEach { entry ->
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = GymColors.Border)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.displayName(isUrdu()), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(
                            R.string.entry_line, formatQuantity(entry.quantity), stringResource(entry.unit.labelRes()), formatKcal(entry.nutrients.kcal)
                        ),
                        style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                    )
                }
                IconButton(onClick = { onEdit(entry) }) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = GymColors.TextSecondary)
                }
                IconButton(onClick = { onDelete(entry) }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = GymColors.TextSecondary)
                }
            }
        }
    }
}
