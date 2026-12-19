package com.gympro.app.presentation.screens.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.model.AddPhotoResult
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.UnitPreferences
import com.gympro.app.domain.repository.ProgressRepository
import com.gympro.app.domain.usecase.ObservePhotoComparisonUseCase
import com.gympro.app.domain.usecase.PhotoComparison
import com.gympro.app.presentation.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhotosUiState(val loaded: Boolean = false, val photos: List<ProgressPhoto> = emptyList())

@HiltViewModel
class ProgressPhotosViewModel @Inject constructor(private val progress: ProgressRepository) : ViewModel() {
    val state: StateFlow<PhotosUiState> = progress.observePhotos()
        .map { PhotosUiState(true, it) }
        .catch { emit(PhotosUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotosUiState())

    fun delete(id: Long) { viewModelScope.launch { progress.deletePhoto(id) } }
}

/** Add-photo flow. The picked URI / camera target survive process death (the camera app can cause one). */
@HiltViewModel
class AddPhotoViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    private val progress: ProgressRepository
) : ViewModel() {
    val pickedUri: StateFlow<String?> = handle.getStateFlow<String?>(KEY_PICKED, null)
    val captureId: StateFlow<String?> = handle.getStateFlow<String?>(KEY_CAPTURE_ID, null)
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving
    private var saved = false

    fun onPicked(uri: String?) {
        if (uri != null) {
            discardPending()
            handle[KEY_PICKED] = uri
        }
    }

    /** Creates the private temp file for the camera and returns the URI the camera app must write to. */
    fun prepareCapture(): String {
        discardPending()
        val target = progress.createCaptureTarget()
        handle[KEY_CAPTURE_ID] = target.captureId
        handle[KEY_PICKED] = null
        return target.uri
    }

    /** Camera finished: success keeps the capture, cancel throws it away. */
    fun onCaptureFinished(success: Boolean) {
        if (!success) discardPending()
    }

    fun clearSelection() {
        discardPending()
        handle[KEY_PICKED] = null
    }

    private fun discardPending() {
        captureId.value?.let { progress.discardCapture(it) }
        handle[KEY_CAPTURE_ID] = null
    }

    fun save(epochDay: Long, note: String?, onResult: (AddPhotoResult) -> Unit) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            val cap = captureId.value
            val uri = pickedUri.value
            val result = when {
                cap != null -> progress.addCapturedPhoto(cap, epochDay, note)
                uri != null -> progress.addPhotoFromUri(uri, epochDay, note)
                else -> AddPhotoResult.Failed
            }
            _saving.value = false
            if (result is AddPhotoResult.Added) {
                saved = true
                handle[KEY_CAPTURE_ID] = null
                handle[KEY_PICKED] = null
            } else if (cap != null) {
                // The raw capture is consumed by the attempt either way.
                handle[KEY_CAPTURE_ID] = null
            }
            onResult(result)
        }
    }

    override fun onCleared() {
        if (!saved) captureId.value?.let { progress.discardCapture(it) }
    }

    private companion object {
        const val KEY_PICKED = "pickedUri"
        const val KEY_CAPTURE_ID = "captureId"
    }
}

@HiltViewModel
class PhotoViewerViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val progress: ProgressRepository
) : ViewModel() {
    val initialId: Long = handle.get<Long>(Routes.ARG_PHOTO_ID) ?: 0L
    val state: StateFlow<PhotosUiState> = progress.observePhotos().map { PhotosUiState(true, it) }
        .catch { emit(PhotosUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotosUiState())

    fun update(id: Long, epochDay: Long, note: String?, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(progress.updatePhoto(id, epochDay, note)) }
    }

    fun delete(id: Long) { viewModelScope.launch { progress.deletePhoto(id) } }
}

data class CompareUiState(
    val loaded: Boolean = false,
    val photos: List<ProgressPhoto> = emptyList(),
    val firstId: Long = 0L,
    val secondId: Long = 0L,
    val comparison: PhotoComparison? = null,
    val savedNote: String? = null,
    val units: UnitPreferences = UnitPreferences()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PhotoCompareViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val progress: ProgressRepository,
    private val observeComparison: ObservePhotoComparisonUseCase
) : ViewModel() {
    private val selection = MutableStateFlow(
        (handle.get<Long>(Routes.ARG_BEFORE_ID) ?: 0L) to (handle.get<Long>(Routes.ARG_AFTER_ID) ?: 0L)
    )

    val state: StateFlow<CompareUiState> = selection.flatMapLatest { (a, b) ->
        val photos = progress.observePhotos()
        if (a == 0L || b == 0L || a == b) {
            photos.map { CompareUiState(true, it, a, b) }
        } else {
            combine(photos, observeComparison(a, b)) { list, cmp ->
                CompareUiState(true, list, a, b, cmp)
            }.flatMapLatest { base ->
                val c = base.comparison
                if (c == null) flowOf(base)
                else observeComparison.observeNote(c.earlier.photo.id, c.later.photo.id).map { base.copy(savedNote = it) }
            }
        }
    }
        .let { flow -> combine(flow, progress.units) { st, u -> st.copy(units = u) } }
        .catch { emit(CompareUiState(loaded = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompareUiState())

    fun select(firstId: Long, secondId: Long) { selection.value = firstId to secondId }

    fun saveNote(note: String?) {
        val c = state.value.comparison ?: return
        viewModelScope.launch { progress.saveComparisonNote(c.earlier.photo.id, c.later.photo.id, note) }
    }
}
