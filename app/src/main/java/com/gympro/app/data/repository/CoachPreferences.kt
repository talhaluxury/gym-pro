package com.gympro.app.data.repository

import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.domain.logic.CoachLanguage
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.domain.usecase.ObserveUserProfileUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coach mode settings. Until the user chooses, beginner mode follows the experience level in their profile and the coach
 * language follows the app language.
 */
@Singleton
class CoachPreferences @Inject constructor(
    private val settings: SettingsDataStore,
    observeProfile: ObserveUserProfileUseCase
) {
    val beginnerMode: Flow<Boolean> = combine(settings.coachBeginnerMode, observeProfile().catch { emit(null) }) { chosen, profile ->
        chosen ?: (ExperienceLevel.from(profile?.experienceLevel) == ExperienceLevel.BEGINNER)
    }

    val language: Flow<CoachLanguage> = combine(settings.coachLanguage, settings.language) { chosen, app ->
        CoachLanguage.from(chosen ?: app)
    }

    suspend fun setBeginnerMode(enabled: Boolean) = settings.setCoachBeginnerMode(enabled)
    suspend fun setLanguage(language: CoachLanguage) = settings.setCoachLanguage(language.code)
}
