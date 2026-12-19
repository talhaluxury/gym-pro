package com.gympro.app.presentation.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.TimelineCategory
import com.gympro.app.domain.model.TimelineEvent
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.TargetBarChart
import com.gympro.app.presentation.screens.nutrition.isUrdu
import com.gympro.app.presentation.theme.GymColors
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------------------------------------------------------------
// Charts
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun ProgressChartsScreen(onBack: () -> Unit, vm: ProgressChartsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    if (!s.loaded) { LoadingState(); return }
    val dateFormat = rememberDateFormatter()
    val units = s.units
    val locale: Locale = LocalConfiguration.current.locales[0]

    ProgressPage(stringResource(R.string.charts_title), onBack) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ChartTab.values().toList()) { tab ->
                ChoicePill(stringResource(tab.labelRes()), s.tab == tab, { vm.selectTab(tab) })
            }
        }
        when (s.tab) {
            ChartTab.WEIGHT -> {
                RangePills(s.range, ChartRange.values().toList(), vm::selectRange)
                GymSurfaceCard {
                    if (s.weightPoints.size < 2) {
                        EmptyState(stringResource(R.string.progress_chart_empty_title), stringResource(R.string.chart_need_two_weights), Icons.Filled.MonitorWeight)
                    } else {
                        val unit = weightUnitLabel(units.weight)
                        DateLineChart(
                            series = listOf(LineSeries(stringResource(R.string.weight_title), GymColors.Orange,
                                s.weightPoints.map { it.copy(value = UnitConverter.kgToDisplay(it.value, units.weight)) })),
                            formatValue = { NumberFormats.decimal1(it) + " " + unit },
                            formatDate = dateFormat
                        )
                    }
                }
            }
            ChartTab.MEASUREMENTS -> {
                RangePills(s.range, ChartRange.values().toList(), vm::selectRange)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MeasurementChartGroup.values().toList()) { g ->
                        ChoicePill(stringResource(g.labelRes()), s.group == g, { vm.selectGroup(g) })
                    }
                }
                val palette = listOf(GymColors.Orange, GymColors.Purple, GymColors.Success, Color(0xFF4FC3F7))
                val drawable = s.measurementSeries.filter { it.points.isNotEmpty() }
                GymSurfaceCard {
                    if (drawable.none { it.points.size >= 2 }) {
                        EmptyState(stringResource(R.string.progress_chart_empty_title), stringResource(R.string.chart_need_two_measurements), Icons.Filled.Straighten)
                    } else {
                        val unit = lengthUnitLabel(units.length)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateLineChart(
                                series = drawable.mapIndexed { i, ser ->
                                    LineSeries(
                                        stringResource(measurementLabelForKey(ser.key)), palette[i % palette.size],
                                        ser.points.map { it.copy(value = UnitConverter.cmToDisplay(it.value, units.length)) }
                                    )
                                },
                                formatValue = { NumberFormats.decimal1(it) + " " + unit },
                                formatDate = dateFormat
                            )
                            if (drawable.size > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    drawable.forEachIndexed { i, ser ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(Modifier.size(10.dp).background(palette[i % palette.size], CircleShape))
                                            Text(stringResource(measurementLabelForKey(ser.key)), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ChartTab.NUTRITION -> {
                RangePills(s.nutritionRange, listOf(ChartRange.D7, ChartRange.D30, ChartRange.D90), vm::selectNutritionRange)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(stringResource(R.string.chart_calories), s.metric == NutritionMetric.CALORIES, { vm.selectMetric(NutritionMetric.CALORIES) }, Modifier.weight(1f))
                    ChoicePill(stringResource(R.string.chart_protein), s.metric == NutritionMetric.PROTEIN, { vm.selectMetric(NutritionMetric.PROTEIN) }, Modifier.weight(1f))
                }
                val values = s.nutritionDays.map { if (s.metric == NutritionMetric.CALORIES) it.calories else it.proteinG }
                val logged = values.count { it != null }
                GymSurfaceCard {
                    if (logged == 0) {
                        EmptyState(stringResource(R.string.progress_chart_empty_title), stringResource(R.string.chart_no_nutrition), Icons.Filled.QueryStats)
                    } else {
                        val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
                        // Long ranges would crowd the labels: only first, middle and last day are named.
                        val labels = s.nutritionDays.mapIndexed { i, d ->
                            if (s.nutritionDays.size <= 8 || i == 0 || i == s.nutritionDays.lastIndex || i == s.nutritionDays.size / 2)
                                dayFmt.format(LocalDate.ofEpochDay(d.epochDay)) else ""
                        }
                        val target = (if (s.metric == NutritionMetric.CALORIES) s.calorieTarget else s.proteinTarget)?.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TargetBarChart(values, labels, target = target, barColor = if (s.metric == NutritionMetric.CALORIES) GymColors.Orange else GymColors.Purple)
                            val avg = values.filterNotNull().average().toFloat()
                            val unit = stringResource(if (s.metric == NutritionMetric.CALORIES) R.string.unit_kcal else R.string.unit_g)
                            Text(stringResource(R.string.chart_avg_logged, NumberFormats.decimal1(avg) + " " + unit, logged), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.chart_blank_days_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        }
                    }
                }
            }
            ChartTab.WORKOUT -> {
                RangePills(s.range, ChartRange.values().toList(), vm::selectRange)
                GymSurfaceCard {
                    if (s.sessionsInRange == 0) {
                        EmptyState(stringResource(R.string.progress_chart_empty_title), stringResource(R.string.chart_no_workouts), Icons.Filled.FitnessCenter)
                    } else {
                        val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
                        val labels = s.weekStarts.mapIndexed { i, d ->
                            if (s.weekStarts.size <= 8 || i == 0 || i == s.weekStarts.lastIndex || i == s.weekStarts.size / 2)
                                dayFmt.format(LocalDate.ofEpochDay(d)) else ""
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TargetBarChart(s.weeklySessions.map { it.toFloat() }, labels, barColor = GymColors.Purple)
                            Text(stringResource(R.string.chart_sessions_total, s.sessionsInRange), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.chart_weeks_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

private fun ChartTab.labelRes(): Int = when (this) {
    ChartTab.WEIGHT -> R.string.chart_tab_weight
    ChartTab.MEASUREMENTS -> R.string.chart_tab_measurements
    ChartTab.NUTRITION -> R.string.chart_tab_nutrition
    ChartTab.WORKOUT -> R.string.chart_tab_workouts
}

private fun measurementLabelForKey(key: String): Int =
    runCatching { com.gympro.app.domain.model.MeasurementField.valueOf(key).labelRes() }.getOrDefault(R.string.meas_waist)

@Composable
private fun RangePills(selected: ChartRange, options: List<ChartRange>, onSelect: (ChartRange) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { r -> ChoicePill(stringResource(r.labelRes()), selected == r, { onSelect(r) }) }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Timeline
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun ProgressTimelineScreen(onBack: () -> Unit, vm: ProgressTimelineViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val locale: Locale = LocalConfiguration.current.locales[0]
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val urdu = isUrdu()
    if (!s.loaded) { LoadingState(); return }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.timeline_title), onBack = onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ChoicePill(stringResource(R.string.timeline_cat_all), s.categories.isEmpty(), { vm.clear() }) }
            items(TimelineCategory.values().toList()) { c ->
                ChoicePill(stringResource(c.labelRes()), c in s.categories, { vm.toggle(c) })
            }
        }
        if (s.events.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyState(stringResource(R.string.timeline_empty_title), stringResource(R.string.timeline_empty_body), Icons.Filled.Timeline)
            }
            return@Column
        }
        val zone = remember { ZoneId.systemDefault() }
        val grouped = remember(s.events) {
            s.events.groupBy { YearMonth.from(Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate()) }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            grouped.forEach { (month, events) ->
                item(key = "m-$month") { SectionHeader(monthFormat.format(month)) }
                items(events, key = { it.key }) { e ->
                    val date = dayFormat.format(Instant.ofEpochMilli(e.at).atZone(zone).toLocalDate())
                    val (icon, title, detail) = describe(e, s, urdu)
                    GymSurfaceCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = GymColors.Orange, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                            }
                            Text(date, style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

private data class EventText(val icon: ImageVector, val title: String, val detail: String?)

@Composable
private fun describe(e: TimelineEvent, s: TimelineUiState, urdu: Boolean): EventText {
    val units = s.units
    val w = weightUnitLabel(units.weight)
    val l = lengthUnitLabel(units.length)
    return when (e) {
        is TimelineEvent.WeightLogged -> EventText(
            Icons.Filled.MonitorWeight,
            stringResource(R.string.timeline_weight, NumberFormats.weight(e.entry.weightKg, units.weight) + " " + w),
            e.changeFromPreviousKg?.let { stringResource(R.string.timeline_weight_change, NumberFormats.signed1(UnitConverter.kgToDisplay(it, units.weight)) + " " + w) } ?: e.entry.note
        )
        is TimelineEvent.MeasurementLogged -> {
            val vals = e.measurement.values
            val parts = ArrayList<String>()
            for ((f, cm) in vals.entries.take(3)) parts += stringResource(f.labelRes()) + " " + NumberFormats.length(cm, units.length) + " " + l
            EventText(
                Icons.Filled.Straighten, stringResource(R.string.timeline_measurement, vals.size),
                parts.joinToString(" · ")
            )
        }
        is TimelineEvent.PhotoAdded -> EventText(Icons.Filled.PhotoCamera, stringResource(R.string.timeline_photo), e.photo.note)
        is TimelineEvent.WorkoutMilestone -> EventText(Icons.Filled.FitnessCenter, stringResource(R.string.timeline_workouts, e.count), null)
        is TimelineEvent.WeightMilestone -> EventText(
            Icons.Filled.TrendingUp,
            stringResource(R.string.timeline_weight_milestone, NumberFormats.decimal1(UnitConverter.kgToDisplay(e.kgMoved, units.weight)) + " " + w), null
        )
        is TimelineEvent.PersonalRecord -> EventText(
            Icons.Filled.EmojiEvents,
            stringResource(R.string.timeline_pr, if (urdu && e.exerciseNameUr != null) e.exerciseNameUr else e.exerciseName),
            NumberFormats.weight(e.weightKg, units.weight) + " " + w + " × " + e.reps
        )
        is TimelineEvent.GoalAchieved -> EventText(Icons.Filled.Flag, stringResource(R.string.timeline_goal, e.title), null)
    }
}
