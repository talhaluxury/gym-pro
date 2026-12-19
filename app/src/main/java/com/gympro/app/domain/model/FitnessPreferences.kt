package com.gympro.app.domain.model

/** Onboarding answers that have no column in UserProfile. Persisted in DataStore (no DB migration). */
data class FitnessPreferences(
    val goal: FitnessGoal? = null,
    val targetWeightKg: Float? = null,
    val workoutDaysPerWeek: Int? = null,
    val workoutMinutes: Int? = null
)
