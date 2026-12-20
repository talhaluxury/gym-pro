package com.gympro.app.presentation.screens.workout

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gympro.app.R
import com.gympro.app.domain.logic.BreathingPattern
import com.gympro.app.domain.logic.TechniqueGuide
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.TrackingType
import com.gympro.app.presentation.theme.GymColors

@StringRes
private fun breathingText(p: BreathingPattern): Int = when (p) {
    BreathingPattern.EXHALE_ON_EFFORT -> R.string.breathing_exhale_effort
    BreathingPattern.BRACE_AND_DRIVE -> R.string.breathing_brace
    BreathingPattern.CORE_CONTRACTION -> R.string.breathing_core
    BreathingPattern.STEADY_RHYTHM -> R.string.breathing_steady
}

@StringRes
private fun safetyText(groupKey: String): Int? = when (groupKey) {
    "CHEST" -> R.string.safety_chest
    "BACK" -> R.string.safety_back
    "SHOULDERS" -> R.string.safety_shoulders
    "BICEPS" -> R.string.safety_biceps
    "TRICEPS" -> R.string.safety_triceps
    "FOREARMS" -> R.string.safety_forearms
    "LEGS" -> R.string.safety_legs
    "ABS" -> R.string.safety_abs
    "CARDIO" -> R.string.safety_cardio
    "FULL_BODY" -> R.string.safety_full_body
    else -> null
}

/** Starting position, breathing and safety tips. All text is bundled (English + Urdu), so it works offline. */
@Composable
fun TechniqueExtras(exercise: Exercise, modifier: Modifier = Modifier) {
    val start = TechniqueGuide.startingPosition(exercise.instructions)
    val pattern = TechniqueGuide.breathing(exercise.slug, exercise.muscleGroup, exercise.trackingType == TrackingType.DURATION)
    val tips = listOfNotNull(safetyText(exercise.muscleGroup)).map { stringResource(it) } +
        listOf(R.string.safety_general_1, R.string.safety_general_2, R.string.safety_general_3).map { stringResource(it) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (start != null) LabelledText(stringResource(R.string.technique_start), start)
        LabelledText(stringResource(R.string.technique_breathing), stringResource(breathingText(pattern)))
        BulletSection(stringResource(R.string.technique_safety), tips, accent = GymColors.Error)
    }
}

@Composable
private fun LabelledText(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
    }
}
