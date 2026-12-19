package com.gympro.app.data.repository

import com.gympro.app.data.local.dao.UserProfileDao
import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.domain.model.FitnessGoal
import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.model.UserProfile
import com.gympro.app.domain.repository.FitnessPreferencesRepository
import com.gympro.app.domain.repository.SettingsRepository
import com.gympro.app.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class UserProfileRepositoryImpl @Inject constructor(
    private val dao: UserProfileDao
) : UserProfileRepository {
    override fun observeProfile(): Flow<UserProfile?> = dao.observeProfile().map { it?.toDomain() }
    override suspend fun saveProfile(profile: UserProfile): Long {
        return if (profile.id == 0L) dao.insert(profile.toEntity())
        else { dao.update(profile.toEntity()); profile.id }
    }
}

class SettingsRepositoryImpl @Inject constructor(
    private val store: SettingsDataStore
) : SettingsRepository {
    override val language = store.language
    override val onboardingDone = store.onboardingDone
    override suspend fun setLanguage(code: String) = store.setLanguage(code)
    override suspend fun setOnboardingDone(done: Boolean) = store.setOnboardingDone(done)
}

class FitnessPreferencesRepositoryImpl @Inject constructor(
    private val store: SettingsDataStore
) : FitnessPreferencesRepository {
    override val preferences: Flow<FitnessPreferences> = combine(
        store.fitnessGoal, store.targetWeightKg, store.workoutDays, store.workoutMinutes
    ) { goal, target, days, minutes ->
        FitnessPreferences(FitnessGoal.from(goal), target, days, minutes)
    }

    override suspend fun save(preferences: FitnessPreferences) =
        store.saveFitnessPreferences(
            preferences.goal?.name, preferences.targetWeightKg,
            preferences.workoutDaysPerWeek, preferences.workoutMinutes
        )
}
