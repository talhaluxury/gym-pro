package com.gympro.app.presentation.screens.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.PerformedSet
import com.gympro.app.domain.model.*
import com.gympro.app.presentation.components.*
import com.gympro.app.presentation.theme.GymColors

private val RestPresets = listOf(30, 60, 90, 120)

@Composable
fun ActiveWorkoutScreen(
    onExit: () -> Unit,
    onFinished: (sessionId: Long) -> Unit,
    vm: ActiveWorkoutViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val snackbar = remember { SnackbarHostState() }
    val message = remember { mutableStateOf<Int?>(null) }
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }

    // Keep the screen on during a workout so the rest timer stays visible between sets.
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is ActiveEvent.RestFinished -> {
                    if (e.alert) RestAlert.fire(context)
                    message.value = R.string.rest_over
                }
                ActiveEvent.SetInvalid -> message.value = R.string.error_set_invalid
                is ActiveEvent.Finished -> onFinished(e.sessionId)
                ActiveEvent.NothingLogged -> message.value = R.string.error_nothing_logged
                ActiveEvent.Cancelled -> onExit()
                ActiveEvent.Error -> message.value = R.string.error_generic
            }
        }
    }
    message.value?.let { res ->
        val text = stringResource(res)
        LaunchedEffect(res, text) { snackbar.showSnackbar(text); message.value = null }
    }

    val session = state.session
    Box(Modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingState()
            session == null -> Column(Modifier.fillMaxSize()) {
                GymTopBar(stringResource(R.string.active_workout), onBack = onExit)
                EmptyState(
                    stringResource(R.string.no_active_workout), stringResource(R.string.no_active_workout_body),
                    Icons.Filled.FitnessCenter, actionLabel = stringResource(R.string.action_back), onAction = onExit
                )
            }
            else -> ActiveContent(
                state = state, session = session, vm = vm,
                onBack = onExit, onFinish = {
                    val unfinished = session.exercises.flatMap { it.sets }.any { !it.isCompleted && !it.isSkipped }
                    if (unfinished) confirmFinish = true else vm.finish()
                },
                onCancel = { confirmCancel = true }
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (confirmCancel) {
        ConfirmationDialog(
            stringResource(R.string.cancel_workout_title), stringResource(R.string.cancel_workout_message),
            stringResource(R.string.cancel_workout_confirm), stringResource(R.string.keep_training),
            onConfirm = { confirmCancel = false; vm.cancel() }, onDismiss = { confirmCancel = false }
        )
    }
    if (confirmFinish) {
        ConfirmationDialog(
            stringResource(R.string.finish_workout_title), stringResource(R.string.finish_workout_message),
            stringResource(R.string.finish_workout), stringResource(R.string.keep_training),
            onConfirm = { confirmFinish = false; vm.finish() }, onDismiss = { confirmFinish = false }
        )
    }
}

@Composable
private fun ActiveContent(
    state: ActiveUiState, session: ActiveSession, vm: ActiveWorkoutViewModel,
    onBack: () -> Unit, onFinish: () -> Unit, onCancel: () -> Unit
) {
    val current = state.current
    val allSets = session.exercises.flatMap { it.sets }.filter { !it.isSkipped || it.isCompleted }
    val progress = if (allSets.isEmpty()) 0f else allSets.count { it.isCompleted }.toFloat() / allSets.size
    val isLast = state.currentIndex >= session.exercises.lastIndex

    Column(Modifier.fillMaxSize()) {
        GymTopBar(session.name, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---- header: clock, progress, pause ----
            GymSurfaceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(formatClock(session.elapsedMs(state.now) / 1000), style = MaterialTheme.typography.headlineMedium, color = GymColors.Orange)
                        Text(
                            if (session.isPaused) stringResource(R.string.workout_paused)
                            else stringResource(R.string.sets_done, session.completedSetCount, allSets.size),
                            style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                        )
                    }
                    SecondaryButton(
                        stringResource(if (session.isPaused) R.string.action_resume else R.string.action_pause),
                        vm::togglePause, Modifier.width(150.dp),
                        leadingIcon = if (session.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause
                    )
                }
                Spacer(Modifier.height(10.dp))
                GymProgressBar(progress = progress, color = GymColors.Purple)
            }

            // ---- exercise navigator ----
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(session.exercises, key = { _, e -> e.order }) { index, e ->
                    val label = when {
                        e.isSkipped && e.completedSets == 0 -> "⤼"
                        e.isDone -> "✓"
                        else -> "${index + 1}"
                    }
                    ChoicePill(label, index == state.currentIndex, { vm.selectIndex(index) }, Modifier.widthIn(min = 48.dp))
                }
            }

            if (current != null) {
                ExerciseCard(state, session, current, vm)
            }

            RestTimerCard(session, state.now, state.autoRest, vm)

            // ---- bottom actions ----
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.currentIndex > 0) {
                    SecondaryButton(stringResource(R.string.previous_exercise), vm::prev, Modifier.weight(1f))
                }
                if (!isLast) {
                    PrimaryButton(stringResource(R.string.next_exercise), vm::next, Modifier.weight(1f))
                }
            }
            PrimaryButton(
                stringResource(R.string.finish_workout), onFinish, enabled = session.completedSetCount > 0,
                leadingIcon = Icons.Filled.Flag
            )
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel_workout), color = GymColors.Error)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ExerciseCard(state: ActiveUiState, session: ActiveSession, current: SessionExercise, vm: ActiveWorkoutViewModel) {
    val exercise = current.exercise
    val timed = exercise.trackingType == TrackingType.DURATION
    var showInfo by remember(exercise.id) { mutableStateOf(false) }
    var showHistory by remember(exercise.id) { mutableStateOf(false) }
    val prev = state.previous?.takeIf { it.exerciseId == exercise.id }
    val lastSession = prev?.sessions?.firstOrNull()
    val first = current.sets.firstOrNull()

    GymSurfaceCard {
        Text(exercise.displayName(), style = MaterialTheme.typography.titleLarge)
        exercise.alternateName()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip(muscleLabel(exercise.muscleGroup))
            if (first != null) InfoChip(stringResource(R.string.target_fmt, targetSummary(exercise, current.sets.size, first.targetReps)), color = GymColors.Orange)
        }

        TextButton(onClick = { showInfo = !showInfo }) {
            Text(stringResource(if (showInfo) R.string.hide_instructions else R.string.show_instructions), color = GymColors.Orange)
        }
        if (showInfo) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BulletSection(stringResource(R.string.exercise_instructions), exercise.instructions, numbered = true)
                BulletSection(stringResource(R.string.exercise_form), exercise.formGuidance, accent = GymColors.Success)
                BulletSection(stringResource(R.string.exercise_mistakes), exercise.commonMistakes, accent = GymColors.Error)
            }
            Spacer(Modifier.height(8.dp))
        }

        // optional progressive-overload suggestion: never applied automatically
        val suggestion = prev?.suggestion
        if (suggestion != null && !state.suggestionDismissed && !current.isSkipped && current.completedSets == 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = GymColors.Purple.copy(alpha = 0.16f)),
                border = BorderStroke(1.dp, GymColors.Purple), modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.overload_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.overload_body, formatWeight(suggestion.currentWeightKg), formatWeight(suggestion.suggestedWeightKg)),
                        style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.applySuggestion(current, suggestion.suggestedWeightKg) }) {
                            Text(stringResource(R.string.overload_use, formatWeight(suggestion.suggestedWeightKg)), color = GymColors.Orange)
                        }
                        TextButton(onClick = { vm.dismissSuggestion(exercise.id) }) {
                            Text(stringResource(R.string.overload_keep), color = GymColors.TextSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (current.isSkipped && current.completedSets == 0) {
            Text(stringResource(R.string.exercise_skipped), color = GymColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }

        // ---- sets ----
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.col_set), Modifier.width(28.dp), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            Text(
                if (timed) "" else stringResource(R.string.col_previous), Modifier.width(60.dp),
                style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary
            )
        }
        current.sets.forEachIndexed { i, set ->
            SetRow(
                set = set, exercise = exercise, draftVersion = state.draftVersion,
                previousText = if (timed) null else lastSession?.sets?.getOrNull(i)?.let(::previousLabel),
                enabled = !session.isPaused && !(current.isSkipped && !set.isCompleted),
                canRemove = !set.isCompleted && current.sets.size > 1,
                onDraft = { r, w, d -> vm.saveDraft(set.id, r, w, d) },
                onComplete = { r, w, d -> vm.completeSet(set, r, w, d) },
                onUndo = { vm.undoSet(set.id) },
                onRemove = { vm.removeSet(set.id) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
            SecondaryButton(stringResource(R.string.add_set), { vm.addSet(current.order) }, Modifier.weight(1f), leadingIcon = Icons.Filled.Add, enabled = !session.isPaused)
            SecondaryButton(
                stringResource(if (current.isSkipped) R.string.restore_exercise else R.string.skip_exercise),
                { vm.toggleSkip(current) }, Modifier.weight(1f), leadingIcon = Icons.Filled.SkipNext, enabled = !session.isPaused
            )
        }

        // ---- compare with earlier sessions ----
        if (prev != null && prev.sessions.isNotEmpty()) {
            TextButton(onClick = { showHistory = !showHistory }) {
                Text(stringResource(if (showHistory) R.string.hide_previous else R.string.show_previous), color = GymColors.Orange)
            }
            if (showHistory) {
                prev.sessions.forEach { s ->
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(formatDate(s.startedAt), style = MaterialTheme.typography.labelMedium, color = GymColors.PurpleLight)
                        Text(s.sets.joinToString("  ·  ") { previousLabel(it) }, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    }
                }
            }
        }
    }
}

private fun previousLabel(p: PerformedSet): String =
    if (p.weightKg > 0f) "${formatWeight(p.weightKg)}×${p.reps}" else "${p.reps}"

@Composable
internal fun SetRow(
    set: SessionSet, exercise: Exercise, draftVersion: Int, previousText: String?, enabled: Boolean, canRemove: Boolean,
    onDraft: (reps: Int?, weightKg: Float?, durationSec: Int?) -> Unit,
    onComplete: (reps: Int?, weightKg: Float?, durationSec: Int?) -> Unit,
    onUndo: () -> Unit, onRemove: () -> Unit
) {
    val timed = exercise.trackingType == TrackingType.DURATION
    // Local text state so typing is never interrupted by database updates; re-created only when the set is
    // (un)completed or the user applies a suggestion.
    var repsText by remember(set.id, set.isCompleted, draftVersion) {
        mutableStateOf(
            if (timed) (set.durationSec ?: set.targetReps).takeIf { it > 0 }?.let { exercise.durationToInput(it).toString() } ?: ""
            else (set.reps ?: set.targetReps).takeIf { it > 0 }?.toString() ?: ""
        )
    }
    var weightText by remember(set.id, set.isCompleted, draftVersion) { mutableStateOf(formatWeight(set.weightKg ?: set.targetWeightKg)) }

    fun parsed(): Triple<Int?, Float?, Int?> {
        val n = repsText.toCountOrNull()
        val w = weightText.toWeightOrNull()
        return if (timed) Triple(null, null, n?.let { exercise.inputToDuration(it) }) else Triple(n, w, null)
    }

    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${set.setNumber}", Modifier.width(22.dp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        if (!timed) {
            Text(previousText ?: "–", Modifier.width(54.dp), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1)
            CustomTextField(
                weightText, { v ->
                    weightText = v.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                    val (r, w, d) = parsed(); onDraft(r, w, d)
                },
                stringResource(R.string.field_kg_short), Modifier.weight(1f), keyboardType = KeyboardType.Decimal,
                enabled = enabled && !set.isCompleted
            )
        }
        CustomTextField(
            repsText, { v ->
                repsText = v.filter(Char::isDigit).take(3)
                val (r, w, d) = parsed(); onDraft(r, w, d)
            },
            repsFieldLabel(exercise), Modifier.weight(1f), keyboardType = KeyboardType.Number,
            enabled = enabled && !set.isCompleted
        )
        IconButton(
            onClick = { if (set.isCompleted) onUndo() else { val (r, w, d) = parsed(); onComplete(r, w, d) } },
            enabled = enabled || set.isCompleted
        ) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = stringResource(if (set.isCompleted) R.string.undo_set else R.string.complete_set),
                tint = if (set.isCompleted) GymColors.Success else GymColors.TextSecondary
            )
        }
        if (canRemove) {
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(Icons.Filled.Close, stringResource(R.string.remove_set), tint = GymColors.TextSecondary)
            }
        }
    }
}

// ------------------------------------------------------------------ rest timer

@Composable
private fun RestTimerCard(session: ActiveSession, now: Long, autoRest: Boolean, vm: ActiveWorkoutViewModel) {
    val rest = session.rest
    val remaining = (rest.remainingMs(now) + 999) / 1000
    var showCustom by remember { mutableStateOf(false) }
    val enabled = !session.isPaused || rest.isPaused

    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Timer, null, tint = GymColors.Orange)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.rest_timer), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.auto_rest), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            Spacer(Modifier.width(6.dp))
            Switch(autoRest, vm::setAutoRest)
        }
        Text(
            formatClock(remaining), Modifier.fillMaxWidth().padding(vertical = 8.dp),
            style = MaterialTheme.typography.displaySmall,
            color = if (rest.isRunning) GymColors.Orange else GymColors.TextPrimary, textAlign = TextAlign.Center
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(RestPresets) { _, seconds ->
                ChoicePill(stringResource(R.string.unit_sec_short, seconds), rest.durationSec == seconds, { vm.restSelect(seconds) })
            }
            item {
                ChoicePill(
                    if (rest.durationSec in RestPresets) stringResource(R.string.custom) else stringResource(R.string.unit_sec_short, rest.durationSec),
                    rest.durationSec !in RestPresets, { showCustom = true }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                rest.isRunning -> PrimaryButton(stringResource(R.string.action_pause), vm::restPause, Modifier.weight(1f), leadingIcon = Icons.Filled.Pause)
                rest.isPaused -> PrimaryButton(stringResource(R.string.action_resume), vm::restResume, Modifier.weight(1f), enabled = !session.isPaused, leadingIcon = Icons.Filled.PlayArrow)
                else -> PrimaryButton(stringResource(R.string.action_start), vm::restStart, Modifier.weight(1f), enabled = enabled, leadingIcon = Icons.Filled.PlayArrow)
            }
            SecondaryButton(
                stringResource(R.string.action_reset), vm::restReset, Modifier.weight(1f),
                enabled = rest.isRunning || rest.isPaused, leadingIcon = Icons.Filled.Refresh
            )
        }
    }

    if (showCustom) {
        var text by remember { mutableStateOf(rest.durationSec.toString()) }
        val value = text.toCountOrNull()
        AlertDialog(
            onDismissRequest = { showCustom = false },
            containerColor = GymColors.Card,
            title = { Text(stringResource(R.string.custom_rest_title)) },
            text = {
                CustomTextField(
                    text, { text = it.filter(Char::isDigit).take(4) }, stringResource(R.string.field_rest_sec),
                    errorText = if (value == null || value !in 5..3600) stringResource(R.string.custom_rest_range) else null,
                    keyboardType = KeyboardType.Number
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { value?.let { vm.restSelect(it) }; showCustom = false },
                    enabled = value != null && value in 5..3600
                ) { Text(stringResource(R.string.action_ok), color = GymColors.Orange) }
            },
            dismissButton = { TextButton(onClick = { showCustom = false }) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
        )
    }
}
