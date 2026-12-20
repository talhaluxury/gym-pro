package com.gympro.app.presentation.screens.coach

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.data.repository.CoachPreferences
import com.gympro.app.domain.logic.CoachLanguage
import com.gympro.app.domain.logic.CoachProgress
import com.gympro.app.domain.logic.CoachProgressCalculator
import com.gympro.app.domain.logic.CompletionMessage
import com.gympro.app.domain.logic.CompletionTone
import com.gympro.app.domain.logic.EquipmentKind
import com.gympro.app.domain.logic.ExerciseReplacementEngine
import com.gympro.app.domain.logic.NewRecord
import com.gympro.app.domain.logic.PersonalRecordDetector
import com.gympro.app.domain.logic.ReplacementOptions
import com.gympro.app.domain.logic.WorkoutEstimator
import com.gympro.app.domain.model.ActiveSession
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.SessionDetail
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.ObserveActiveWorkoutUseCase
import com.gympro.app.domain.usecase.ObserveExerciseVideosUseCase
import com.gympro.app.domain.usecase.ObservePlanUseCase
import com.gympro.app.domain.usecase.ObserveScheduledWorkoutsUseCase
import com.gympro.app.domain.usecase.ObserveSessionDetailUseCase
import com.gympro.app.domain.usecase.ReplaceSessionExerciseUseCase
import com.gympro.app.domain.usecase.StartWorkoutUseCase
import com.gympro.app.presentation.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

// ------------------------------------------------------------------ dashboard

data class TodayWorkout(
    val scheduledId: Long?,
    val planId: Long,
    val dayIndex: Int,
    val title: String,
    val exercises: List<Exercise>,
    val estimatedMinutes: Int,
    val isCompleted: Boolean
)

data class ActiveSummary(
    val name: String,
    val isPaused: Boolean,
    val elapsedMs: Long,
    val progress: CoachProgress,
    val currentExercise: Exercise?
)

data class CoachDashboardState(
    val loading: Boolean = true,
    val today: TodayWorkout? = null,
    val active: ActiveSummary? = null,
    val beginnerMode: Boolean = false,
    val starting: Boolean = false
)

sealed interface CoachDashboardEvent {
    object Started : CoachDashboardEvent
    object Error : CoachDashboardEvent
}

private data class DashboardInputs(val today: TodayWorkout?, val active: ActiveSession?, val now: Long, val beginner: Boolean, val starting: Boolean)

@HiltViewModel
class CoachDashboardViewModel @Inject constructor(
    observeScheduled: ObserveScheduledWorkoutsUseCase,
    observePlan: ObservePlanUseCase,
    observeActive: ObserveActiveWorkoutUseCase,
    private val startWorkout: StartWorkoutUseCase,
    private val coachPrefs: CoachPreferences
) : ViewModel() {

    private val starting = MutableStateFlow(false)
    private val _events = Channel<CoachDashboardEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val todayEpochDay = LocalDate.now().toEpochDay()

    /** The workout booked for today (the first one not yet done, else the first one), with its exercises from the plan. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val today: Flow<TodayWorkout?> = observeScheduled(todayEpochDay, todayEpochDay).flatMapLatest { list ->
        val pick = list.firstOrNull { !it.isCompleted } ?: list.firstOrNull()
        if (pick == null) flowOf<TodayWorkout?>(null)
        else observePlan(pick.planId).map { plan ->
            val day = plan?.days?.firstOrNull { it.dayIndex == pick.dayIndex && it.isTrainingDay }
            if (plan == null || day == null) null
            else TodayWorkout(
                scheduledId = pick.id, planId = pick.planId, dayIndex = pick.dayIndex,
                title = pick.title.ifBlank { plan.name },
                exercises = day.exercises.map { it.exercise },
                estimatedMinutes = WorkoutEstimator.estimateMinutes(day.exercises),
                isCompleted = pick.isCompleted
            )
        }
    }.catch { emit(null) }

    private val ticker = flow { while (true) { emit(System.currentTimeMillis()); delay(1_000) } }

    val state: StateFlow<CoachDashboardState> = combine(
        today, observeActive().catch { emit(null) }, ticker, coachPrefs.beginnerMode, starting
    ) { t, a, now, beginner, busy -> DashboardInputs(t, a, now, beginner, busy) }
        .map { i ->
            CoachDashboardState(
                loading = false, today = i.today, beginnerMode = i.beginner, starting = i.starting,
                active = i.active?.let { s ->
                    ActiveSummary(
                        name = s.name, isPaused = s.isPaused, elapsedMs = s.elapsedMs(i.now),
                        progress = CoachProgressCalculator.compute(s),
                        currentExercise = s.exercises.firstOrNull { it.order == s.currentExerciseOrder }?.exercise
                    )
                }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachDashboardState())

    fun start() {
        val t = state.value.today ?: return
        if (starting.value || t.isCompleted) return
        viewModelScope.launch {
            starting.value = true
            try {
                startWorkout(t.planId, t.dayIndex, t.scheduledId)
                _events.send(CoachDashboardEvent.Started)
            } catch (e: Exception) {
                _events.send(CoachDashboardEvent.Error)
            } finally {
                starting.value = false
            }
        }
    }

    fun setBeginnerMode(enabled: Boolean) { viewModelScope.launch { coachPrefs.setBeginnerMode(enabled) } }
}

// ------------------------------------------------------------------ guided session extras

data class ReplaceUiState(
    val open: Boolean = false,
    val current: Exercise? = null,
    val options: ReplacementOptions = ReplacementOptions(),
    val candidates: List<Exercise> = emptyList()
)

sealed interface CoachExtraEvent {
    object Replaced : CoachExtraEvent
    object ReplaceFailed : CoachExtraEvent
}

private data class ReplaceTarget(val exercise: Exercise, val order: Int, val excludeIds: Set<Long>)

/** Everything the guided workout needs besides the session itself (which ActiveWorkoutViewModel already owns). */
@HiltViewModel
class CoachExtrasViewModel @Inject constructor(
    private val prefs: CoachPreferences,
    workouts: WorkoutRepository,
    private val observeVideos: ObserveExerciseVideosUseCase,
    private val replaceExercise: ReplaceSessionExerciseUseCase
) : ViewModel() {

    val beginnerMode: StateFlow<Boolean> = prefs.beginnerMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val language: StateFlow<CoachLanguage> = prefs.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachLanguage.ENGLISH)

    fun setBeginnerMode(enabled: Boolean) { viewModelScope.launch { prefs.setBeginnerMode(enabled) } }
    fun setLanguage(language: CoachLanguage) { viewModelScope.launch { prefs.setLanguage(language) } }

    /** null while loading, empty when the exercise has no authorized video. */
    fun videosFor(exerciseId: Long): Flow<List<VideoItem>?> =
        observeVideos(exerciseId).map<List<VideoItem>, List<VideoItem>?> { it }.catch { emit(emptyList()) }

    private val _events = Channel<CoachExtraEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val target = MutableStateFlow<ReplaceTarget?>(null)
    private val options = MutableStateFlow(ReplacementOptions())
    private val library = workouts.observeExercises(null, "").catch { emit(emptyList()) }

    val replace: StateFlow<ReplaceUiState> = combine(target, options, library) { t, o, lib ->
        if (t == null) ReplaceUiState()
        else ReplaceUiState(true, t.exercise, o, ExerciseReplacementEngine.candidates(t.exercise, lib, t.excludeIds, o))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReplaceUiState())

    fun openReplace(current: Exercise, order: Int, excludeIds: Set<Long>) {
        options.value = ReplacementOptions()
        target.value = ReplaceTarget(current, order, excludeIds)
    }

    fun closeReplace() { target.value = null }

    fun toggleEquipment(kind: EquipmentKind) = options.update { o ->
        o.copy(equipment = if (kind in o.equipment) o.equipment - kind else o.equipment + kind)
    }

    fun clearEquipment() = options.update { it.copy(equipment = emptySet()) }
    fun setBeginnerFriendlyOnly(enabled: Boolean) = options.update { it.copy(beginnerFriendlyOnly = enabled) }

    fun confirmReplace(sessionId: Long, newExerciseId: Long) {
        val t = target.value ?: return
        viewModelScope.launch {
            val ok = try { replaceExercise(sessionId, t.order, newExerciseId) } catch (e: Exception) { false }
            if (ok) { target.value = null; _events.send(CoachExtraEvent.Replaced) } else _events.send(CoachExtraEvent.ReplaceFailed)
        }
    }
}

// ------------------------------------------------------------------ completion summary

data class CoachSummaryState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val detail: SessionDetail? = null,
    val records: List<NewRecord> = emptyList(),
    val tone: CompletionTone = CompletionTone.SHORT
)

@HiltViewModel
class CoachSummaryViewModel @Inject constructor(
    handle: SavedStateHandle,
    observeDetail: ObserveSessionDetailUseCase,
    private val workouts: WorkoutRepository
) : ViewModel() {
    private val sessionId: Long = handle.get<Long>(Routes.ARG_SESSION_ID) ?: 0L

    val state: StateFlow<CoachSummaryState> = observeDetail(sessionId)
        .map { detail ->
            if (detail == null) CoachSummaryState(loading = false, missing = true)
            else {
                val history = detail.exercises.associate { it.exercise.id to workouts.previousPerformance(it.exercise.id, sessionId, 50) }
                val records = PersonalRecordDetector.detect(detail.exercises, history)
                CoachSummaryState(
                    loading = false, detail = detail, records = records,
                    tone = CompletionMessage.pick(detail.summary.totalSets, records.isNotEmpty())
                )
            }
        }
        .catch { emit(CoachSummaryState(loading = false, missing = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachSummaryState())
}
