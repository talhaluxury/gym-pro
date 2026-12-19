package com.gympro.app.domain.repository

import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    fun observeProfile(): Flow<UserProfile?>
    suspend fun saveProfile(profile: UserProfile): Long
}

interface SettingsRepository {
    val language: Flow<String>
    val onboardingDone: Flow<Boolean>
    suspend fun setLanguage(code: String)
    suspend fun setOnboardingDone(done: Boolean)
}

interface FitnessPreferencesRepository {
    val preferences: Flow<FitnessPreferences>
    suspend fun save(preferences: FitnessPreferences)
}
