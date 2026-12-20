package com.gympro.app.presentation.screens.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.logic.BodyMuscle
import com.gympro.app.domain.logic.BodySide
import com.gympro.app.domain.logic.MuscleExerciseHit
import com.gympro.app.domain.logic.MuscleExercises
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.ObserveExerciseIdsWithVideoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class MuscleMapState(
    val loaded: Boolean = false,
    val side: BodySide = BodySide.FRONT,
    val selected: BodyMuscle? = null,
    /** difficulty key -> exercises, only for [selected]. */
    val results: Map<String, List<MuscleExerciseHit>> = emptyMap(),
    val withVideo: Set<Long> = emptySet()
) { val total: Int get() = results.values.sumOf { it.size } }

@HiltViewModel
class MuscleMapViewModel @Inject constructor(
    workouts: WorkoutRepository,
    observeVideoIds: ObserveExerciseIdsWithVideoUseCase
) : ViewModel() {
    private val side = MutableStateFlow(BodySide.FRONT)
    private val selected = MutableStateFlow<BodyMuscle?>(null)

    val state: StateFlow<MuscleMapState> = combine(
        side, selected, workouts.observeExercises(null, ""), observeVideoIds()
    ) { side, selected, exercises, videoIds ->
        MuscleMapState(
            loaded = true, side = side, selected = selected, withVideo = videoIds,
            results = selected?.let { MuscleExercises.forMuscle(it, exercises) }.orEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MuscleMapState())

    fun setSide(value: BodySide) {
        side.value = value
        // A selected muscle that is not visible from the new side is cleared, so the diagram never highlights nothing.
        if (selected.value?.isOn(value) == false) selected.value = null
    }

    /** Selecting a muscle switches to a side it can be seen from; tapping it again clears the selection. */
    fun select(muscle: BodyMuscle) {
        if (selected.value == muscle) { selected.value = null; return }
        selected.value = muscle
        if (!muscle.isOn(side.value)) side.value = if (muscle.onFront) BodySide.FRONT else BodySide.BACK
    }
}
