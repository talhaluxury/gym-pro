package com.gympro.app.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.logic.OverloadSuggestion
import com.gympro.app.domain.logic.SessionPerformance
import com.gympro.app.domain.model.*
import com.gympro.app.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PreviousUi(val exerciseId: Long, val sessions: List<SessionPerformance>, val suggestion: OverloadSuggestion?)

data class ActiveUiState(
    val loading: Boolean = true,
    val session: ActiveSession? = null,
    val now: Long = 0L,
    val currentIndex: Int = 0,
    val previous: PreviousUi? = null,
    val autoRest: Boolean = true,
    val draftVersion: Int = 0,
    val suggestionDismissed: Boolean = false
) {
    val current: SessionExercise? get() = session?.exercises?.getOrNull(currentIndex)
}

sealed interface ActiveEvent {
    data class RestFinished(val alert: Boolean) : ActiveEvent
    object SetInvalid : ActiveEvent
    data class Finished(val sessionId: Long) : ActiveEvent
    object NothingLogged : ActiveEvent
    object Cancelled : ActiveEvent
    object Error : ActiveEvent
}

private data class PreviousKey(val sessionId: Long, val exercise: Exercise, val sets: Int, val targetReps: Int)
private data class Extras(val previous: PreviousUi?, val autoRest: Boolean, val draftVersion: Int, val dismissed: Set<Long>)

@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    private val observeActive: ObserveActiveWorkoutUseCase,
    private val selectExercise: SelectExerciseUseCase,
    private val skipExercise: SkipExerciseUseCase,
    private val recordSet: RecordSetUseCase,
    private val restTimer: RestTimerUseCase,
    private val pauseWorkout: PauseWorkoutUseCase,
    private val resumeWorkout: ResumeWorkoutUseCase,
    private val finishWorkout: FinishWorkoutUseCase,
    private val cancelWorkout: CancelWorkoutUseCase,
    private val getPrevious: GetPreviousPerformanceUseCase
) : ViewModel() {

    private val autoRest = MutableStateFlow(true)
    private val draftVersion = MutableStateFlow(0)
    private val previous = MutableStateFlow<PreviousUi?>(null)
    private val dismissed = MutableStateFlow<Set<Long>>(emptySet())
    private var handledRestEnd: Long? = null

    private val _events = Channel<ActiveEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val session = observeActive().catch { emit(null) }
    private val ticker = flow { while (true) { emit(System.currentTimeMillis()); delay(1_000) } }
    private val extras = combine(previous, autoRest, draftVersion, dismissed) { p, a, d, s -> Extras(p, a, d, s) }

    /** The ticker only runs while the screen is visible; all state itself lives in Room, so nothing is lost when it stops. */
    val state: StateFlow<ActiveUiState> = combine(session, ticker, extras) { s, now, x ->
        val index = s?.let { ss -> ss.exercises.indexOfFirst { it.order == ss.currentExerciseOrder }.takeIf { it >= 0 } } ?: 0
        ActiveUiState(
            loading = false, session = s, now = now, currentIndex = index,
            previous = x.previous, autoRest = x.autoRest, draftVersion = x.draftVersion,
            suggestionDismissed = s?.exercises?.getOrNull(index)?.exercise?.id in x.dismissed
        )
    }.onEach { detectRestEnd(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActiveUiState())

    init {
        // previous performance + optional overload suggestion for the exercise on screen
        viewModelScope.launch {
            session.map { s ->
                val sess = s ?: return@map null
                val cur = sess.exercises.firstOrNull { it.order == sess.currentExerciseOrder } ?: sess.exercises.firstOrNull() ?: return@map null
                PreviousKey(sess.id, cur.exercise, cur.sets.size, cur.sets.firstOrNull()?.targetReps ?: 0)
            }.distinctUntilChanged().collectLatest { key ->
                previous.value = null
                if (key != null) {
                    previous.value = runCatching {
                        val p = getPrevious(key.exercise, key.sessionId, key.sets, key.targetReps)
                        PreviousUi(key.exercise.id, p.sessions, p.suggestion)
                    }.getOrNull()
                }
            }
        }
    }

    private fun detectRestEnd(s: ActiveUiState) {
        val sess = s.session ?: return
        val end = sess.rest.endsAt ?: return
        if (s.now >= end && handledRestEnd != end) {
            handledRestEnd = end
            viewModelScope.launch {
                restTimer.clear(sess.id)
                // Only alert if it just ended; after a long time in the background a late buzz would be confusing.
                _events.send(ActiveEvent.RestFinished(alert = s.now - end < 5_000))
            }
        }
    }

    private fun now() = System.currentTimeMillis()
    private fun sessionId() = state.value.session?.id

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: Exception) { _events.send(ActiveEvent.Error) }
    }

    // ---- navigation between exercises ----
    fun selectIndex(index: Int) = launchSafely {
        val s = state.value.session ?: return@launchSafely
        val target = s.exercises.getOrNull(index) ?: return@launchSafely
        selectExercise(s.id, target.order)
    }
    fun next() = selectIndex(state.value.currentIndex + 1)
    fun prev() = selectIndex(state.value.currentIndex - 1)

    // ---- sets ----
    fun saveDraft(setId: Long, reps: Int?, weightKg: Float?, durationSec: Int?) = launchSafely {
        recordSet.saveDraft(setId, reps, weightKg, durationSec)
    }

    fun completeSet(set: SessionSet, reps: Int?, weightKg: Float?, durationSec: Int?) = launchSafely {
        val ok = recordSet.complete(set.id, reps, weightKg, durationSec, now())
        if (!ok) { _events.send(ActiveEvent.SetInvalid); return@launchSafely }
        val s = state.value
        val sess = s.session ?: return@launchSafely
        val allOthersDone = sess.exercises.flatMap { it.sets }.filter { it.id != set.id }.all { it.isCompleted || it.isSkipped }
        if (s.autoRest && !allOthersDone && set.restSeconds > 0) restTimer.start(sess.id, set.restSeconds, now())
    }

    fun undoSet(setId: Long) = launchSafely { recordSet.undo(setId) }
    fun addSet(order: Int) = launchSafely { sessionId()?.let { recordSet.add(it, order) } }
    fun removeSet(setId: Long) = launchSafely { recordSet.remove(setId) }

    fun toggleSkip(exercise: SessionExercise) = launchSafely {
        val id = sessionId() ?: return@launchSafely
        val skip = !exercise.isSkipped
        skipExercise(id, exercise.order, skip)
        if (skip) {
            val s = state.value
            val idx = s.currentIndex
            if (idx < (s.session?.exercises?.lastIndex ?: 0)) selectIndex(idx + 1)
        }
    }

    // ---- suggestion ----
    fun applySuggestion(exercise: SessionExercise, weightKg: Float) = launchSafely {
        exercise.sets.filter { !it.isCompleted }.forEach { recordSet.saveDraft(it.id, it.reps, weightKg, it.durationSec) }
        draftVersion.update { it + 1 }
        dismissed.update { it + exercise.exercise.id }
    }
    fun dismissSuggestion(exerciseId: Long) = dismissed.update { it + exerciseId }

    // ---- session ----
    fun togglePause() = launchSafely {
        val s = state.value.session ?: return@launchSafely
        if (s.isPaused) resumeWorkout(s.id, now()) else pauseWorkout(s.id, now())
    }

    fun finish() = launchSafely {
        val id = sessionId() ?: return@launchSafely
        when (val r = finishWorkout(id, now())) {
            is FinishResult.Finished -> _events.send(ActiveEvent.Finished(r.sessionId))
            FinishResult.NothingLogged -> _events.send(ActiveEvent.NothingLogged)
            FinishResult.NoActiveSession -> _events.send(ActiveEvent.Cancelled)
        }
    }

    fun cancel() = launchSafely {
        val id = sessionId() ?: return@launchSafely
        cancelWorkout(id, now())
        _events.send(ActiveEvent.Cancelled)
    }

    fun setAutoRest(enabled: Boolean) { autoRest.value = enabled }

    // ---- rest timer ----
    fun restSelect(seconds: Int) = launchSafely { sessionId()?.let { restTimer.setDuration(it, seconds) } }
    fun restStart() = launchSafely {
        val s = state.value.session ?: return@launchSafely
        restTimer.start(s.id, s.rest.durationSec, now())
    }
    fun restPause() = launchSafely { sessionId()?.let { restTimer.pause(it, now()) } }
    fun restResume() = launchSafely { sessionId()?.let { restTimer.resume(it, now()) } }
    fun restReset() = launchSafely { sessionId()?.let { restTimer.reset(it) } }
}
