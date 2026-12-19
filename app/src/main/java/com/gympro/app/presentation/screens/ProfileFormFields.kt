package com.gympro.app.presentation.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gympro.app.R
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.domain.model.FitnessGoal
import com.gympro.app.domain.model.Gender
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.SelectionCard
import com.gympro.app.presentation.theme.GymColors

typealias FormUpdate = ((ProfileForm) -> ProfileForm) -> Unit

@StringRes
fun goalLabel(goal: FitnessGoal): Int = when (goal) {
    FitnessGoal.MUSCLE_GAIN -> R.string.goal_muscle_gain
    FitnessGoal.FAT_LOSS -> R.string.goal_fat_loss
    FitnessGoal.BODY_TRANSFORMATION -> R.string.goal_body_transformation
    FitnessGoal.STRENGTH -> R.string.goal_strength
    FitnessGoal.GENERAL_FITNESS -> R.string.goal_general_fitness
}

@StringRes
private fun goalDescription(goal: FitnessGoal): Int = when (goal) {
    FitnessGoal.MUSCLE_GAIN -> R.string.goal_muscle_gain_desc
    FitnessGoal.FAT_LOSS -> R.string.goal_fat_loss_desc
    FitnessGoal.BODY_TRANSFORMATION -> R.string.goal_body_transformation_desc
    FitnessGoal.STRENGTH -> R.string.goal_strength_desc
    FitnessGoal.GENERAL_FITNESS -> R.string.goal_general_fitness_desc
}

private fun goalIcon(goal: FitnessGoal): ImageVector = when (goal) {
    FitnessGoal.MUSCLE_GAIN -> Icons.Filled.FitnessCenter
    FitnessGoal.FAT_LOSS -> Icons.Filled.LocalFireDepartment
    FitnessGoal.BODY_TRANSFORMATION -> Icons.Filled.AutoAwesome
    FitnessGoal.STRENGTH -> Icons.Filled.Bolt
    FitnessGoal.GENERAL_FITNESS -> Icons.Filled.Favorite
}

@StringRes
fun experienceLabel(level: ExperienceLevel): Int = when (level) {
    ExperienceLevel.BEGINNER -> R.string.exp_beginner
    ExperienceLevel.INTERMEDIATE -> R.string.exp_intermediate
    ExperienceLevel.ADVANCED -> R.string.exp_advanced
}

@StringRes
private fun experienceDescription(level: ExperienceLevel): Int = when (level) {
    ExperienceLevel.BEGINNER -> R.string.exp_beginner_desc
    ExperienceLevel.INTERMEDIATE -> R.string.exp_intermediate_desc
    ExperienceLevel.ADVANCED -> R.string.exp_advanced_desc
}

@Composable
fun BasicsFields(form: ProfileForm, errors: ProfileFormErrors, showErrors: Boolean, onChange: FormUpdate) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomTextField(
            value = form.name,
            onValueChange = { v -> onChange { it.copy(name = v.take(FormRules.MAX_NAME_LENGTH)) } },
            label = stringResource(R.string.field_name),
            leadingIcon = Icons.Filled.Person,
            errorText = if (showErrors) errors.name?.let { stringResource(it) } else null
        )
        CustomTextField(
            value = form.age,
            onValueChange = { v -> onChange { it.copy(age = sanitizeNumber(v, allowDecimal = false).take(3)) } },
            label = stringResource(R.string.field_age),
            keyboardType = KeyboardType.Number,
            errorText = if (showErrors) errors.age?.let { stringResource(it) } else null
        )
        Text(stringResource(R.string.field_gender), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoicePill(
                stringResource(R.string.gender_male), form.gender == Gender.MALE,
                { onChange { it.copy(gender = if (it.gender == Gender.MALE) null else Gender.MALE) } },
                Modifier.weight(1f)
            )
            ChoicePill(
                stringResource(R.string.gender_female), form.gender == Gender.FEMALE,
                { onChange { it.copy(gender = if (it.gender == Gender.FEMALE) null else Gender.FEMALE) } },
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BodyFields(form: ProfileForm, errors: ProfileFormErrors, showErrors: Boolean, onChange: FormUpdate) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomTextField(
            value = form.height,
            onValueChange = { v -> onChange { it.copy(height = sanitizeNumber(v, allowDecimal = true)) } },
            label = stringResource(R.string.field_height),
            suffix = stringResource(R.string.unit_cm),
            keyboardType = KeyboardType.Decimal,
            errorText = if (showErrors) errors.height?.let { stringResource(it) } else null
        )
        CustomTextField(
            value = form.weight,
            onValueChange = { v -> onChange { it.copy(weight = sanitizeNumber(v, allowDecimal = true)) } },
            label = stringResource(R.string.field_weight),
            suffix = stringResource(R.string.unit_kg),
            keyboardType = KeyboardType.Decimal,
            errorText = if (showErrors) errors.weight?.let { stringResource(it) } else null
        )
        CustomTextField(
            value = form.targetWeight,
            onValueChange = { v -> onChange { it.copy(targetWeight = sanitizeNumber(v, allowDecimal = true)) } },
            label = stringResource(R.string.field_target_weight),
            suffix = stringResource(R.string.unit_kg),
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
            errorText = if (showErrors) errors.targetWeight?.let { stringResource(it) } else null
        )
    }
}

@Composable
fun GoalPicker(form: ProfileForm, errors: ProfileFormErrors, showErrors: Boolean, onChange: FormUpdate) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FitnessGoal.values().forEach { goal ->
            SelectionCard(
                title = stringResource(goalLabel(goal)),
                description = stringResource(goalDescription(goal)),
                icon = goalIcon(goal),
                selected = form.goal == goal,
                onClick = { onChange { it.copy(goal = goal) } }
            )
        }
        if (showErrors && errors.goal != null) {
            Text(stringResource(errors.goal), style = MaterialTheme.typography.bodySmall, color = GymColors.Error)
        }
    }
}

@Composable
fun TrainingPicker(form: ProfileForm, errors: ProfileFormErrors, showErrors: Boolean, onChange: FormUpdate) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ExperienceLevel.values().forEach { level ->
            SelectionCard(
                title = stringResource(experienceLabel(level)),
                description = stringResource(experienceDescription(level)),
                selected = form.experience == level,
                onClick = { onChange { it.copy(experience = level) } }
            )
        }
        if (showErrors && errors.experience != null) {
            Text(stringResource(errors.experience), style = MaterialTheme.typography.bodySmall, color = GymColors.Error)
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.field_days_per_week), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FormRules.daysOptions.forEach { days ->
                ChoicePill(days.toString(), form.daysPerWeek == days, { onChange { it.copy(daysPerWeek = days) } }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.field_workout_time), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormRules.minutesOptions.forEach { minutes ->
                ChoicePill(minutes.toString(), form.minutes == minutes, { onChange { it.copy(minutes = minutes) } }, Modifier.weight(1f))
            }
        }
    }
}
