package com.gympro.app.presentation.screens

import com.gympro.app.R
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.domain.model.FitnessGoal
import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.model.Gender
import com.gympro.app.domain.model.UserProfile
import java.util.Locale

/** Editable text/choice state shared by onboarding and the edit-profile screen. */
data class ProfileForm(
    val name: String = "",
    val age: String = "",
    val gender: Gender? = null,
    val height: String = "",
    val weight: String = "",
    val targetWeight: String = "",
    val goal: FitnessGoal? = null,
    val experience: ExperienceLevel? = null,
    val daysPerWeek: Int = 3,
    val minutes: Int = 45
)

/** Each field holds a string-resource id for its error, or null when valid. */
data class ProfileFormErrors(
    val name: Int? = null,
    val age: Int? = null,
    val height: Int? = null,
    val weight: Int? = null,
    val targetWeight: Int? = null,
    val goal: Int? = null,
    val experience: Int? = null
) {
    val hasAny: Boolean
        get() = listOf(name, age, height, weight, targetWeight, goal, experience).any { it != null }

    /** Onboarding steps: 0 basics, 1 body, 2 goal, 3 training. */
    fun hasErrorInStep(step: Int): Boolean = when (step) {
        0 -> name != null || age != null
        1 -> height != null || weight != null || targetWeight != null
        2 -> goal != null
        else -> experience != null
    }
}

object FormRules {
    const val MIN_AGE = 13
    const val MAX_AGE = 100
    const val MIN_HEIGHT_CM = 100f
    const val MAX_HEIGHT_CM = 250f
    const val MIN_WEIGHT_KG = 20f
    const val MAX_WEIGHT_KG = 400f
    const val MAX_NAME_LENGTH = 50
    val daysOptions = (1..7).toList()
    val minutesOptions = listOf(15, 30, 45, 60, 90)
}

/** Accepts Latin and Arabic-Indic digits and both decimal separators; returns null if not a number. */
fun parseDecimal(input: String): Float? {
    val normalized = buildString {
        for (c in input.trim()) {
            when {
                Character.isDigit(c) -> append(Character.digit(c, 10))
                c == '.' || c == ',' || c == '\u066B' -> append('.')
                else -> return null
            }
        }
    }
    return normalized.toFloatOrNull()
}

fun parseWholeNumber(input: String): Int? {
    val normalized = buildString {
        for (c in input.trim()) {
            if (Character.isDigit(c)) append(Character.digit(c, 10)) else return null
        }
    }
    return normalized.toIntOrNull()
}

/** Keeps only characters a number field can hold (digits plus a decimal separator if allowed). */
fun sanitizeNumber(input: String, allowDecimal: Boolean): String =
    input.filter { Character.isDigit(it) || (allowDecimal && (it == '.' || it == ',' || it == '\u066B')) }.take(6)

fun ProfileForm.validate(): ProfileFormErrors {
    fun ranged(text: String, min: Float, max: Float, rangeError: Int): Int? {
        if (text.isBlank()) return R.string.error_required
        val value = parseDecimal(text) ?: return rangeError
        return if (value in min..max) null else rangeError
    }
    val ageValue = parseWholeNumber(age)
    return ProfileFormErrors(
        name = if (name.isBlank()) R.string.error_name_required else null,
        age = when {
            age.isBlank() -> R.string.error_required
            ageValue == null || ageValue !in FormRules.MIN_AGE..FormRules.MAX_AGE -> R.string.error_age_range
            else -> null
        },
        height = ranged(height, FormRules.MIN_HEIGHT_CM, FormRules.MAX_HEIGHT_CM, R.string.error_height_range),
        weight = ranged(weight, FormRules.MIN_WEIGHT_KG, FormRules.MAX_WEIGHT_KG, R.string.error_weight_range),
        targetWeight = ranged(targetWeight, FormRules.MIN_WEIGHT_KG, FormRules.MAX_WEIGHT_KG, R.string.error_weight_range),
        goal = if (goal == null) R.string.error_goal_required else null,
        experience = if (experience == null) R.string.error_experience_required else null
    )
}

/** Call only after [validate] reports no errors. */
fun ProfileForm.toUserProfile(currentYear: Int): UserProfile = UserProfile(
    name = name.trim(),
    gender = gender?.name,
    birthYear = parseWholeNumber(age)?.let { currentYear - it },
    heightCm = parseDecimal(height),
    weightKg = parseDecimal(weight),
    experienceLevel = (experience ?: ExperienceLevel.BEGINNER).name
)

fun ProfileForm.toPreferences(): FitnessPreferences = FitnessPreferences(
    goal = goal,
    targetWeightKg = parseDecimal(targetWeight),
    workoutDaysPerWeek = daysPerWeek,
    workoutMinutes = minutes
)

fun profileFormFrom(profile: UserProfile?, prefs: FitnessPreferences, currentYear: Int): ProfileForm = ProfileForm(
    name = profile?.name.orEmpty(),
    age = profile?.birthYear?.let { (currentYear - it).toString() }.orEmpty(),
    gender = Gender.from(profile?.gender),
    height = profile?.heightCm?.formatCompact().orEmpty(),
    weight = profile?.weightKg?.formatCompact().orEmpty(),
    targetWeight = prefs.targetWeightKg?.formatCompact().orEmpty(),
    goal = prefs.goal,
    experience = ExperienceLevel.from(profile?.experienceLevel),
    daysPerWeek = prefs.workoutDaysPerWeek ?: 3,
    minutes = prefs.workoutMinutes ?: 45
)

/** 72.0 -> "72", 72.5 -> "72.5". Fixed Locale keeps digits consistent across languages. */
fun Float.formatCompact(): String =
    if (this % 1f == 0f) toInt().toString() else String.format(Locale.US, "%.1f", this)
