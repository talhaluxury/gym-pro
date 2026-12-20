package com.gympro.app.presentation.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.DumbbellArt
import com.gympro.app.presentation.components.GradientButton
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.IconBadge
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.WorkoutCategoryCard
import com.gympro.app.domain.model.PlanSummary
import com.gympro.app.presentation.screens.workout.InfoChip
import com.gympro.app.presentation.screens.workout.difficultyLabel
import com.gympro.app.presentation.screens.workout.goalText
import com.gympro.app.presentation.theme.GymColors

/** [key] matches ExerciseEntity.muscleGroup, so the exercise library can filter by it. */
enum class MuscleGroup(val key: String, @StringRes val labelRes: Int, val icon: ImageVector, val accent: Color) {
    CHEST("CHEST", R.string.muscle_chest, Icons.Filled.FitnessCenter, GymColors.Purple),
    BACK("BACK", R.string.muscle_back, Icons.Filled.Accessibility, GymColors.Orange),
    SHOULDERS("SHOULDERS", R.string.muscle_shoulders, Icons.Filled.AccessibilityNew, GymColors.PurpleLight),
    BICEPS("BICEPS", R.string.muscle_biceps, Icons.Filled.SportsGymnastics, GymColors.Success),
    TRICEPS("TRICEPS", R.string.muscle_triceps, Icons.Filled.SportsMartialArts, GymColors.Orange),
    FOREARMS("FOREARMS", R.string.muscle_forearms, Icons.Filled.PanTool, GymColors.PurpleLight),
    LEGS("LEGS", R.string.muscle_legs, Icons.Filled.DirectionsRun, GymColors.Purple),
    ABS("ABS", R.string.muscle_abs, Icons.Filled.SelfImprovement, GymColors.Success),
    CARDIO("CARDIO", R.string.muscle_cardio, Icons.Filled.MonitorHeart, Color(0xFFFF5B69)),
    FULL_BODY("FULL_BODY", R.string.muscle_full_body, Icons.Filled.Bolt, GymColors.Orange);

    companion object {
        fun fromKey(key: String?): MuscleGroup? = values().firstOrNull { it.key == key }
    }
}

@Composable
fun WorkoutScreen(
    onOpenLibrary: (muscleKey: String?) -> Unit,
    onOpenPlan: (Long) -> Unit,
    onCreateWorkout: () -> Unit,
    onOpenActiveWorkout: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenVideos: () -> Unit = {},
    onOpenRecovery: () -> Unit = {},
    onOpenCoach: () -> Unit = {},
    onOpenMuscleMap: () -> Unit = {},
    vm: WorkoutViewModel = hiltViewModel()
) {
    val level by vm.level.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val activeName by vm.activeWorkoutName.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column {
            GymTopBar(stringResource(R.string.nav_workout), Modifier.padding(0.dp))
            Text(stringResource(R.string.workout_subtitle), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.padding(horizontal = 24.dp))
        }

        // Premium hero = personal coach entry point (guided workout, beginner help, safety)
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF2A1B73), GymColors.Card)))
                .border(1.dp, GymColors.Purple.copy(alpha = 0.45f), androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.coach_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.coach_entry_body), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                    }
                    DumbbellArt(Modifier.size(88.dp))
                }
                GradientButton(stringResource(R.string.coach_start_workout), onOpenCoach, leadingIcon = Icons.Filled.PlayArrow)
            }
        }

        // Agent 10: muscle map (tap a muscle, see the exercises for it)
        GymSurfaceCard(onClick = onOpenMuscleMap) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconBadge(Icons.Filled.Accessibility, GymColors.Orange, badgeSize = 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.muscle_map_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.muscle_map_entry_body), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = GymColors.Orange)
            }
        }

        activeName?.let { name ->
            GymSurfaceCard(onClick = onOpenActiveWorkout) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconBadge(Icons.Filled.PlayArrow, GymColors.Orange, badgeSize = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.workout_in_progress), style = MaterialTheme.typography.titleMedium)
                        Text(name, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    }
                    Text(stringResource(R.string.resume_workout), color = GymColors.Orange, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction(Icons.Filled.History, stringResource(R.string.workout_history), onOpenHistory, Modifier.weight(1f))
            QuickAction(Icons.Filled.EmojiEvents, stringResource(R.string.personal_records), onOpenRecords, Modifier.weight(1f))
            QuickAction(Icons.Filled.CalendarMonth, stringResource(R.string.title_calendar), onOpenCalendar, Modifier.weight(1f))
        }
        // Agent 6 entry points
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction(Icons.Filled.OndemandVideo, stringResource(R.string.title_video_library), onOpenVideos, Modifier.weight(1f))
            QuickAction(Icons.Filled.SelfImprovement, stringResource(R.string.title_recovery), onOpenRecovery, Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.workout_training_level))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExperienceLevel.values().forEach { option ->
                    ChoicePill(stringResource(experienceLabel(option)), level == option, { vm.selectLevel(option) }, Modifier.weight(1f))
                }
            }
        }

        GymSurfaceCard(onClick = { onOpenLibrary(null) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconBadge(Icons.Filled.ViewList, GymColors.Orange, badgeSize = 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.title_exercise_library), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.workout_library_sub), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GymColors.TextSecondary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.workout_muscle_groups))
            MuscleGroup.values().toList().chunked(3).forEach { triple ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    triple.forEach { group ->
                        com.gympro.app.presentation.components.anatomy.MuscleGroupCard(
                            label = stringResource(group.labelRes),
                            groupKey = group.key,
                            accent = group.accent,
                            fallback = group.icon,
                            onClick = { onOpenLibrary(group.key) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    repeat(3 - triple.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // ---- my workouts (custom) ----
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                stringResource(R.string.my_workouts),
                actionLabel = stringResource(R.string.create_workout), onAction = onCreateWorkout
            )
            val mine = plans?.filter { it.isCustom }
            when {
                mine == null -> Unit
                mine.isEmpty() -> GymSurfaceCard {
                    EmptyState(
                        title = stringResource(R.string.no_custom_title), body = stringResource(R.string.no_custom_body),
                        icon = Icons.Filled.FitnessCenter, actionLabel = stringResource(R.string.create_workout), onAction = onCreateWorkout
                    )
                }
                else -> mine.forEach { PlanCard(it, onClick = { id -> onOpenPlan(id) }) }
            }
        }

        // ---- built-in programs, the user's training level first ----
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.workout_programs))
            val programs = plans?.filter { !it.isCustom }
                ?.sortedBy { if (it.difficulty == level.name) 0 else 1 }
            when {
                programs == null -> Unit
                programs.isEmpty() -> GymSurfaceCard {
                    EmptyState(
                        title = stringResource(R.string.workout_programs_empty_title),
                        body = stringResource(R.string.workout_programs_empty_body),
                        icon = Icons.Filled.FitnessCenter,
                        actionLabel = stringResource(R.string.title_exercise_library),
                        onAction = { onOpenLibrary(null) }
                    )
                }
                else -> programs.forEach { PlanCard(it, onClick = { id -> onOpenPlan(id) }) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GymSurfaceCard(modifier = modifier, onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IconBadge(icon, GymColors.PurpleLight)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = GymColors.TextSecondary)
        }
    }
}

@Composable
private fun PlanCard(plan: PlanSummary, onClick: (Long) -> Unit) {
    GymSurfaceCard(onClick = { onClick(plan.id) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium)
                plan.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary, maxLines = 2)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoChip(difficultyLabel(plan.difficulty), color = GymColors.Orange)
                    goalText(plan.goal)?.let { InfoChip(it) }
                    InfoChip(stringResource(R.string.days_per_week, plan.trainingDays))
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = GymColors.TextSecondary)
        }
    }
}
