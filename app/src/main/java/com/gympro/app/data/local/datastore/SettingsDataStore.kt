package com.gympro.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsDataStore @Inject constructor(private val store: DataStore<Preferences>) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val FITNESS_GOAL = stringPreferencesKey("fitness_goal")
        val TARGET_WEIGHT_KG = floatPreferencesKey("target_weight_kg")
        val WORKOUT_DAYS = intPreferencesKey("workout_days_per_week")
        val WORKOUT_MINUTES = intPreferencesKey("workout_minutes")
        val WATER_GOAL_ML = intPreferencesKey("water_goal_ml")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val LENGTH_UNIT = stringPreferencesKey("length_unit")
        val COACH_BEGINNER_MODE = booleanPreferencesKey("coach_beginner_mode")
        val COACH_LANGUAGE = stringPreferencesKey("coach_language")
    }

    val language: Flow<String> = store.data.map { it[Keys.LANGUAGE] ?: DEFAULT_LANGUAGE }
    val onboardingDone: Flow<Boolean> = store.data.map { it[Keys.ONBOARDING_DONE] ?: false }

    val fitnessGoal: Flow<String?> = store.data.map { it[Keys.FITNESS_GOAL] }
    val targetWeightKg: Flow<Float?> = store.data.map { it[Keys.TARGET_WEIGHT_KG] }
    val workoutDays: Flow<Int?> = store.data.map { it[Keys.WORKOUT_DAYS] }
    val workoutMinutes: Flow<Int?> = store.data.map { it[Keys.WORKOUT_MINUTES] }

    suspend fun saveFitnessPreferences(goal: String?, targetKg: Float?, days: Int?, minutes: Int?) {
        store.edit { p ->
            if (goal != null) p[Keys.FITNESS_GOAL] = goal else p.remove(Keys.FITNESS_GOAL)
            if (targetKg != null) p[Keys.TARGET_WEIGHT_KG] = targetKg else p.remove(Keys.TARGET_WEIGHT_KG)
            if (days != null) p[Keys.WORKOUT_DAYS] = days else p.remove(Keys.WORKOUT_DAYS)
            if (minutes != null) p[Keys.WORKOUT_MINUTES] = minutes else p.remove(Keys.WORKOUT_MINUTES)
        }
    }

    /** Daily water goal in ml; null until the user (or the target screen) sets one. */
    val waterGoalMl: Flow<Int?> = store.data.map { it[Keys.WATER_GOAL_ML] }
    suspend fun setWaterGoalMl(ml: Int) { store.edit { it[Keys.WATER_GOAL_ML] = ml } }

    // ---- Agent 5: display units (stored values are always kg / cm) ----
    val weightUnit: Flow<String> = store.data.map { it[Keys.WEIGHT_UNIT] ?: "KG" }
    val lengthUnit: Flow<String> = store.data.map { it[Keys.LENGTH_UNIT] ?: "CM" }
    suspend fun setWeightUnit(name: String) { store.edit { it[Keys.WEIGHT_UNIT] = name } }
    suspend fun setLengthUnit(name: String) { store.edit { it[Keys.LENGTH_UNIT] = name } }

    /** Updates only the target weight, leaving the other onboarding answers alone. null removes it. */
    suspend fun setTargetWeightKg(kg: Float?) {
        store.edit { p -> if (kg != null) p[Keys.TARGET_WEIGHT_KG] = kg else p.remove(Keys.TARGET_WEIGHT_KG) }
    }

    // ---- Coach mode: null means "not chosen yet" (the UI then derives a default from the profile / app language) ----
    val coachBeginnerMode: Flow<Boolean?> = store.data.map { it[Keys.COACH_BEGINNER_MODE] }
    val coachLanguage: Flow<String?> = store.data.map { it[Keys.COACH_LANGUAGE] }
    suspend fun setCoachBeginnerMode(enabled: Boolean) { store.edit { it[Keys.COACH_BEGINNER_MODE] = enabled } }
    suspend fun setCoachLanguage(code: String) { store.edit { it[Keys.COACH_LANGUAGE] = code } }

    suspend fun setLanguage(code: String) { store.edit { it[Keys.LANGUAGE] = code } }
    suspend fun setOnboardingDone(done: Boolean) { store.edit { it[Keys.ONBOARDING_DONE] = done } }

    companion object { const val DEFAULT_LANGUAGE = "en" }
}
