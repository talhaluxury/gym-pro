package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.model.*
import com.gympro.app.domain.usecase.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Editable row. Numbers are Strings so the user can type freely; they are validated on save. */
data class DraftItem(
    val key: Long,
    val exercise: Exercise,
    val sets: String,
    val reps: String, // minutes/seconds for timed exercises, see Exercise.inputToDuration
    val weight: String,
    val rest: String
) {
    val setsOk get() = sets.toCountOrNull()?.let { it in 1..20 } == true
    val repsOk get() = reps.toCountOrNull()?.let { it in 1..999 } == true
    val weightOk get() = weight.isBlank() || weight.toWeightOrNull() != null
    val restOk get() = rest.toCountOrNull()?.let { it in 0..900 } == true
    val valid get() = setsOk && repsOk && weightOk && restOk
}

data class BuilderState(
    val loading: Boolean = true,
    val unavailable: Boolean = false,
    val planId: Long = 0,
    val dayIndex: Int = 0,
    val multiDay: Boolean = false,
    val name: String = "",
    val dayName: String = "",
    val isRest: Boolean = false,
    val items: List<DraftItem> = emptyList(),
    val showErrors: Boolean = false,
    val saving: Boolean = false
)

sealed interface BuilderEvent {
    object Saved : BuilderEvent
    data class Error(val resId: Int) : BuilderEvent
}

@HiltViewModel
class WorkoutBuilderViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val getPlan: GetPlanUseCase,
    private val savePlan: SavePlanUseCase,
    observeExercises: ObserveExercisesUseCase
) : ViewModel() {
    private val planId: Long = handle.get<Long>(Routes.ARG_PLAN_ID) ?: 0L
    private val dayIndex: Int = handle.get<Int>(Routes.ARG_DAY) ?: 0

    private var nextKey = 1L
    private var loadedPlan: WorkoutPlan? = null

    private val _state = MutableStateFlow(BuilderState(planId = planId, dayIndex = dayIndex))
    val state: StateFlow<BuilderState> = _state

    private val _events = Channel<BuilderEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // ---- exercise picker ----
    val pickerGroup = MutableStateFlow<String?>(null)
    val pickerQuery = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val pickerResults: StateFlow<List<Exercise>> = combine(pickerGroup, pickerQuery) { g, q -> g to q }
        .flatMapLatest { (g, q) -> observeExercises(g, q).catch { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            if (planId == 0L) {
                _state.update { it.copy(loading = false, dayName = "") }
            } else {
                val plan = runCatching { getPlan(planId) }.getOrNull()
                if (plan == null || (!plan.isCustom)) {
                    _state.update { it.copy(loading = false, unavailable = true) }
                } else {
                    loadedPlan = plan
                    val day = plan.days.firstOrNull { it.dayIndex == dayIndex }
                    _state.update {
                        it.copy(
                            loading = false, multiDay = plan.days.size > 1, name = plan.name,
                            dayName = day?.name?.takeIf { n -> !day.isRest && n.isNotBlank() } ?: "",
                            isRest = day?.isRest == true,
                            items = day?.exercises?.map { pe -> pe.toDraft() }.orEmpty()
                        )
                    }
                }
            }
        }
    }

    private fun PlanExercise.toDraft() = DraftItem(
        key = nextKey++, exercise = exercise, sets = targetSets.toString(),
        reps = exercise.durationToInput(targetReps).toString(), weight = formatWeight(targetWeightKg), rest = restSeconds.toString()
    )

    fun setName(v: String) = _state.update { it.copy(name = v) }
    fun setDayName(v: String) = _state.update { it.copy(dayName = v) }
    fun setRest(v: Boolean) = _state.update { it.copy(isRest = v) }

    fun addExercise(e: Exercise) = _state.update {
        val reps = if (e.trackingType == TrackingType.DURATION) e.durationToInput(defaultSeconds(e)) else defaultReps(e.recommendedReps)
        it.copy(
            items = it.items + DraftItem(nextKey++, e, e.recommendedSets.toString(), reps.toString(), "", e.restSeconds.toString())
        )
    }

    fun update(key: Long, transform: (DraftItem) -> DraftItem) =
        _state.update { s -> s.copy(items = s.items.map { if (it.key == key) transform(it) else it }) }

    fun remove(key: Long) = _state.update { s -> s.copy(items = s.items.filterNot { it.key == key }) }

    fun move(key: Long, delta: Int) = _state.update { s ->
        val list = s.items.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        val to = from + delta
        if (from < 0 || to !in list.indices) s else { list.add(to, list.removeAt(from)); s.copy(items = list) }
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        if (!s.isRest && s.items.any { !it.valid }) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(saving = true, showErrors = true) }
            val exercises = if (s.isRest) emptyList() else s.items.map {
                ExerciseDraft(
                    exerciseId = it.exercise.id, sets = it.sets.toInt(),
                    reps = it.exercise.inputToDuration(it.reps.toInt()).takeIf { _ -> it.exercise.trackingType == TrackingType.DURATION }
                        ?: it.reps.toInt(),
                    weightKg = it.weight.toWeightOrNull()?.takeIf { w -> w > 0f && it.exercise.trackingType != TrackingType.DURATION },
                    restSeconds = it.rest.toInt()
                )
            }
            val plan = loadedPlan
            val draft = if (plan == null) {
                PlanDraft(
                    name = s.name, description = null, difficulty = "BEGINNER", goal = null,
                    days = listOf(DayDraft(0, s.name.trim(), false, exercises))
                )
            } else {
                PlanDraft(
                    id = plan.id, name = s.name, description = plan.description, difficulty = plan.difficulty, goal = plan.goal,
                    days = plan.days.map { d ->
                        if (d.dayIndex == dayIndex) {
                            DayDraft(d.dayIndex, if (s.multiDay) s.dayName.trim().ifBlank { d.name } else s.name.trim(), s.isRest, exercises)
                        } else DayDraft(
                            d.dayIndex, d.name, d.isRest,
                            d.exercises.map { ExerciseDraft(it.exercise.id, it.targetSets, it.targetReps, it.targetWeightKg, it.restSeconds) }
                        )
                    }
                )
            }
            val result = runCatching { savePlan(draft) }.getOrNull()
            _state.update { it.copy(saving = false) }
            when (result) {
                is SavePlanUseCase.Result.Saved -> _events.send(BuilderEvent.Saved)
                SavePlanUseCase.Result.NameMissing -> _events.send(BuilderEvent.Error(R.string.error_name_required))
                SavePlanUseCase.Result.NoExercises -> _events.send(BuilderEvent.Error(R.string.error_no_exercises))
                null -> _events.send(BuilderEvent.Error(R.string.save_failed_workout))
            }
        }
    }

    private fun defaultReps(range: String): Int = range.takeWhile { it.isDigit() }.toIntOrNull() ?: 10
    private fun defaultSeconds(e: Exercise): Int {
        val n = e.recommendedReps.takeWhile { it.isDigit() }.toIntOrNull() ?: 30
        return if (e.durationInMinutes()) n * 60 else n
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutBuilderScreen(onBack: () -> Unit, vm: WorkoutBuilderViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showPicker by remember { mutableStateOf(false) }
    val error = remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                BuilderEvent.Saved -> onBack()
                is BuilderEvent.Error -> error.value = e.resId
            }
        }
    }
    error.value?.let { res ->
        val text = stringResource(res)
        LaunchedEffect(res, text) { snackbar.showSnackbar(text); error.value = null }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GymTopBar(
                stringResource(if (state.planId == 0L) R.string.new_workout else R.string.edit_workout), onBack = onBack
            )
            when {
                state.loading -> LoadingState()
                state.unavailable -> EmptyState(stringResource(R.string.plan_not_found), "", Icons.Filled.FitnessCenter)
                else -> LazyColumn(
                    Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        CustomTextField(
                            value = state.name, onValueChange = vm::setName, label = stringResource(R.string.workout_name),
                            errorText = if (state.showErrors && state.name.isBlank()) stringResource(R.string.error_name_required) else null
                        )
                    }
                    if (state.multiDay) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(weekdayName(state.dayIndex), style = MaterialTheme.typography.labelMedium, color = GymColors.PurpleLight)
                                CustomTextField(state.dayName, vm::setDayName, stringResource(R.string.day_name))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.make_rest_day), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                    Switch(state.isRest, vm::setRest)
                                }
                            }
                        }
                    }
                    if (!state.isRest) {
                        item { SectionHeader(stringResource(R.string.exercises_count, state.items.size)) }
                        if (state.items.isEmpty()) {
                            item {
                                GymSurfaceCard {
                                    EmptyState(
                                        stringResource(R.string.builder_empty_title), stringResource(R.string.builder_empty_body),
                                        Icons.Filled.FitnessCenter
                                    )
                                }
                            }
                        }
                        items(state.items, key = { it.key }) { item ->
                            val index = state.items.indexOf(item)
                            DraftCard(
                                item, showErrors = state.showErrors,
                                canUp = index > 0, canDown = index < state.items.lastIndex,
                                onUp = { vm.move(item.key, -1) }, onDown = { vm.move(item.key, 1) },
                                onRemove = { vm.remove(item.key) }, onChange = { t -> vm.update(item.key, t) }
                            )
                        }
                        item {
                            SecondaryButton(stringResource(R.string.add_exercise), { showPicker = true }, leadingIcon = Icons.Filled.Add)
                        }
                    } else {
                        item { Text(stringResource(R.string.rest_day_hint), color = GymColors.TextSecondary) }
                    }
                }
            }
            if (!state.loading && !state.unavailable) {
                PrimaryButton(
                    stringResource(R.string.save_workout), vm::save, Modifier.padding(20.dp), loading = state.saving,
                    leadingIcon = Icons.Filled.Check
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp, start = 16.dp, end = 16.dp))
    }

    if (showPicker) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showPicker = false }, sheetState = sheet, containerColor = GymColors.Background) {
            ExercisePicker(vm, state.items, onDone = { showPicker = false })
        }
    }
}

@Composable
private fun ExercisePicker(vm: WorkoutBuilderViewModel, added: List<DraftItem>, onDone: () -> Unit) {
    val group by vm.pickerGroup.collectAsStateWithLifecycle()
    val query by vm.pickerQuery.collectAsStateWithLifecycle()
    val results by vm.pickerResults.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxHeight(0.9f)) {
        CustomTextField(
            query, { vm.pickerQuery.value = it }, stringResource(R.string.search_exercises),
            Modifier.padding(horizontal = 20.dp), leadingIcon = Icons.Filled.Search
        )
        Spacer(Modifier.height(8.dp))
        MuscleFilterRow(group) { vm.pickerGroup.value = it }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(results, key = { it.id }) { e ->
                val count = added.count { it.exercise.id == e.id }
                ExerciseRow(e, onClick = { vm.addExercise(e) }) {
                    if (count > 0) InfoChip("×$count", color = GymColors.Success) else Icon(Icons.Filled.Add, null, tint = GymColors.Orange)
                }
            }
        }
        PrimaryButton(stringResource(R.string.action_done), onDone, Modifier.padding(20.dp))
    }
}

@Composable
private fun DraftCard(
    item: DraftItem, showErrors: Boolean, canUp: Boolean, canDown: Boolean,
    onUp: () -> Unit, onDown: () -> Unit, onRemove: () -> Unit, onChange: ((DraftItem) -> DraftItem) -> Unit
) {
    val e = item.exercise
    val err = stringResource(R.string.error_invalid_number)
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.displayName(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
            IconButton(onUp, enabled = canUp) { Icon(Icons.Filled.ArrowUpward, stringResource(R.string.move_up)) }
            IconButton(onDown, enabled = canDown) { Icon(Icons.Filled.ArrowDownward, stringResource(R.string.move_down)) }
            IconButton(onRemove) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete), tint = GymColors.Error) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CustomTextField(
                item.sets, { v -> onChange { it.copy(sets = v.filter(Char::isDigit).take(2)) } }, stringResource(R.string.label_sets),
                Modifier.weight(1f), errorText = if (showErrors && !item.setsOk) err else null, keyboardType = KeyboardType.Number
            )
            CustomTextField(
                item.reps, { v -> onChange { it.copy(reps = v.filter(Char::isDigit).take(3)) } }, repsFieldLabel(e),
                Modifier.weight(1f), errorText = if (showErrors && !item.repsOk) err else null, keyboardType = KeyboardType.Number
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (e.trackingType != TrackingType.DURATION) {
                CustomTextField(
                    item.weight, { v -> onChange { it.copy(weight = v.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6)) } },
                    stringResource(R.string.field_weight_kg), Modifier.weight(1f),
                    errorText = if (showErrors && !item.weightOk) err else null, keyboardType = KeyboardType.Decimal
                )
            }
            CustomTextField(
                item.rest, { v -> onChange { it.copy(rest = v.filter(Char::isDigit).take(3)) } }, stringResource(R.string.field_rest_sec),
                Modifier.weight(1f), errorText = if (showErrors && !item.restOk) err else null, keyboardType = KeyboardType.Number
            )
        }
    }
}
