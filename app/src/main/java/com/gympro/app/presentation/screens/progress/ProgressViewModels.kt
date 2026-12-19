package com.gympro.app.presentation.screens.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.logic.ChartBuilder
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.TimelineBuilder
import com.gympro.app.domain.logic.TrainingStatsCalculator
import com.gympro.app.domain.logic.WeightStatsCalculator
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.ChartPoint
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.ChartSeries
import com.gympro.app.domain.model.DailyNutritionPoint
import com.gympro.app.domain.model.GoalDraft
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.TimelineCategory
import com.gympro.app.domain.model.TimelineEvent
import com.gympro.app.domain.model.UnitPreferences
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightStats
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.repository.NutritionRepository
import com.gympro.app.domain.repository.ProgressRepository
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.GoalsData
import com.gympro.app.domain.usecase.ObserveGoalsUseCase
import com.gympro.app.domain.usecase.ObserveProgressOverviewUseCase
import com.gympro.app.domain.usecase.ObserveTimelineUseCase
import com.gympro.app.domain.usecase.ObserveUserProfileUseCase
import com.gympro.app.domain.usecase.ProgressOverview
import com.gympro.app.domain.usecase.SaveGoalUseCase
import com.gympro.app.domain.usecase.SaveMeasurementUseCase
import com.gympro.app.domain.usecase.SaveWeightUseCase
import com.gympro.app.domain.usecase.SetTargetWeightUseCase
import com.gympro.app.domain.usecase.SyncMilestonesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------------------------------
// Dashboard
// ---------------------------------------------------------------------------------------------------------------------

@HiltViewModel
class ProgressDashboardViewModel @Inject constructor(
    observeOverview: ObserveProgressOverviewUseCase,
    syncMilestones: SyncMilestonesUseCase
) : ViewModel() {
    /** null = still loading. */
    val overview: StateFlow<ProgressOverview?> = observeOverview()
        .catch { }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { runCatching { syncMilestones() } }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Weight tracker
// ---------------------------------------------------------------------------------------------------------------------

data class WeightUiState(
    val loaded: Boolean = false,
    val units: UnitPreferences = UnitPreferences(),
    /** Newest first. */
    val entries: List<WeightEntry> = emptyList(),
    val stats: WeightStats = WeightStats(null, null, null, 0),
    val targetKg: Float? = null,
    val profileWeightKg: Float? = null,
    val range: ChartRange = ChartRange.D90,
    val chartPoints: List<ChartPoint> = emptyList(),
    val today: Long = 0L
)

@HiltViewModel
class WeightTrackerViewModel @Inject constructor(
    private val progress: ProgressRepository,
    profile: ObserveUserProfileUseCase,
    private val saveWeightUseCase: SaveWeightUseCase,
    private val setTarget: SetTargetWeightUseCase
) : ViewModel() {
    private val range = MutableStateFlow(ChartRange.D90)

    val state: StateFlow<WeightUiState> = combine(
        combine(progress.units, progress.observeWeights(), progress.observeTargetWeight()) { u, w, t -> Triple(u, w, t) },
        profile(),
        range
    ) { (units, weights, target), p, r ->
        val today = NutritionDates.today()
        WeightUiState(
            loaded = true, units = units, entries = weights, stats = WeightStatsCalculator.compute(weights),
            targetKg = target, profileWeightKg = p?.weightKg, range = r,
            chartPoints = ChartBuilder.weightPoints(weights, r, today), today = today
        )
    }
        .catch { emit(WeightUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightUiState())

    fun selectRange(r: ChartRange) { range.value = r }
    fun setUnit(unit: WeightUnit) { viewModelScope.launch { progress.setWeightUnit(unit) } }

    fun save(id: Long, text: String, unit: WeightUnit, epochDay: Long, note: String?, onResult: (SaveWeightUseCase.Result) -> Unit) {
        viewModelScope.launch { onResult(saveWeightUseCase(id, text, unit, epochDay, note)) }
    }

    fun delete(id: Long) { viewModelScope.launch { progress.deleteWeight(id) } }

    fun saveTarget(text: String, unit: WeightUnit, onResult: (SetTargetWeightUseCase.Result) -> Unit) {
        viewModelScope.launch { onResult(setTarget(text, unit)) }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Measurements
// ---------------------------------------------------------------------------------------------------------------------

data class MeasurementsUiState(
    val loaded: Boolean = false,
    val units: UnitPreferences = UnitPreferences(),
    /** Newest first. */
    val entries: List<BodyMeasurement> = emptyList()
)

@HiltViewModel
class MeasurementsViewModel @Inject constructor(private val progress: ProgressRepository) : ViewModel() {
    val state: StateFlow<MeasurementsUiState> = combine(progress.units, progress.observeMeasurements()) { u, m ->
        MeasurementsUiState(true, u, m)
    }
        .catch { emit(MeasurementsUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeasurementsUiState())

    fun setUnit(unit: LengthUnit) { viewModelScope.launch { progress.setLengthUnit(unit) } }
    fun delete(id: Long) { viewModelScope.launch { progress.deleteMeasurement(id) } }
}

data class MeasurementEditorState(
    val loaded: Boolean = false,
    val notFound: Boolean = false,
    val units: UnitPreferences = UnitPreferences(),
    val existing: BodyMeasurement? = null
)

@HiltViewModel
class MeasurementEditorViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val progress: ProgressRepository,
    private val saveUseCase: SaveMeasurementUseCase
) : ViewModel() {
    val measurementId: Long = handle.get<Long>(com.gympro.app.presentation.navigation.Routes.ARG_MEASUREMENT_ID) ?: 0L

    private val _state = MutableStateFlow(MeasurementEditorState())
    val state: StateFlow<MeasurementEditorState> = _state

    init {
        viewModelScope.launch {
            val units = runCatching { progress.units.first() }.getOrDefault(UnitPreferences())
            val existing = if (measurementId != 0L) progress.getMeasurement(measurementId) else null
            _state.value = MeasurementEditorState(true, measurementId != 0L && existing == null, units, existing)
        }
    }

    fun setUnit(unit: LengthUnit) { viewModelScope.launch { progress.setLengthUnit(unit) } }

    fun save(
        epochDay: Long,
        inputs: Map<com.gympro.app.domain.model.MeasurementField, String>,
        unit: LengthUnit,
        note: String?,
        onResult: (SaveMeasurementUseCase.Result) -> Unit
    ) {
        viewModelScope.launch { onResult(saveUseCase(measurementId, epochDay, inputs, unit, note)) }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Charts
// ---------------------------------------------------------------------------------------------------------------------

enum class ChartTab { WEIGHT, MEASUREMENTS, NUTRITION, WORKOUT }
enum class NutritionMetric { CALORIES, PROTEIN }

data class ChartsUiState(
    val loaded: Boolean = false,
    val tab: ChartTab = ChartTab.WEIGHT,
    val range: ChartRange = ChartRange.D30,
    val nutritionRange: ChartRange = ChartRange.D30,
    val group: MeasurementChartGroup = MeasurementChartGroup.WAIST,
    val metric: NutritionMetric = NutritionMetric.CALORIES,
    val units: UnitPreferences = UnitPreferences(),
    val today: Long = 0L,
    val weightPoints: List<ChartPoint> = emptyList(),
    val measurementSeries: List<ChartSeries> = emptyList(),
    val nutritionDays: List<DailyNutritionPoint> = emptyList(),
    val calorieTarget: Int? = null,
    val proteinTarget: Int? = null,
    /** Sessions per week, oldest first; the last element is the current week. */
    val weeklySessions: List<Int> = emptyList(),
    val weekStarts: List<Long> = emptyList(),
    val sessionsInRange: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressChartsViewModel @Inject constructor(
    private val progress: ProgressRepository,
    private val workouts: WorkoutRepository,
    private val nutrition: NutritionRepository
) : ViewModel() {
    private data class Selection(
        val tab: ChartTab = ChartTab.WEIGHT,
        val range: ChartRange = ChartRange.D30,
        val nutritionRange: ChartRange = ChartRange.D30,
        val group: MeasurementChartGroup = MeasurementChartGroup.WAIST,
        val metric: NutritionMetric = NutritionMetric.CALORIES
    )

    private val selection = MutableStateFlow(Selection())

    val state: StateFlow<ChartsUiState> = selection.flatMapLatest { s ->
        val today = NutritionDates.today()
        val nutritionFrom = today - (s.nutritionRange.days ?: 30) + 1
        val meals = if (s.tab == ChartTab.NUTRITION) nutrition.observeMealEntries(nutritionFrom, today) else flowOf(emptyList())
        val body = combine(progress.units, progress.observeWeights(), progress.observeMeasurements()) { u, w, m -> Triple(u, w, m) }
        val other = combine(workouts.observeHistory(), meals, nutrition.observeTarget()) { h, mealList, t -> Triple(h, mealList, t) }
        combine(body, other) { (units, weights, measurements), (history, mealList, target) ->
            val now = System.currentTimeMillis()
            val zone = java.time.ZoneId.systemDefault()
            val weeks = when (s.range) {
                ChartRange.D7, ChartRange.D30 -> 5
                ChartRange.D90 -> 13
                ChartRange.D180 -> 26
                ChartRange.Y1 -> 52
                ChartRange.ALL -> {
                    val first = history.minOfOrNull { it.endedAt }
                    if (first == null) 8 else (((now - first) / (7L * 86_400_000L)).toInt() + 1).coerceIn(8, 104)
                }
            }
            val stats = TrainingStatsCalculator.compute(history.map { it.endedAt }, null, zone, now, weeks)
            ChartsUiState(
                loaded = true, tab = s.tab, range = s.range, nutritionRange = s.nutritionRange, group = s.group, metric = s.metric,
                units = units, today = today,
                weightPoints = ChartBuilder.weightPoints(weights, s.range, today),
                measurementSeries = ChartBuilder.measurementSeries(measurements, s.group, s.range, today),
                nutritionDays = if (s.tab == ChartTab.NUTRITION) ChartBuilder.nutritionDaily(mealList, nutritionFrom, today, zone) else emptyList(),
                calorieTarget = target?.calories, proteinTarget = target?.proteinG,
                weeklySessions = stats.weeks.map { it.sessions },
                weekStarts = stats.weeks.map { it.weekStart.toEpochDay() },
                sessionsInRange = stats.weeks.sumOf { it.sessions }
            )
        }
    }
        .catch { emit(ChartsUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartsUiState())

    fun selectTab(t: ChartTab) = selection.update { it.copy(tab = t) }
    fun selectRange(r: ChartRange) = selection.update { it.copy(range = r) }
    fun selectNutritionRange(r: ChartRange) = selection.update { it.copy(nutritionRange = r) }
    fun selectGroup(g: MeasurementChartGroup) = selection.update { it.copy(group = g) }
    fun selectMetric(m: NutritionMetric) = selection.update { it.copy(metric = m) }
}

// ---------------------------------------------------------------------------------------------------------------------
// Timeline
// ---------------------------------------------------------------------------------------------------------------------

data class TimelineUiState(
    val loaded: Boolean = false,
    val units: UnitPreferences = UnitPreferences(),
    val events: List<TimelineEvent> = emptyList(),
    val categories: Set<TimelineCategory> = emptySet()
)

@HiltViewModel
class ProgressTimelineViewModel @Inject constructor(
    progress: ProgressRepository,
    observeTimeline: ObserveTimelineUseCase,
    syncMilestones: SyncMilestonesUseCase
) : ViewModel() {
    private val categories = MutableStateFlow<Set<TimelineCategory>>(emptySet())

    val state: StateFlow<TimelineUiState> = combine(progress.units, observeTimeline(), categories) { u, events, c ->
        TimelineUiState(true, u, TimelineBuilder.filter(events, c), c)
    }
        .catch { emit(TimelineUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState())

    init {
        viewModelScope.launch { runCatching { syncMilestones() } }
    }

    fun toggle(category: TimelineCategory) = categories.update { if (category in it) it - category else it + category }
    fun clear() { categories.value = emptySet() }
}

// ---------------------------------------------------------------------------------------------------------------------
// Goals
// ---------------------------------------------------------------------------------------------------------------------

@HiltViewModel
class GoalsViewModel @Inject constructor(
    observeGoals: ObserveGoalsUseCase,
    private val progress: ProgressRepository,
    private val saveGoalUseCase: SaveGoalUseCase,
    syncMilestones: SyncMilestonesUseCase
) : ViewModel() {
    /** null = loading. */
    val state: StateFlow<GoalsData?> = observeGoals()
        .catch { }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { runCatching { syncMilestones() } }
    }

    fun save(draft: GoalDraft, onResult: (SaveGoalUseCase.Result) -> Unit) {
        viewModelScope.launch { onResult(saveGoalUseCase(draft)) }
    }

    fun setCompleted(id: Long, completed: Boolean) { viewModelScope.launch { progress.setGoalCompleted(id, completed) } }
    fun delete(id: Long) { viewModelScope.launch { progress.deleteGoal(id) } }
}
