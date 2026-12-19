package com.gympro.app.domain.usecase

import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.model.UserProfile
import com.gympro.app.domain.repository.FitnessPreferencesRepository
import com.gympro.app.domain.repository.SettingsRepository
import com.gympro.app.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

// Pattern for other agents: one small class per use case, injected into ViewModels.
class ObserveUserProfileUseCase @Inject constructor(private val repo: UserProfileRepository) {
    operator fun invoke() = repo.observeProfile()
}

class SaveUserProfileUseCase @Inject constructor(private val repo: UserProfileRepository) {
    suspend operator fun invoke(profile: UserProfile) = repo.saveProfile(profile)
}

class CompleteOnboardingUseCase @Inject constructor(private val repo: SettingsRepository) {
    suspend operator fun invoke() = repo.setOnboardingDone(true)
}

class ObserveFitnessPreferencesUseCase @Inject constructor(private val repo: FitnessPreferencesRepository) {
    operator fun invoke() = repo.preferences
}

/**
 * Saves the profile and the fitness preferences together. Idempotent: reuses the existing
 * profile row (there is a single local profile), so a retry never creates a duplicate.
 */
class SaveProfileDetailsUseCase @Inject constructor(
    private val profiles: UserProfileRepository,
    private val preferences: FitnessPreferencesRepository
) {
    suspend operator fun invoke(profile: UserProfile, prefs: FitnessPreferences) {
        val existingId = profiles.observeProfile().first()?.id ?: 0L
        profiles.saveProfile(profile.copy(id = existingId))
        preferences.save(prefs)
    }
}
