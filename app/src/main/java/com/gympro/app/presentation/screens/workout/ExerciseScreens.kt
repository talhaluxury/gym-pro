package com.gympro.app.presentation.screens.workout

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.gympro.app.presentation.components.anatomy.muscleInvolvement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.produceState
import coil.compose.AsyncImage
import com.gympro.app.data.media.RepDbImageCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.usecase.ObserveExerciseUseCase
import com.gympro.app.domain.usecase.ObserveExercisesUseCase
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.screens.MuscleGroup
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** null = still loading, empty = nothing matches. */
@HiltViewModel
class ExerciseLibraryViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    observeExercises: ObserveExercisesUseCase
) : ViewModel() {
    val group: StateFlow<String?> = handle.getStateFlow<String?>(Routes.ARG_MUSCLE, null)
    val query: StateFlow<String> = handle.getStateFlow(KEY_QUERY, "")

    @OptIn(ExperimentalCoroutinesApi::class)
    val exercises: StateFlow<List<Exercise>?> = combine(group, query) { g, q -> g to q }
        .flatMapLatest { (g, q) -> observeExercises(g, q).map<List<Exercise>, List<Exercise>?> { it }.catch { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectGroup(key: String?) { handle[Routes.ARG_MUSCLE] = key }
    fun setQuery(q: String) { handle[KEY_QUERY] = q }

    private companion object { const val KEY_QUERY = "query" }
}

@Composable
fun ExerciseRow(exercise: Exercise, onClick: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    val group = MuscleGroup.fromKey(exercise.muscleGroup)
    GymSurfaceCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (group != null) IconBadge(group.icon, group.accent)
            Column(Modifier.weight(1f)) {
                Text(exercise.displayName(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                val sub = listOf(
                    muscleLabel(exercise.muscleGroup),
                    difficultyLabel(exercise.difficulty),
                    exercise.recommendedSets.toString() + " × " + exercise.recommendedReps
                ).joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun MuscleFilterRow(selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        item { ChoicePill(stringResource(R.string.filter_all), selected == null, { onSelect(null) }, Modifier.padding(horizontal = 0.dp)) }
        items(MuscleGroup.values().toList()) { g ->
            ChoicePill(stringResource(g.labelRes), selected == g.key, { onSelect(g.key) })
        }
    }
}

@Composable
fun ExerciseLibraryScreen(
    onBack: () -> Unit,
    onOpenExercise: (Long) -> Unit,
    vm: ExerciseLibraryViewModel = hiltViewModel()
) {
    val group by vm.group.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val list by vm.exercises.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.title_exercise_library), onBack = onBack)
        CustomTextField(
            value = query, onValueChange = vm::setQuery, label = stringResource(R.string.search_exercises),
            modifier = Modifier.padding(horizontal = 20.dp), leadingIcon = Icons.Filled.Search, imeAction = ImeAction.Search
        )
        Spacer(Modifier.height(8.dp))
        MuscleFilterRow(group, vm::selectGroup)
        Spacer(Modifier.height(12.dp))
        val rows = list
        when {
            rows == null -> LoadingState()
            rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.library_empty_title), body = stringResource(R.string.library_empty_body),
                icon = Icons.Filled.Search
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rows, key = { it.id }) { ex -> ExerciseRow(ex, onClick = { onOpenExercise(ex.id) }) }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    observeExercise: ObserveExerciseUseCase
) : ViewModel() {
    private val id: Long = handle.get<Long>(Routes.ARG_EXERCISE_ID) ?: -1L
    /** Pair(loaded, exercise): exercise null after loading means "not found". */
    val state: StateFlow<Pair<Boolean, Exercise?>> = observeExercise(id)
        .map { true to it }.catch { emit(true to null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false to null)
}

@Composable
fun ExerciseDetailScreen(onBack: () -> Unit, onOpenVideo: (Long) -> Unit = {}, vm: ExerciseDetailViewModel = hiltViewModel()) {
    val (loaded, exercise) = vm.state.collectAsStateWithLifecycle().value
    Column(Modifier.fillMaxSize()) {
        GymTopBar(exercise?.displayName() ?: stringResource(R.string.title_exercise_library), onBack = onBack)
        when {
            !loaded -> LoadingState()
            exercise == null -> EmptyState(
                title = stringResource(R.string.exercise_not_found), body = "", icon = Icons.Filled.Search
            )
            else -> ExerciseDetailContent(exercise, onOpenVideo)
        }
    }
}

@Composable
private fun ExerciseIllustrationCard(exercise: Exercise) {
    val context = LocalContext.current
    val imageUrl by produceState<String?>(initialValue = null, key1 = exercise.id, key2 = exercise.name) {
        value = withContext(Dispatchers.IO) { RepDbImageCatalog.illustrationUrl(context, exercise.name) }
    }
    val uriHandler = LocalUriHandler.current
    GymSurfaceCard {
        Text(stringResource(R.string.exercise_visual_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = stringResource(R.string.exercise_visual_description, exercise.displayName()),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Color(0xFF10182B))
            )
        } else {
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF10182B)),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.exercise_visual_unavailable), color = GymColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { runCatching { uriHandler.openUri("https://repdb.co/") } }) {
            Text(stringResource(R.string.exercise_repdb_attribution), color = GymColors.PurpleLight)
        }
    }
}

@Composable
private fun ExerciseDetailContent(exercise: Exercise, onOpenVideo: (Long) -> Unit) {
    val context = LocalContext.current
    var tab by androidx.compose.runtime.saveable.rememberSaveable(exercise.id) { androidx.compose.runtime.mutableStateOf(0) }
    val inv = androidx.compose.runtime.remember(exercise.id, exercise.slug, exercise.muscleGroup, exercise.secondaryMuscles) {
        exercise.muscleInvolvement()
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // ---- header: muscle figure + title facts (Muscle group, difficulty, equipment) ----
        GymSurfaceCard(borderColor = GymColors.Purple.copy(alpha = 0.4f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(width = 104.dp, height = 132.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(GymColors.Background.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    com.gympro.app.presentation.components.anatomy.AnatomyView(
                        side = inv.preferredSide(), primary = inv.primary, secondary = inv.secondary,
                        description = "", modifier = Modifier.height(124.dp)
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(exercise.displayName(), style = MaterialTheme.typography.titleLarge)
                    exercise.alternateName()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoChip(muscleLabel(exercise.muscleGroup))
                        InfoChip(difficultyLabel(exercise.difficulty), color = GymColors.Orange)
                    }
                    exercise.equipment?.let {
                        Text(stringResource(R.string.exercise_equipment, it), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                    }
                }
            }
        }

        // ---- video (or the "unavailable" state with the written steps right below) ----
        ExerciseIllustrationCard(exercise)
        com.gympro.app.presentation.screens.video.ExerciseVideoSection(exercise.id, onOpenVideo, exercise.displayName())

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.label_sets), exercise.recommendedSets.toString(), Modifier.weight(1f))
            StatTile(stringResource(if (exercise.durationInMinutes() || exercise.trackingType == com.gympro.app.domain.model.TrackingType.DURATION) R.string.field_time else R.string.field_reps), exercise.recommendedReps, Modifier.weight(1f))
            StatTile(stringResource(R.string.label_rest), if (exercise.restSeconds > 0) stringResource(R.string.unit_sec, exercise.restSeconds) else "—", Modifier.weight(1f))
        }

        // ---- tabs: Instructions | Muscles | Tips ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill(stringResource(R.string.exercise_instructions), tab == 0, { tab = 0 }, Modifier.weight(1f))
            ChoicePill(stringResource(R.string.ex_tab_muscles), tab == 1, { tab = 1 }, Modifier.weight(1f))
            ChoicePill(stringResource(R.string.ex_tab_tips), tab == 2, { tab = 2 }, Modifier.weight(1f))
        }
        when (tab) {
            0 -> BulletSection(stringResource(R.string.exercise_instructions), exercise.instructions, numbered = true)
            1 -> {
                com.gympro.app.presentation.components.anatomy.MuscleAnatomyCard(exercise)
                if (exercise.secondaryMuscles.isNotEmpty()) {
                    Text(
                        stringResource(R.string.exercise_secondary, exercise.secondaryMuscles.joinToString(", ")),
                        style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                    )
                }
            }
            else -> {
                BulletSection(stringResource(R.string.exercise_form), exercise.formGuidance, accent = GymColors.Success)
                BulletSection(stringResource(R.string.exercise_mistakes), exercise.commonMistakes, accent = GymColors.Error)
                TechniqueExtras(exercise)
            }
        }

        exercise.mediaUri?.let { uri ->
            SecondaryButton(stringResource(R.string.exercise_open_demo), onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: ActivityNotFoundException) {
                }
            }, leadingIcon = Icons.Filled.PlayArrow)
        }
        Spacer(Modifier.height(16.dp))
    }
}
