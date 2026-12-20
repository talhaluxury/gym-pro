package com.gympro.app.presentation.screens.coach

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.gympro.app.R
import com.gympro.app.domain.logic.BeginnerGuide
import com.gympro.app.domain.logic.CoachLanguage
import com.gympro.app.domain.logic.CoachProgress
import com.gympro.app.domain.logic.CoachProgressCalculator
import com.gympro.app.domain.logic.EquipmentKind
import com.gympro.app.domain.logic.LoadSafety
import com.gympro.app.domain.logic.PerformedSet
import com.gympro.app.domain.logic.SafetyAdvisor
import com.gympro.app.domain.logic.SafetyLevel
import com.gympro.app.domain.logic.SymptomKind
import com.gympro.app.domain.model.ActiveSession
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.SessionExercise
import com.gympro.app.domain.model.SessionSet
import com.gympro.app.domain.model.TrackingType
import com.gympro.app.domain.model.VideoItem
import com.gympro.app.domain.model.VideoSource
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GradientButton
import com.gympro.app.presentation.components.ProgressRing
import com.gympro.app.presentation.components.anatomy.muscleInvolvement
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymProgressBar
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.screens.video.AddVideoLinkDialog
import com.gympro.app.presentation.screens.video.VideoAvailabilityChip
import com.gympro.app.presentation.screens.video.VideoThumbnail
import com.gympro.app.presentation.screens.workout.ActiveEvent
import com.gympro.app.presentation.screens.workout.ActiveUiState
import com.gympro.app.presentation.screens.workout.ActiveWorkoutViewModel
import com.gympro.app.presentation.screens.workout.BulletSection
import com.gympro.app.presentation.screens.workout.InfoChip
import com.gympro.app.presentation.screens.workout.RestAlert
import com.gympro.app.presentation.screens.workout.SetRow
import com.gympro.app.presentation.screens.workout.TechniqueExtras
import com.gympro.app.presentation.screens.workout.alternateName
import com.gympro.app.presentation.screens.workout.difficultyLabel
import com.gympro.app.presentation.screens.workout.displayName
import com.gympro.app.presentation.screens.workout.formatClock
import com.gympro.app.presentation.screens.workout.formatWeight
import com.gympro.app.presentation.screens.workout.muscleLabel
import com.gympro.app.presentation.screens.workout.targetSummary
import com.gympro.app.presentation.theme.GymColors
import java.net.URI

/**
 * Guided, one-exercise-at-a-time workout. The session itself (sets, weights, rest timer, pause) is the same Room-backed session
 * the normal active-workout screen uses, so it survives closing the app and can be resumed from either screen.
 */
@Composable
fun CoachSessionScreen(
    onExit: () -> Unit,
    onFinished: (sessionId: Long) -> Unit,
    onOpenExercise: (exerciseId: Long) -> Unit,
    onOpenVideo: (mediaId: Long) -> Unit,
    onOpenGuide: () -> Unit,
    vm: ActiveWorkoutViewModel = hiltViewModel(),
    extras: CoachExtrasViewModel = hiltViewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val beginner by extras.beginnerMode.collectAsStateWithLifecycle()
    val language by extras.language.collectAsStateWithLifecycle()
    val replace by extras.replace.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val snackbar = remember { SnackbarHostState() }
    val message = remember { mutableStateOf<Int?>(null) }
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var showSafety by remember { mutableStateOf(false) }

    // Keep the screen on so the rest timer and the current exercise stay visible between sets.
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
    LaunchedEffect(Unit) {
        extras.events.collect { e ->
            message.value = when (e) {
                CoachExtraEvent.Replaced -> R.string.coach_replaced
                CoachExtraEvent.ReplaceFailed -> R.string.coach_replace_failed
            }
        }
    }
    message.value?.let { res ->
        val text = stringResource(res)
        LaunchedEffect(res, text) { snackbar.showSnackbar(text); message.value = null }
    }

    val session = state.session
    val requestFinish: () -> Unit = {
        val s = state.session
        if (s != null) {
            val unfinished = s.exercises.flatMap { it.sets }.any { !it.isCompleted && !it.isSkipped }
            if (unfinished) confirmFinish = true else vm.finish()
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            state.loading -> LoadingState()
            session == null -> Column(Modifier.fillMaxSize()) {
                GymTopBar(stringResource(R.string.coach_title), onBack = onExit)
                EmptyState(
                    stringResource(R.string.no_active_workout), stringResource(R.string.no_active_workout_body),
                    Icons.Filled.Flag, actionLabel = stringResource(R.string.action_back), onAction = onExit
                )
            }
            else -> CoachContent(
                state = state, session = session, vm = vm, extras = extras,
                beginner = beginner, language = language,
                onBack = onExit, onFinish = requestFinish, onCancel = { confirmCancel = true },
                onReport = { showSafety = true },
                onOpenExercise = onOpenExercise, onOpenVideo = onOpenVideo, onOpenGuide = onOpenGuide
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (session != null && replace.open) {
        val current = session.exercises.firstOrNull { it.order == session.currentExerciseOrder }
        ReplaceDialog(
            state = replace,
            onDismiss = extras::closeReplace,
            onToggleEquipment = extras::toggleEquipment,
            onClearEquipment = extras::clearEquipment,
            onBeginnerOnly = extras::setBeginnerFriendlyOnly,
            onViewDemo = onOpenExercise,
            onReplace = { id -> if (current != null) extras.confirmReplace(session.id, id) }
        )
    }
    if (session != null && showSafety) {
        val current = session.exercises.firstOrNull { it.order == session.currentExerciseOrder }
        SafetyDialog(
            canSkip = current != null && !(current.isSkipped && current.completedSets == 0) && current.completedSets == 0,
            isPaused = session.isPaused,
            onDismiss = { showSafety = false },
            onSkip = { current?.let(vm::toggleSkip); showSafety = false },
            onPause = { vm.togglePause(); showSafety = false },
            onEnd = {
                showSafety = false
                if (session.completedSetCount > 0) requestFinish() else confirmCancel = true
            }
        )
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

// ------------------------------------------------------------------ main content

@Composable
private fun CoachContent(
    state: ActiveUiState, session: ActiveSession, vm: ActiveWorkoutViewModel, extras: CoachExtrasViewModel,
    beginner: Boolean, language: CoachLanguage,
    onBack: () -> Unit, onFinish: () -> Unit, onCancel: () -> Unit, onReport: () -> Unit,
    onOpenExercise: (Long) -> Unit, onOpenVideo: (Long) -> Unit, onOpenGuide: () -> Unit
) {
    val current = state.current
    val progress = CoachProgressCalculator.compute(session)
    val isLast = state.currentIndex >= session.exercises.lastIndex

    Column(Modifier.fillMaxSize()) {
        GymTopBar(session.name, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderCard(session, state.now, progress, onTogglePause = vm::togglePause)

            // ---- step indicator ----
            Text(
                stringResource(R.string.coach_step_fmt, state.currentIndex + 1, session.exercises.size),
                style = MaterialTheme.typography.labelLarge, color = GymColors.TextSecondary
            )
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
                AnimatedContent(
                    targetState = current,
                    contentKey = { it.order },
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "coachExercise"
                ) { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ExerciseStep(
                            state = state, session = session, item = item, vm = vm, extras = extras,
                            beginner = beginner, language = language, onReport = onReport,
                            onOpenExercise = onOpenExercise, onOpenVideo = onOpenVideo, onOpenGuide = onOpenGuide
                        )
                    }
                }
            }

            RestCard(session, state.now, state.autoRest, vm)

            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel_workout), color = GymColors.Error)
            }
            Spacer(Modifier.height(8.dp))
        }

        // ---- fixed navigation: Previous / Next (Finish on the last exercise) ----
        val upNext = session.exercises.getOrNull(state.currentIndex + 1)?.exercise
        Column(Modifier.fillMaxWidth().background(GymColors.Background).padding(horizontal = 20.dp, vertical = 10.dp)) {
            if (upNext != null) {
                Text(
                    stringResource(R.string.coach_up_next_fmt, upNext.displayName()),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
            }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryButton(stringResource(R.string.previous_exercise), vm::prev, Modifier.weight(1f), enabled = state.currentIndex > 0)
            if (isLast) {
                PrimaryButton(
                    stringResource(R.string.finish_workout), onFinish, Modifier.weight(1f),
                    enabled = session.completedSetCount > 0, leadingIcon = Icons.Filled.Flag
                )
            } else {
                PrimaryButton(stringResource(R.string.next_exercise), vm::next, Modifier.weight(1f))
            }
        }
        }
    }
}

@Composable
private fun SessionHero(exercise: Exercise, item: SessionExercise, first: SessionSet?) {
    val inv = remember(exercise.id, exercise.slug, exercise.muscleGroup, exercise.secondaryMuscles) {
        exercise.muscleInvolvement()
    }
    val total = item.sets.size.coerceAtLeast(1)
    val setNo = (item.completedSets + 1).coerceAtMost(total)
    GymSurfaceCard(borderColor = GymColors.Purple.copy(alpha = 0.45f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(width = 96.dp, height = 124.dp).clip(RoundedCornerShape(16.dp)).background(GymColors.Background.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                com.gympro.app.presentation.components.anatomy.AnatomyView(
                    side = inv.preferredSide(), primary = inv.primary, secondary = inv.secondary,
                    description = "", modifier = Modifier.height(116.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(50)).background(GymColors.Purple).padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("$setNo/$total", style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White)
                    }
                    Text(stringResource(R.string.coach_set_x_of_y, setNo, total), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                }
                Text(exercise.displayName(), style = MaterialTheme.typography.titleLarge)
                if (first != null) {
                    val kg = first.targetWeightKg?.takeIf { it > 0f }
                    Text(
                        targetSummary(exercise, item.sets.size, first.targetReps) + (if (kg != null) " · ${formatWeight(kg)} ${stringResource(R.string.unit_kg)}" else ""),
                        style = MaterialTheme.typography.titleMedium, color = GymColors.Orange
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderCard(session: ActiveSession, now: Long, progress: CoachProgress, onTogglePause: () -> Unit) {
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(formatClock(session.elapsedMs(now) / 1000), style = MaterialTheme.typography.headlineMedium, color = GymColors.Orange)
                Text(
                    if (session.isPaused) stringResource(R.string.workout_paused)
                    else stringResource(R.string.coach_sets_and_left, progress.completedSets, progress.totalSets, progress.estimatedRemainingMinutes),
                    style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                )
            }
            SecondaryButton(
                stringResource(if (session.isPaused) R.string.action_resume else R.string.action_pause),
                onTogglePause, Modifier.width(150.dp),
                leadingIcon = if (session.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause
            )
        }
        Spacer(Modifier.height(10.dp))
        GymProgressBar(progress = progress.fraction, color = GymColors.Purple)
    }
}

// ------------------------------------------------------------------ one exercise

private data class PendingJump(val set: SessionSet, val reps: Int?, val weightKg: Float?, val durationSec: Int?)

@Composable
private fun ExerciseStep(
    state: ActiveUiState, session: ActiveSession, item: SessionExercise, vm: ActiveWorkoutViewModel, extras: CoachExtrasViewModel,
    beginner: Boolean, language: CoachLanguage, onReport: () -> Unit,
    onOpenExercise: (Long) -> Unit, onOpenVideo: (Long) -> Unit, onOpenGuide: () -> Unit
) {
    val exercise = item.exercise
    val timed = exercise.trackingType == TrackingType.DURATION
    val first = item.sets.firstOrNull()
    val prev = state.previous?.takeIf { it.exerciseId == exercise.id }
    val lastSession = prev?.sessions?.firstOrNull()
    val previousBest = prev?.sessions?.flatMap { it.sets }?.maxOfOrNull { it.weightKg }
    var showTechnique by remember(exercise.id) { mutableStateOf(item.completedSets == 0) }
    var pendingJump by remember(exercise.id) { mutableStateOf<PendingJump?>(null) }

    SessionHero(exercise, item, first)
    ExerciseMedia(exercise)
    CoachVideoCard(exercise, extras, onOpenVideo)
    // Agent 10: which muscles this exercise trains (front/back diagram, English + Urdu names)
    com.gympro.app.presentation.components.anatomy.MuscleAnatomyCard(exercise, diagramHeight = 220.dp)

    // ---- title and targets ----
    GymSurfaceCard {
        Text(exercise.displayName(), style = MaterialTheme.typography.titleLarge)
        exercise.alternateName()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip(muscleLabel(exercise.muscleGroup))
            InfoChip(difficultyLabel(exercise.difficulty), color = GymColors.TextSecondary)
        }
        if (first != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.target_fmt, targetSummary(exercise, item.sets.size, first.targetReps)),
                style = MaterialTheme.typography.titleMedium, color = GymColors.Orange
            )
            Text(
                stringResource(R.string.coach_rest_between, first.restSeconds),
                style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
            )
        }
        TextButton(onClick = { onOpenExercise(exercise.id) }) {
            Text(stringResource(R.string.coach_full_details), color = GymColors.Orange)
        }
    }

    if (beginner) {
        BeginnerCard(exercise, item, language, onLanguage = extras::setLanguage, onOpenGuide = onOpenGuide)
    }

    // ---- technique ----
    GymSurfaceCard {
        Row(Modifier.fillMaxWidth().clickable { showTechnique = !showTechnique }, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.coach_technique), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                stringResource(if (showTechnique) R.string.hide_instructions else R.string.show_instructions),
                style = MaterialTheme.typography.labelLarge, color = GymColors.Orange
            )
        }
        if (showTechnique) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BulletSection(stringResource(R.string.exercise_instructions), exercise.instructions, numbered = true)
                BulletSection(stringResource(R.string.exercise_form), exercise.formGuidance, accent = GymColors.Success)
                BulletSection(stringResource(R.string.exercise_mistakes), exercise.commonMistakes, accent = GymColors.Error)
                TechniqueExtras(exercise)
            }
        }
    }

    // ---- sets ----
    GymSurfaceCard {
        Text(stringResource(R.string.coach_log_sets), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.sets_done, item.completedSets, item.sets.size),
            style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
        )
        Spacer(Modifier.height(6.dp))
        if (item.isSkipped && item.completedSets == 0) {
            Text(stringResource(R.string.exercise_skipped), color = GymColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        item.sets.forEachIndexed { i, set ->
            SetRow(
                set = set, exercise = exercise, draftVersion = state.draftVersion,
                previousText = if (timed) null else lastSession?.sets?.getOrNull(i)?.let(::previousLabel),
                enabled = !session.isPaused && !(item.isSkipped && !set.isCompleted),
                canRemove = !set.isCompleted && item.sets.size > 1,
                onDraft = { r, w, d -> vm.saveDraft(set.id, r, w, d) },
                onComplete = { r, w, d ->
                    // A much heavier weight than ever lifted before: ask first, but never block the set.
                    if (!timed && LoadSafety.isBigJump(w, previousBest)) pendingJump = PendingJump(set, r, w, d)
                    else vm.completeSet(set, r, w, d)
                },
                onUndo = { vm.undoSet(set.id) },
                onRemove = { vm.removeSet(set.id) }
            )
        }
        Spacer(Modifier.height(6.dp))
        SecondaryButton(
            stringResource(R.string.add_set), { vm.addSet(item.order) }, leadingIcon = Icons.Filled.Add, enabled = !session.isPaused
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                stringResource(if (item.isSkipped && item.completedSets == 0) R.string.restore_exercise else R.string.skip_exercise),
                { vm.toggleSkip(item) }, Modifier.weight(1f), leadingIcon = Icons.Filled.SkipNext, enabled = !session.isPaused
            )
            SecondaryButton(
                stringResource(R.string.coach_replace), {
                    extras.openReplace(exercise, item.order, session.exercises.map { it.exercise.id }.toSet())
                }, Modifier.weight(1f), leadingIcon = Icons.Filled.SwapHoriz, enabled = item.completedSets == 0 && !session.isPaused
            )
        }
        if (item.completedSets > 0) {
            Text(
                stringResource(R.string.coach_replace_locked),
                style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, modifier = Modifier.padding(top = 6.dp)
            )
        }
    }

    // ---- safety ----
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.HealthAndSafety, null, tint = GymColors.Success)
            Text(stringResource(R.string.coach_safety_tips), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        val tips = listOf(
            stringResource(R.string.coach_tip_weight), stringResource(R.string.coach_tip_form),
            stringResource(R.string.coach_tip_pain), stringResource(R.string.coach_tip_breath)
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tips.forEach { tip ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = GymColors.Success)
                    Text(tip, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.coach_report_symptom), onReport, leadingIcon = Icons.Filled.Warning)
    }

    pendingJump?.let { jump ->
        ConfirmationDialog(
            stringResource(R.string.coach_jump_title),
            stringResource(R.string.coach_jump_body, formatWeight(jump.weightKg), formatWeight(previousBest)),
            stringResource(R.string.coach_jump_confirm), stringResource(R.string.coach_jump_change),
            onConfirm = { vm.completeSet(jump.set, jump.reps, jump.weightKg, jump.durationSec); pendingJump = null },
            onDismiss = { pendingJump = null }
        )
    }
}

private fun previousLabel(p: PerformedSet): String = if (p.weightKg > 0f) "${formatWeight(p.weightKg)}×${p.reps}" else "${p.reps}"

// ------------------------------------------------------------------ image and video

@Composable
private fun ExerciseMedia(exercise: Exercise) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape).background(GymColors.Card),
        contentAlignment = Alignment.Center
    ) {
        val uri = exercise.mediaUri?.takeIf { it.isNotBlank() }
        if (uri == null) {
            ImageUnavailable()
        } else {
            SubcomposeAsyncImage(
                model = uri, contentDescription = exercise.displayName(), contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp) } },
                error = { ImageUnavailable() }
            )
        }
    }
}

@Composable
private fun ImageUnavailable() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.ImageNotSupported, null, tint = GymColors.TextSecondary, modifier = Modifier.size(32.dp))
        Text(stringResource(R.string.coach_image_unavailable), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun CoachVideoCard(exercise: Exercise, extras: CoachExtrasViewModel, onOpenVideo: (Long) -> Unit) {
    val videos by remember(exercise.id) { extras.videosFor(exercise.id) }.collectAsStateWithLifecycle(initialValue = null)
    var showAdd by remember { mutableStateOf(false) }

    GymSurfaceCard {
        Text(stringResource(R.string.exercise_video_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        val list = videos
        when {
            list == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.coach_video_loading), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            }
            list.isEmpty() -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.VideocamOff, null, tint = GymColors.TextSecondary)
                    Text(stringResource(R.string.coach_video_unavailable), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                }
                TextButton(onClick = { showAdd = true }) { Text(stringResource(R.string.video_add_link), color = GymColors.Orange) }
            }
            else -> list.forEach { v -> VideoRow(v, exercise, onOpenVideo) }
        }
    }
    if (showAdd) AddVideoLinkDialog(exerciseId = exercise.id, onDismiss = { showAdd = false })
}

@Composable
private fun VideoRow(video: VideoItem, exercise: Exercise, onOpenVideo: (Long) -> Unit) {
    val title = video.title?.takeIf { it.isNotBlank() } ?: exercise.name
    val host = remember(video.videoUrl) { runCatching { URI(video.videoUrl).host }.getOrNull().orEmpty() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        VideoThumbnail(video, Modifier.width(120.dp).aspectRatio(16f / 9f).clickable { onOpenVideo(video.mediaId) })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            Text(
                if (video.source == VideoSource.USER) stringResource(R.string.coach_video_source_you, host)
                else stringResource(R.string.coach_video_source, host),
                style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 1
            )
            VideoAvailabilityChip(video)
            PrimaryButton(stringResource(R.string.video_watch), { onOpenVideo(video.mediaId) }, leadingIcon = Icons.Filled.PlayArrow)
        }
    }
}

// ------------------------------------------------------------------ beginner coach

@Composable
private fun BeginnerCard(
    exercise: Exercise, item: SessionExercise, language: CoachLanguage,
    onLanguage: (CoachLanguage) -> Unit, onOpenGuide: () -> Unit
) {
    val first = item.sets.firstOrNull()
    GymSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.School, null, tint = GymColors.PurpleLight)
            Text(stringResource(R.string.coach_beginner_tips), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill(stringResource(R.string.coach_lang_english), language == CoachLanguage.ENGLISH, { onLanguage(CoachLanguage.ENGLISH) }, Modifier.weight(1f))
            ChoicePill(stringResource(R.string.coach_lang_urdu), language == CoachLanguage.URDU, { onLanguage(CoachLanguage.URDU) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(BeginnerGuide.cueFor(exercise.muscleGroup).get(language), style = MaterialTheme.typography.bodyMedium)
        if (first != null) {
            Spacer(Modifier.height(8.dp))
            val explainer =
                if (exercise.trackingType == TrackingType.DURATION) BeginnerGuide.timedExplainer
                else BeginnerGuide.targetExplainer(item.sets.size, first.targetReps)
            Text(explainer.get(language), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        }
        TextButton(onClick = onOpenGuide) { Text(stringResource(R.string.coach_open_beginner_guide), color = GymColors.Orange) }
    }
}

// ------------------------------------------------------------------ rest timer

@Composable
private fun RestCard(session: ActiveSession, now: Long, autoRest: Boolean, vm: ActiveWorkoutViewModel) {
    val rest = session.rest
    val remainingMs = rest.remainingMs(now)
    val remaining = (remainingMs + 999) / 1000
    val active = rest.isRunning || rest.isPaused
    val fraction = if (active && rest.durationSec > 0) (remainingMs / (rest.durationSec * 1000f)).coerceIn(0f, 1f) else 0f

    GymSurfaceCard(borderColor = GymColors.Orange.copy(alpha = 0.35f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Timer, null, tint = GymColors.Orange)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.rest_timer), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.auto_rest), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            Spacer(Modifier.width(6.dp))
            Switch(autoRest, vm::setAutoRest)
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProgressRing(
                progress = fraction, diameter = 132.dp, strokeWidth = 11.dp,
                colors = listOf(GymColors.Orange, androidx.compose.ui.graphics.Color(0xFFFFC857), GymColors.Orange)
            ) {
                Text(
                    formatClock(remaining),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (rest.isRunning) GymColors.Orange else GymColors.TextPrimary, maxLines = 1
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    rest.isRunning -> GradientButton(stringResource(R.string.action_pause), vm::restPause, leadingIcon = Icons.Filled.Pause)
                    rest.isPaused -> GradientButton(
                        stringResource(R.string.action_resume), vm::restResume,
                        enabled = !session.isPaused, leadingIcon = Icons.Filled.PlayArrow
                    )
                    else -> GradientButton(
                        stringResource(R.string.action_start), vm::restStart,
                        enabled = !session.isPaused, leadingIcon = Icons.Filled.PlayArrow
                    )
                }
                PrimaryButton(stringResource(R.string.coach_skip_rest), vm::restReset, enabled = active, leadingIcon = Icons.Filled.SkipNext)
            }
        }
        if (!active) {
            Text(
                stringResource(R.string.coach_rest_hint), style = MaterialTheme.typography.bodySmall,
                color = GymColors.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ------------------------------------------------------------------ replace exercise

@Composable
private fun ReplaceDialog(
    state: ReplaceUiState,
    onDismiss: () -> Unit,
    onToggleEquipment: (EquipmentKind) -> Unit,
    onClearEquipment: () -> Unit,
    onBeginnerOnly: (Boolean) -> Unit,
    onViewDemo: (Long) -> Unit,
    onReplace: (Long) -> Unit
) {
    val current = state.current ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = { Text(stringResource(R.string.coach_replace_title)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.coach_replace_body, current.displayName(), muscleLabel(current.muscleGroup)),
                    style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary
                )
                Text(stringResource(R.string.coach_equipment_filter), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { ChoicePill(stringResource(R.string.coach_equip_any), state.options.equipment.isEmpty(), onClearEquipment) }
                    EquipmentKind.values().filter { it != EquipmentKind.OTHER }.forEach { kind ->
                        item(key = kind.name) {
                            ChoicePill(equipmentLabel(kind), kind in state.options.equipment, { onToggleEquipment(kind) })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.coach_beginner_only), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(state.options.beginnerFriendlyOnly, onBeginnerOnly)
                }
                if (state.candidates.isEmpty()) {
                    Text(stringResource(R.string.coach_no_alternatives), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                }
                state.candidates.forEach { e -> CandidateRow(e, onViewDemo, onReplace) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    )
}

@Composable
private fun CandidateRow(e: Exercise, onViewDemo: (Long) -> Unit, onReplace: (Long) -> Unit) {
    GymSurfaceCard(contentPadding = PaddingValues(12.dp)) {
        Text(e.displayName(), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoChip(difficultyLabel(e.difficulty), color = GymColors.TextSecondary)
            e.equipment?.takeIf { it.isNotBlank() }?.let { InfoChip(it, color = GymColors.PurpleLight) }
        }
        Text(
            stringResource(R.string.target_fmt, "${e.recommendedSets} × ${e.recommendedReps}"),
            style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, modifier = Modifier.padding(top = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            TextButton(onClick = { onViewDemo(e.id) }) { Text(stringResource(R.string.coach_view_demo), color = GymColors.PurpleLight) }
            TextButton(onClick = { onReplace(e.id) }) { Text(stringResource(R.string.coach_use_this), color = GymColors.Orange) }
        }
    }
}

@Composable
private fun equipmentLabel(kind: EquipmentKind): String = stringResource(
    when (kind) {
        EquipmentKind.BODYWEIGHT -> R.string.coach_equip_bodyweight
        EquipmentKind.DUMBBELL -> R.string.coach_equip_dumbbell
        EquipmentKind.BARBELL -> R.string.coach_equip_barbell
        EquipmentKind.MACHINE -> R.string.coach_equip_machine
        EquipmentKind.OTHER -> R.string.coach_equip_other
    }
)

// ------------------------------------------------------------------ safety dialog

@Composable
private fun SafetyDialog(
    canSkip: Boolean,
    isPaused: Boolean,
    onDismiss: () -> Unit,
    onSkip: () -> Unit,
    onPause: () -> Unit,
    onEnd: () -> Unit
) {
    var symptom by remember { mutableStateOf<SymptomKind?>(null) }
    val picked = symptom
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Card,
        title = {
            Text(
                if (picked == null) stringResource(R.string.coach_symptom_title)
                else when (SafetyAdvisor.levelFor(picked)) {
                    SafetyLevel.STOP_EXERCISE -> stringResource(R.string.coach_advice_stop_exercise_title)
                    SafetyLevel.STOP_WORKOUT -> stringResource(R.string.coach_advice_stop_workout_title)
                    SafetyLevel.GET_HELP -> stringResource(R.string.coach_advice_help_title)
                }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (picked == null) {
                    Text(stringResource(R.string.coach_symptom_body), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                    SymptomKind.values().forEach { kind ->
                        SecondaryButton(symptomLabel(kind), { symptom = kind })
                    }
                } else {
                    Text(
                        stringResource(
                            when (SafetyAdvisor.levelFor(picked)) {
                                SafetyLevel.STOP_EXERCISE -> R.string.coach_advice_stop_exercise_body
                                SafetyLevel.STOP_WORKOUT -> R.string.coach_advice_stop_workout_body
                                SafetyLevel.GET_HELP -> R.string.coach_advice_help_body
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(stringResource(R.string.coach_not_medical), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    val level = SafetyAdvisor.levelFor(picked)
                    if (level == SafetyLevel.STOP_EXERCISE && canSkip) {
                        PrimaryButton(stringResource(R.string.skip_exercise), onSkip, leadingIcon = Icons.Filled.SkipNext)
                    }
                    if (!isPaused) {
                        if (level == SafetyLevel.STOP_EXERCISE) SecondaryButton(stringResource(R.string.action_pause), onPause, leadingIcon = Icons.Filled.Pause)
                        else PrimaryButton(stringResource(R.string.action_pause), onPause, leadingIcon = Icons.Filled.Pause)
                    }
                    if (level != SafetyLevel.STOP_EXERCISE) {
                        SecondaryButton(stringResource(R.string.coach_end_workout), onEnd, leadingIcon = Icons.Filled.Flag)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_safety_close), color = GymColors.TextSecondary) } }
    )
}

@Composable
private fun symptomLabel(kind: SymptomKind): String = stringResource(
    when (kind) {
        SymptomKind.PAIN -> R.string.coach_symptom_pain
        SymptomKind.DIZZINESS -> R.string.coach_symptom_dizzy
        SymptomKind.CHEST_OR_BREATHING -> R.string.coach_symptom_chest
        SymptomKind.OTHER_UNUSUAL -> R.string.coach_symptom_other
    }
)
