package com.gympro.app.presentation.screens.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.model.AddVideoResult
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.domain.usecase.ObserveExerciseVideosUseCase
import com.gympro.app.domain.usecase.RemoveUserVideoUseCase
import com.gympro.app.domain.usecase.SaveUserVideoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Videos attached to one exercise + attaching / removing a link the user is entitled to use. */
@HiltViewModel
class VideoLinkViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    private val observeVideos: ObserveExerciseVideosUseCase,
    private val saveVideo: SaveUserVideoUseCase,
    private val removeVideo: RemoveUserVideoUseCase
) : ViewModel() {
    private val query = MutableStateFlow("")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val exerciseMatches: StateFlow<List<Exercise>> = query
        .flatMapLatest { q -> workouts.observeExercises(null, q.trim()) }
        .map { it.take(8) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun search(q: String) { query.value = q }
    fun videosFor(exerciseId: Long): Flow<List<VideoItem>> = observeVideos(exerciseId)

    fun save(exerciseId: Long, url: String, title: String, onResult: (AddVideoResult) -> Unit) {
        viewModelScope.launch { onResult(saveVideo(exerciseId, url, title.ifBlank { null }, null)) }
    }

    fun remove(mediaId: Long) { viewModelScope.launch { removeVideo(mediaId) } }
}
