package com.gympro.app.presentation.components.anatomy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gympro.app.R
import com.gympro.app.domain.logic.BodyMuscle
import com.gympro.app.domain.logic.BodySide
import com.gympro.app.domain.logic.MuscleAnatomy
import com.gympro.app.domain.logic.MuscleInvolvement
import com.gympro.app.domain.model.Exercise
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.theme.GymColors

/** Which muscles an exercise trains, built from the library record. Used by the library, coach and muscle map. */
fun Exercise.muscleInvolvement(): MuscleInvolvement = MuscleAnatomy.involvement(slug, muscleGroup, secondaryMuscles)

/**
 * "Target muscles" card: front/back diagram with the exercise's primary (red) and secondary (orange) muscles,
 * plus the muscle names in English and Urdu. [diagramHeight] lets the coach screen use a compact version.
 */
@Composable
fun MuscleAnatomyCard(exercise: Exercise, modifier: Modifier = Modifier, diagramHeight: Dp = 280.dp) {
    val involvement = remember(exercise.id, exercise.slug, exercise.muscleGroup, exercise.secondaryMuscles) { exercise.muscleInvolvement() }
    var side by rememberSaveable(exercise.id) { mutableStateOf(involvement.preferredSide()) }
    GymSurfaceCard(modifier) {
        Text(stringResource(R.string.anatomy_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        if (involvement.isEmpty()) {
            Text(stringResource(R.string.anatomy_none), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            return@GymSurfaceCard
        }
        SideToggle(side, { side = it })
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AnatomyView(
                side = side, primary = involvement.primary, secondary = involvement.secondary,
                description = anatomyDescription(side, involvement),
                modifier = Modifier.height(diagramHeight)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MuscleList(stringResource(R.string.anatomy_primary), involvement.primary, GymColors.MusclePrimary)
                if (involvement.secondary.isNotEmpty()) MuscleList(stringResource(R.string.anatomy_secondary), involvement.secondary, GymColors.MuscleSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.anatomy_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
internal fun SideToggle(side: BodySide, onChange: (BodySide) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoicePill(stringResource(R.string.anatomy_front), side == BodySide.FRONT, { onChange(BodySide.FRONT) }, Modifier.weight(1f))
        ChoicePill(stringResource(R.string.anatomy_back), side == BodySide.BACK, { onChange(BodySide.BACK) }, Modifier.weight(1f))
    }
}

@Composable
private fun MuscleList(title: String, muscles: Set<BodyMuscle>, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Text(title, style = MaterialTheme.typography.labelLarge, color = color)
        }
        muscles.forEach { m ->
            Text(m.nameEn, style = MaterialTheme.typography.bodyMedium)
            Text(m.nameUr, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
}

@Composable
internal fun anatomyDescription(side: BodySide, inv: MuscleInvolvement): String =
    stringResource(
        R.string.anatomy_desc_fmt,
        stringResource(if (side == BodySide.FRONT) R.string.anatomy_front else R.string.anatomy_back),
        inv.primary.joinToString { it.bilingual }.ifEmpty { "—" },
        inv.secondary.joinToString { it.bilingual }.ifEmpty { "—" }
    )
