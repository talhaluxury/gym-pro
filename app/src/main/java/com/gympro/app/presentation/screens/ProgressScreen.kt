package com.gympro.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.BmiStatus
import com.gympro.app.domain.usecase.ProgressOverview
import com.gympro.app.presentation.components.EmptyState
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.SettingsRow
import com.gympro.app.presentation.screens.progress.PrivatePhoto
import com.gympro.app.presentation.screens.progress.ProgressDashboardViewModel
import com.gympro.app.presentation.screens.progress.explanationRes
import com.gympro.app.presentation.screens.progress.labelRes
import com.gympro.app.presentation.screens.progress.lengthUnitLabel
import com.gympro.app.presentation.screens.progress.rememberDateFormatter
import com.gympro.app.presentation.screens.progress.weightUnitLabel
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.GymGradients
import kotlin.math.abs

/** Navigation entry points of the progress dashboard. */
class ProgressActions(
    val onOpenWeight: () -> Unit,
    val onOpenMeasurements: () -> Unit,
    val onOpenPhotos: () -> Unit,
    val onOpenCharts: () -> Unit,
    val onOpenTimeline: () -> Unit,
    val onOpenGoals: () -> Unit,
    val onOpenReport: () -> Unit,
    val onAddMeasurement: () -> Unit,
    val onAddPhoto: () -> Unit,
    val onOpenPhoto: (Long) -> Unit,
    val onEditProfile: () -> Unit,
    val onOpenCompare: () -> Unit = {},
    val onOpenRecords: () -> Unit = {}
)

private const val NO_VALUE = "\u2014"

@Composable
fun ProgressScreen(actions: ProgressActions, vm: ProgressDashboardViewModel = hiltViewModel()) {
    val overview by vm.overview.collectAsStateWithLifecycle()
    val o = overview
    if (o == null) {
        LoadingState()
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            GymTopBar(stringResource(R.string.nav_progress))
            Text(stringResource(R.string.progress_subtitle), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.padding(horizontal = 24.dp))
        }

        WeightHero(o, actions.onOpenWeight)
        SummaryCard(o, actions.onEditProfile)
        QuickLinks(actions)
        MeasurementsCard(o, actions)
        ActivityCard(o)
        BmiCard(o, actions.onEditProfile)
        PhotosCard(o, actions)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WeightHero(o: ProgressOverview, onOpenWeight: () -> Unit) {
    val unit = o.units.weight
    val current = o.currentWeightKg
    val change = o.weightStats.changeKg
    val white = Color.White
    val startKg = o.weightStats.start?.weightKg
    val targetKg = o.targetWeightKg
    val pct: Float? = if (startKg != null && current != null && targetKg != null && abs(startKg - targetKg) > 0.05f)
        ((startKg - current) / (startKg - targetKg)).coerceIn(0f, 1f) else null
    GymSurfaceCard(onClick = onOpenWeight, borderColor = GymColors.Purple.copy(alpha = 0.5f), contentPadding = PaddingValues(0.dp)) {
        Row(
            Modifier.fillMaxWidth().background(GymGradients.Hero).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.card_current_weight), style = MaterialTheme.typography.labelLarge, color = white.copy(alpha = 0.75f))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(current?.let { NumberFormats.weight(it, unit) } ?: NO_VALUE, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = white)
                if (current != null) Text(weightUnitLabel(unit), style = MaterialTheme.typography.titleMedium, color = white.copy(alpha = 0.75f), modifier = Modifier.padding(bottom = 4.dp))
            }
            Text(stringResource(R.string.progress_weight_change), style = MaterialTheme.typography.labelLarge, color = white.copy(alpha = 0.75f), modifier = Modifier.padding(top = 8.dp))
            Text(
                when {
                    change != null -> NumberFormats.signed1(UnitConverter.kgToDisplay(change, unit)) + " " + weightUnitLabel(unit)
                    o.weightStats.entryCount == 0 -> stringResource(R.string.progress_log_first_weight)
                    else -> stringResource(R.string.progress_log_second_weight)
                },
                style = MaterialTheme.typography.titleMedium, color = white
            )
            if (o.currentWeightFromProfile) {
                Text(stringResource(R.string.progress_weight_from_profile), style = MaterialTheme.typography.bodySmall, color = white.copy(alpha = 0.7f))
            }
        }
        if (pct != null) {
            com.gympro.app.presentation.components.ProgressRing(
                progress = pct, diameter = 88.dp, strokeWidth = 9.dp,
                colors = listOf(GymColors.Orange, androidx.compose.ui.graphics.Color(0xFFFFC857))
            ) {
                Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = white)
            }
        }
        }
    }
}

@Composable
private fun SummaryCard(o: ProgressOverview, onEditProfile: () -> Unit) {
    val unit = o.units.weight
    val label = weightUnitLabel(unit)
    fun w(kg: Float?) = kg?.let { "${NumberFormats.weight(it, unit)} $label" } ?: NO_VALUE
    val start = o.weightStats.start?.weightKg
    val current = o.currentWeightKg
    val target = o.targetWeightKg
    val change = o.weightStats.changeKg
    SectionHeader(stringResource(R.string.progress_summary))
    GymSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryRow(stringResource(R.string.progress_starting_weight), w(start))
            SummaryRow(stringResource(R.string.card_current_weight), w(current))
            SummaryRow(stringResource(R.string.progress_target_weight), w(target))
            SummaryRow(
                stringResource(R.string.progress_weight_change),
                change?.let { NumberFormats.signed1(UnitConverter.kgToDisplay(it, unit)) + " " + label } ?: NO_VALUE
            )
            SummaryRow(
                stringResource(R.string.progress_height),
                o.heightCm?.let { "${NumberFormats.length(it, o.units.length)} ${lengthUnitLabel(o.units.length)}" } ?: NO_VALUE
            )
            SummaryRow(stringResource(R.string.progress_bmi), o.bmi.value?.let { NumberFormats.decimal1(it) } ?: NO_VALUE)

            if (start != null && current != null && target != null && abs(start - target) > 0.05f) {
                val fraction = ((start - current) / (start - target)).coerceIn(0f, 1f)
                com.gympro.app.presentation.components.GymProgressBar(progress = fraction, color = GymColors.Orange)
                Text(
                    stringResource(R.string.progress_toward_target, (fraction * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary
                )
            } else if (target == null) {
                Text(stringResource(R.string.progress_set_target), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            if (o.heightCm == null) {
                TextButton(onClick = onEditProfile) { Text(stringResource(R.string.progress_add_height), color = GymColors.Orange) }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun QuickLinks(a: ProgressActions) {
    class Tile(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int, val accent: Color, val onClick: () -> Unit)
    val tiles = listOf(
        Tile(Icons.Filled.MonitorWeight, R.string.weight_title, GymColors.Purple, a.onOpenWeight),
        Tile(Icons.Filled.Straighten, R.string.progress_measurements, GymColors.Orange, a.onOpenMeasurements),
        Tile(Icons.Filled.PhotoLibrary, R.string.progress_photos, GymColors.PurpleLight, a.onOpenPhotos),
        Tile(Icons.Filled.BarChart, R.string.charts_title, GymColors.Success, a.onOpenCharts),
        Tile(Icons.Filled.History, R.string.timeline_title, GymColors.Purple, a.onOpenTimeline),
        Tile(Icons.Filled.Flag, R.string.goals_title, GymColors.Orange, a.onOpenGoals),
        Tile(androidx.compose.material.icons.Icons.Filled.Compare, R.string.compare_title, GymColors.PurpleLight, a.onOpenCompare),
        Tile(Icons.Filled.EmojiEvents, R.string.personal_records, GymColors.Orange, a.onOpenRecords),
        Tile(Icons.Filled.PictureAsPdf, R.string.report_title, GymColors.Success, a.onOpenReport)
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t ->
                    com.gympro.app.presentation.components.FeatureTile(
                        icon = t.icon, label = stringResource(t.label), accent = t.accent, onClick = t.onClick,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun MeasurementsCard(o: ProgressOverview, a: ProgressActions) {
    val format = rememberDateFormatter()
    val unit = o.units.length
    SectionHeader(stringResource(R.string.progress_latest_measurements), actionLabel = stringResource(R.string.action_see_all), onAction = a.onOpenMeasurements)
    GymSurfaceCard {
        if (o.latestMeasurements.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.meas_empty_title),
                body = stringResource(R.string.meas_empty_body),
                icon = Icons.Filled.Straighten,
                actionLabel = stringResource(R.string.progress_add_measurement),
                onAction = a.onAddMeasurement
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                o.latestMeasurements.forEach { m ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(m.field.labelRes()), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                            Text(format(m.epochDay), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary.copy(alpha = 0.7f))
                        }
                        Text("${NumberFormats.length(m.valueCm, unit)} ${lengthUnitLabel(unit)}", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
    if (o.latestMeasurements.isNotEmpty()) PrimaryButton(stringResource(R.string.progress_add_measurement), onClick = a.onAddMeasurement, leadingIcon = Icons.Filled.Add)
}

@Composable
private fun ActivityCard(o: ProgressOverview) {
    SectionHeader(stringResource(R.string.progress_workouts))
    GymSurfaceCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            com.gympro.app.presentation.screens.progress.StatTile(o.totalWorkouts.toString(), stringResource(R.string.progress_total_workouts), Modifier.weight(1f))
            com.gympro.app.presentation.screens.progress.StatTile(
                if (o.weekStreak > 0) o.weekStreak.toString() else NO_VALUE,
                stringResource(R.string.progress_week_streak), Modifier.weight(1f), GymColors.Orange
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.progress_streak_explained), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun BmiCard(o: ProgressOverview, onEditProfile: () -> Unit) {
    SectionHeader(stringResource(R.string.progress_bmi))
    GymSurfaceCard {
        val bmi = o.bmi
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (bmi.status) {
                BmiStatus.OK, BmiStatus.NOT_FOR_MINORS -> {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(NumberFormats.decimal1(bmi.value ?: 0f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        bmi.category?.let { Text(stringResource(it.labelRes()), style = MaterialTheme.typography.titleMedium, color = GymColors.Orange, modifier = Modifier.padding(bottom = 4.dp)) }
                    }
                    if (bmi.category != null) {
                        Text(stringResource(bmi.category.explanationRes()), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.bmi_adult_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                    } else {
                        Text(stringResource(R.string.bmi_minor_note), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                BmiStatus.MISSING_HEIGHT, BmiStatus.MISSING_BOTH -> {
                    Text(stringResource(R.string.bmi_missing_height), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onEditProfile) { Text(stringResource(R.string.progress_add_height), color = GymColors.Orange) }
                }
                BmiStatus.MISSING_WEIGHT -> Text(stringResource(R.string.bmi_missing_weight), style = MaterialTheme.typography.bodyMedium)
                BmiStatus.INVALID_INPUT -> Text(stringResource(R.string.bmi_invalid), style = MaterialTheme.typography.bodyMedium)
            }
            Text(stringResource(R.string.bmi_disclaimer), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
}

@Composable
private fun PhotosCard(o: ProgressOverview, a: ProgressActions) {
    SectionHeader(stringResource(R.string.progress_photos), actionLabel = stringResource(R.string.action_see_all), onAction = a.onOpenPhotos)
    GymSurfaceCard {
        Text(stringResource(R.string.progress_photos_private), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        if (o.latestPhotos.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.progress_photos_empty_title),
                body = stringResource(R.string.progress_photos_empty_body),
                icon = Icons.Filled.PhotoCamera
            )
        } else {
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(o.latestPhotos, key = { it.id }) { p ->
                    PrivatePhoto(
                        p.filePath, p.fileExists,
                        Modifier.size(width = 92.dp, height = 120.dp).clip(RoundedCornerShape(14.dp)).clickable { a.onOpenPhoto(p.id) },
                        contentDescription = stringResource(R.string.photo_open),
                        maxEdge = 300
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.progress_photos_count, o.photoCount), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
    SecondaryButton(stringResource(R.string.progress_add_photo), onClick = a.onAddPhoto, leadingIcon = Icons.Filled.PhotoCamera)
}
