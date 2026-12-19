package com.gympro.app.presentation.screens.progress

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.data.pdf.ProgressReportGenerator
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.ReportRequest
import com.gympro.app.domain.model.ReportSection
import com.gympro.app.domain.repository.ProgressRepository
import com.gympro.app.domain.usecase.BuildReportDataUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class ReportPeriod(val days: Int?) { D30(30), D90(90), D180(180), Y1(365), ALL(null), CUSTOM(null) }

data class ReportForm(
    val period: ReportPeriod = ReportPeriod.D90,
    val customFrom: Long? = null,
    val customTo: Long? = null,
    /** Photos are OFF by default and none is pre-selected. */
    val sections: Set<ReportSection> = ReportSection.values().toSet() - ReportSection.PHOTOS,
    val selectedPhotoIds: Set<Long> = emptySet()
)

data class ReportUiState(
    val form: ReportForm = ReportForm(),
    val photos: List<ProgressPhoto> = emptyList(),
    val generating: Boolean = false,
    val failed: Boolean = false,
    val file: File? = null,
    val pages: List<Bitmap> = emptyList(),
    val message: ReportMessage? = null
)

enum class ReportMessage { SAVED, SAVE_FAILED, SHARE_FAILED }

@HiltViewModel
class ReportViewModel @Inject constructor(
    progress: ProgressRepository,
    private val buildData: BuildReportDataUseCase,
    private val generator: ProgressReportGenerator
) : ViewModel() {
    private val form = MutableStateFlow(ReportForm())
    private val work = MutableStateFlow(ReportUiState())

    val state: StateFlow<ReportUiState> = combine(form, progress.observePhotos(), work) { f, photos, w ->
        w.copy(form = f, photos = photos)
    }
        .catch { emit(ReportUiState(failed = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportUiState())

    fun setPeriod(p: ReportPeriod) = form.update {
        val today = NutritionDates.today()
        if (p == ReportPeriod.CUSTOM && it.customTo == null) it.copy(period = p, customFrom = today - 29, customTo = today) else it.copy(period = p)
    }

    fun setCustomFrom(day: Long) = form.update { it.copy(customFrom = day, customTo = maxOf(it.customTo ?: day, day)) }
    fun setCustomTo(day: Long) = form.update { it.copy(customTo = day, customFrom = minOf(it.customFrom ?: day, day)) }

    fun toggleSection(s: ReportSection) = form.update {
        val next = if (s in it.sections) it.sections - s else it.sections + s
        // Turning the photo section off also forgets the ticked photos: nothing stays selected silently.
        it.copy(sections = next, selectedPhotoIds = if (ReportSection.PHOTOS in next) it.selectedPhotoIds else emptySet())
    }

    fun togglePhoto(id: Long) = form.update { it.copy(selectedPhotoIds = if (id in it.selectedPhotoIds) it.selectedPhotoIds - id else it.selectedPhotoIds + id) }

    fun clearMessage() = work.update { it.copy(message = null) }

    fun generate(context: Context, previewWidthPx: Int) {
        val f = form.value
        if (f.sections.isEmpty() || work.value.generating) return
        val today = NutritionDates.today()
        val to = if (f.period == ReportPeriod.CUSTOM) (f.customTo ?: today).coerceAtMost(today) else today
        val from: Long? = when (f.period) {
            ReportPeriod.ALL -> null
            ReportPeriod.CUSTOM -> minOf(f.customFrom ?: to, to)
            else -> to - (f.period.days ?: 90) + 1
        }
        // Photos only travel if the section is on AND the user ticked them.
        val photoIds = if (ReportSection.PHOTOS in f.sections) f.selectedPhotoIds else emptySet()
        val request = ReportRequest(from, to, f.sections, photoIds)
        work.update { it.copy(generating = true, failed = false, file = null, pages = emptyList(), message = null) }
        viewModelScope.launch {
            val file = runCatching { generator.generate(context, buildData(request)) }.getOrNull()
            val pages = if (file != null) generator.renderPages(file, previewWidthPx) else emptyList()
            work.update { it.copy(generating = false, failed = file == null, file = file, pages = pages) }
        }
    }

    fun shareUri(file: File): Uri = generator.uriFor(file)

    fun saveTo(destination: Uri) {
        val file = work.value.file ?: return
        viewModelScope.launch {
            val ok = generator.copyTo(file, destination)
            work.update { it.copy(message = if (ok) ReportMessage.SAVED else ReportMessage.SAVE_FAILED) }
        }
    }

    fun shareFailed() = work.update { it.copy(message = ReportMessage.SHARE_FAILED) }

    override fun onCleared() {
        work.value.pages.forEach { runCatching { it.recycle() } }
    }
}
