package com.gympro.app.presentation.screens.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.usecase.ObserveVideoLibraryUseCase
import com.gympro.app.domain.usecase.ToggleFavoriteVideoUseCase
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.screens.MuscleGroup
import com.gympro.app.presentation.screens.workout.InfoChip
import com.gympro.app.presentation.screens.workout.difficultyLabel
import com.gympro.app.presentation.screens.workout.muscleLabel
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab(val labelRes: Int) {
    ALL(R.string.video_tab_all), RECENT(R.string.video_tab_recent), DOWNLOADED(R.string.video_tab_downloaded), FAVORITES(R.string.video_tab_favorites)
}

data class LibraryFilters(
    val tab: LibraryTab = LibraryTab.ALL,
    val query: String = "",
    val muscle: String? = null,
    val difficulty: String? = null
)

data class LibraryUiState(val loaded: Boolean = false, val total: Int = 0, val items: List<VideoItem> = emptyList(), val filters: LibraryFilters = LibraryFilters())

@HiltViewModel
class VideoLibraryViewModel @Inject constructor(
    observeLibrary: ObserveVideoLibraryUseCase,
    private val toggleFavorite: ToggleFavoriteVideoUseCase
) : ViewModel() {
    private val filters = MutableStateFlow(LibraryFilters())

    val state: StateFlow<LibraryUiState> = combine(observeLibrary().catch { emit(emptyList()) }, filters) { all, f ->
        val q = f.query.trim()
        val filtered = all.asSequence()
            .filter { v ->
                when (f.tab) {
                    LibraryTab.ALL -> true
                    LibraryTab.RECENT -> v.lastWatchedAt != null
                    LibraryTab.DOWNLOADED -> v.isDownloaded
                    LibraryTab.FAVORITES -> v.isFavorite
                }
            }
            .filter { f.muscle == null || it.muscleGroup == f.muscle }
            .filter { f.difficulty == null || it.difficulty == f.difficulty }
            .filter { q.isEmpty() || it.exerciseName.contains(q, true) || (it.exerciseNameUr?.contains(q) == true) || (it.title?.contains(q, true) == true) }
            .toList()
            .let { if (f.tab == LibraryTab.RECENT) it.sortedByDescending { v -> v.lastWatchedAt } else it }
        LibraryUiState(true, all.size, filtered, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setTab(tab: LibraryTab) = filters.update { it.copy(tab = tab) }
    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setMuscle(m: String?) = filters.update { it.copy(muscle = m) }
    fun setDifficulty(d: String?) = filters.update { it.copy(difficulty = d) }
    fun favorite(id: Long, value: Boolean) { viewModelScope.launch { runCatching { toggleFavorite(id, value) } } }
}

/** All / Recent / Downloaded / Favorites with search and muscle + difficulty filters. [favoritesOnly] opens straight on the favorites tab. */
@Composable
fun VideoLibraryScreen(
    onBack: () -> Unit,
    favoritesOnly: Boolean,
    onOpenVideo: (Long) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenFavorites: () -> Unit,
    vm: VideoLibraryViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(favoritesOnly) { if (favoritesOnly) vm.setTab(LibraryTab.FAVORITES) }
    var showAdd by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { GymTopBar(stringResource(if (favoritesOnly) R.string.title_video_favorites else R.string.title_video_library), onBack = onBack) }
            if (!favoritesOnly) IconButton(onClick = onOpenFavorites) { Icon(Icons.Filled.Favorite, stringResource(R.string.title_video_favorites), tint = GymColors.Orange) }
            IconButton(onClick = onOpenDownloads) { Icon(Icons.Filled.Download, stringResource(R.string.title_video_downloads), tint = GymColors.PurpleLight) }
        }
        CustomTextField(
            value = state.filters.query, onValueChange = vm::setQuery, label = stringResource(R.string.video_search),
            modifier = Modifier.padding(horizontal = 20.dp), leadingIcon = Icons.Filled.Search, imeAction = ImeAction.Search
        )
        Spacer(Modifier.height(8.dp))
        if (!favoritesOnly) {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryTab.values().toList()) { tab -> ChoicePill(stringResource(tab.labelRes), state.filters.tab == tab, { vm.setTab(tab) }) }
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { ChoicePill(stringResource(R.string.filter_all_muscles), state.filters.muscle == null, { vm.setMuscle(null) }) }
            items(MuscleGroup.values().toList()) { m -> ChoicePill(stringResource(m.labelRes), state.filters.muscle == m.key, { vm.setMuscle(if (state.filters.muscle == m.key) null else m.key) }) }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { ChoicePill(stringResource(R.string.filter_all_levels), state.filters.difficulty == null, { vm.setDifficulty(null) }) }
            items(listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")) { d -> ChoicePill(difficultyLabel(d), state.filters.difficulty == d, { vm.setDifficulty(if (state.filters.difficulty == d) null else d) }) }
        }
        Spacer(Modifier.height(12.dp))

        when {
            !state.loaded -> LoadingState()
            state.total == 0 -> Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyState(
                    title = stringResource(R.string.video_library_empty_title), body = stringResource(R.string.video_library_empty_body),
                    icon = Icons.Filled.OndemandVideo
                )
                PrimaryButton(stringResource(R.string.video_add_link), { showAdd = true }, leadingIcon = Icons.Filled.Add)
            }
            state.items.isEmpty() -> EmptyState(
                title = stringResource(R.string.video_no_matches), body = stringResource(R.string.video_no_matches_body), icon = Icons.Filled.Search
            )
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.items, key = { it.mediaId }) { v -> VideoRow(v, onClick = { onOpenVideo(v.mediaId) }, onFavorite = { vm.favorite(v.mediaId, !v.isFavorite) }) }
                item { SecondaryButton(stringResource(R.string.video_add_link), { showAdd = true }, leadingIcon = Icons.Filled.Add) }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
    if (showAdd) AddVideoLinkDialog(exerciseId = null, onDismiss = { showAdd = false })
}

@Composable
private fun VideoRow(video: VideoItem, onClick: () -> Unit, onFavorite: () -> Unit) {
    GymSurfaceCard(onClick = onClick, contentPadding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VideoThumbnail(video, Modifier.width(112.dp).aspectRatio(16f / 9f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(video.displayName(), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoChip(muscleLabel(video.muscleGroup))
                    InfoChip(difficultyLabel(video.difficulty), color = GymColors.Orange)
                }
                VideoAvailabilityChip(video)
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (video.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    stringResource(if (video.isFavorite) R.string.video_unfavorite else R.string.video_favorite),
                    tint = if (video.isFavorite) GymColors.Orange else GymColors.TextSecondary
                )
            }
        }
    }
}
