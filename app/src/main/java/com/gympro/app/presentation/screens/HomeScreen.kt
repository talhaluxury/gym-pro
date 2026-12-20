package com.gympro.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.presentation.components.DashboardCard
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.ProgressRing
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.WeeklyBarChart
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/**
 * Everything the dashboard shows. Nullable fields mean "no data source yet" and render as an
 * empty state, never as an invented number. The Workout / Diet agents fill the nullable fields
 * from their repositories inside HomeViewModel.
 */
data class HomeUiState(
    val isLoading: Boolean = true,
    val userName: String? = null,
    val currentWeightKg: Float? = null,
    val targetWeightKg: Float? = null,
    val weeklyWorkoutGoal: Int? = null,
    val workoutsCompletedThisWeek: Int? = null,
    val todayCaloriesKcal: Int? = null,
    val todayProteinG: Int? = null,
    val todayWaterMl: Int? = null,
    val todayWorkoutName: String? = null,
    /** Seven values, oldest day first, ending today. */
    val weeklyActivity: List<Int>? = null
) {
    val hasTodayData: Boolean
        get() = todayCaloriesKcal != null || todayProteinG != null || todayWaterMl != null || todayWorkoutName != null
}

class HomeActions(
    val onOpenProfile: () -> Unit,
    val onOpenReminders: () -> Unit,
    val onOpenWorkout: () -> Unit,
    val onOpenDiet: () -> Unit,
    val onOpenProgress: () -> Unit,
    val onAddFood: () -> Unit,
    val onAddWater: () -> Unit,
    val onAddMeasurement: () -> Unit,
    val onOpenLibrary: () -> Unit = {},
    val onOpenMuscleMap: () -> Unit = {},
    val onOpenCoach: () -> Unit = {}
)

private const val NO_VALUE = "\u2014"

@Composable
fun HomeScreen(actions: HomeActions, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.isLoading) {
        LoadingState()
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val today = remember { LocalDate.now() }
    val dateText = remember(locale) { today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)) }
    val quotes = stringArrayResource(R.array.motivation_quotes)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        HomeHeader(state.userName, dateText, actions)
        HomeHero(state, actions)
        FeatureGrid(actions)
        DashboardGrid(state, actions)
        WeeklyActivityCard(state, today, locale)
        QuickActions(actions)
        TodaySummary(state, actions)
        MotivationCard(quotes[today.dayOfYear % quotes.size])
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HomeHeader(name: String?, dateText: String, actions: HomeActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(GymGradients.Primary)
                .clickable(role = Role.Button, onClick = actions.onOpenProfile),
            contentAlignment = Alignment.Center
        ) {
            val initial = name?.firstOrNull()?.uppercase()
            if (initial != null) {
                Text(initial, style = MaterialTheme.typography.titleLarge, color = Color.White)
            } else {
                Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.home_profile_cd), tint = Color.White)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (name != null) stringResource(R.string.home_greeting, name) else stringResource(R.string.home_greeting_generic),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
            Text(dateText, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, maxLines = 1)
        }
        IconButton(onClick = actions.onOpenReminders) {
            Icon(Icons.Outlined.Notifications, contentDescription = stringResource(R.string.home_reminders_cd))
        }
    }
}

@Composable
private fun HomeHero(state: HomeUiState, actions: HomeActions) {
    val goal = state.weeklyWorkoutGoal
    val done = state.workoutsCompletedThisWeek
    val progress = if (goal != null && goal > 0 && done != null) (done.toFloat() / goal).coerceIn(0f, 1f) else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1B73), Color(0xFF151D32))))
            .border(1.dp, GymColors.Purple.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.home_hero_tagline), style = MaterialTheme.typography.labelLarge, color = GymColors.PurpleLight)
                    Text(stringResource(R.string.home_completion_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (goal != null) stringResource(R.string.home_completion_goal, goal) else stringResource(R.string.home_completion_goal_unset),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymColors.TextSecondary
                    )
                }
                ProgressRing(progress = progress, diameter = 96.dp, strokeWidth = 10.dp, colors = listOf(GymColors.Orange, GymColors.Purple, GymColors.PurpleLight)) {
                    Text(
                        if (goal != null && done != null) stringResource(R.string.home_completion_of, done, goal) else NO_VALUE,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            com.gympro.app.presentation.components.GradientButton(
                text = stringResource(R.string.coach_start_workout),
                onClick = actions.onOpenWorkout,
                leadingIcon = Icons.Filled.PlayArrow
            )
        }
    }
}

@Composable
private fun FeatureGrid(actions: HomeActions) {
    val tiles = listOf(
        Triple(Icons.Filled.FitnessCenter, R.string.title_exercise_library, GymColors.Purple) to actions.onOpenLibrary,
        Triple(Icons.Filled.Accessibility, R.string.muscle_map_title, GymColors.Orange) to actions.onOpenMuscleMap,
        Triple(Icons.Filled.SupportAgent, R.string.coach_title, GymColors.PurpleLight) to actions.onOpenCoach,
        Triple(Icons.Filled.Restaurant, R.string.nav_diet, GymColors.Success) to actions.onOpenDiet
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (spec, click) ->
                    com.gympro.app.presentation.components.FeatureTile(
                        icon = spec.first, label = stringResource(spec.second), accent = spec.third, onClick = click,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

private class DashItem(
    val title: Int,
    val value: String,
    val unit: String?,
    val subtitle: String?,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

@Composable
private fun DashboardGrid(state: HomeUiState, actions: HomeActions) {
    val noData = stringResource(R.string.card_no_data)
    val kg = stringResource(R.string.unit_kg)
    val kcal = stringResource(R.string.unit_kcal)
    val g = stringResource(R.string.unit_g)
    val ml = stringResource(R.string.unit_ml)
    val items = listOf(
        DashItem(
            R.string.card_current_weight, state.currentWeightKg?.formatCompact() ?: NO_VALUE,
            if (state.currentWeightKg != null) kg else null, if (state.currentWeightKg == null) noData else null,
            Icons.Filled.MonitorWeight, GymColors.Purple, actions.onOpenProgress
        ),
        DashItem(
            R.string.card_target_weight, state.targetWeightKg?.formatCompact() ?: NO_VALUE,
            if (state.targetWeightKg != null) kg else null, if (state.targetWeightKg == null) noData else null,
            Icons.Filled.Flag, GymColors.Success, actions.onOpenProgress
        ),
        DashItem(
            R.string.card_daily_calories, state.todayCaloriesKcal?.toString() ?: NO_VALUE,
            if (state.todayCaloriesKcal != null) kcal else null, if (state.todayCaloriesKcal == null) noData else null,
            Icons.Filled.LocalFireDepartment, GymColors.Orange, actions.onOpenDiet
        ),
        DashItem(
            R.string.card_daily_protein, state.todayProteinG?.toString() ?: NO_VALUE,
            if (state.todayProteinG != null) g else null, if (state.todayProteinG == null) noData else null,
            Icons.Filled.Restaurant, GymColors.PurpleLight, actions.onOpenDiet
        ),
        DashItem(
            R.string.card_water_intake, state.todayWaterMl?.toString() ?: NO_VALUE,
            if (state.todayWaterMl != null) ml else null, if (state.todayWaterMl == null) noData else null,
            Icons.Filled.WaterDrop, Color(0xFF4FC3F7), actions.onOpenDiet
        ),
        DashItem(
            R.string.card_todays_workout, state.todayWorkoutName ?: NO_VALUE,
            null, if (state.todayWorkoutName == null) stringResource(R.string.card_nothing_planned) else null,
            Icons.Filled.FitnessCenter, GymColors.Orange, actions.onOpenWorkout
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { item ->
                    DashboardCard(
                        title = stringResource(item.title),
                        value = item.value,
                        icon = item.icon,
                        unit = item.unit,
                        subtitle = item.subtitle,
                        accent = item.accent,
                        onClick = item.onClick,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyActivityCard(state: HomeUiState, today: LocalDate, locale: java.util.Locale) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.home_weekly_activity))
        GymSurfaceCard {
            val activity = state.weeklyActivity
            if (activity == null || activity.size != 7) {
                EmptyState(
                    title = stringResource(R.string.home_weekly_empty_title),
                    body = stringResource(R.string.home_weekly_empty_body),
                    icon = Icons.Outlined.BarChart
                )
            } else {
                val labels = remember(locale, today) {
                    (6 downTo 0).map { offset ->
                        val day: DayOfWeek = today.minusDays(offset.toLong()).dayOfWeek
                        day.getDisplayName(TextStyle.SHORT, locale)
                    }
                }
                WeeklyBarChart(values = activity, labels = labels)
            }
        }
    }
}

@Composable
private fun QuickActions(actions: HomeActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.home_quick_actions))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction(Icons.Filled.FitnessCenter, R.string.qa_workout, GymColors.Purple, actions.onOpenWorkout, Modifier.weight(1f))
            QuickAction(Icons.Filled.Restaurant, R.string.qa_add_food, GymColors.Orange, actions.onAddFood, Modifier.weight(1f))
            QuickAction(Icons.Filled.WaterDrop, R.string.qa_add_water, Color(0xFF4FC3F7), actions.onAddWater, Modifier.weight(1f))
            QuickAction(Icons.Filled.Straighten, R.string.qa_measure, GymColors.Success, actions.onAddMeasurement, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: Int, accent: Color, onClick: () -> Unit, modifier: Modifier) {
    GymSurfaceCard(modifier = modifier, onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp, horizontal = 6.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.gympro.app.presentation.components.IconBadge(icon, accent)
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun TodaySummary(state: HomeUiState, actions: HomeActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.home_summary_title))
        GymSurfaceCard {
            if (!state.hasTodayData) {
                EmptyState(
                    title = stringResource(R.string.home_summary_empty_title),
                    body = stringResource(R.string.home_summary_empty_body),
                    icon = Icons.Filled.Bolt,
                    actionLabel = stringResource(R.string.home_browse_workouts),
                    onAction = actions.onOpenWorkout
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.todayCaloriesKcal?.let { SummaryLine(R.string.card_daily_calories, stringResource(R.string.unit_value_kcal, it.toString())) }
                    state.todayProteinG?.let { SummaryLine(R.string.card_daily_protein, stringResource(R.string.unit_value_g, it.toString())) }
                    state.todayWaterMl?.let { SummaryLine(R.string.card_water_intake, stringResource(R.string.unit_value_ml, it.toString())) }
                    state.todayWorkoutName?.let { SummaryLine(R.string.card_todays_workout, it) }
                }
            }
        }
    }
}

@Composable
private fun SummaryLine(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun MotivationCard(quote: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(GymGradients.Hero)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.home_motivation_title), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f))
            Text(quote, style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}
