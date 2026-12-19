package com.gympro.app.presentation.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.domain.model.ExperienceLevel
import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.repository.SettingsRepository
import com.gympro.app.domain.usecase.CompleteOnboardingUseCase
import com.gympro.app.domain.usecase.ObserveFitnessPreferencesUseCase
import com.gympro.app.domain.usecase.ObserveUserProfileUseCase
import com.gympro.app.domain.usecase.SaveProfileDetailsUseCase
import com.gympro.app.domain.usecase.SaveUserProfileUseCase
import com.gympro.app.utils.LanguageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

@HiltViewModel
class SplashViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    /** Never throws: on any storage error the user simply sees onboarding. */
    suspend fun isOnboardingDone(): Boolean = runCatching { settings.onboardingDone.first() }.getOrDefault(false)
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val saveDetails: SaveProfileDetailsUseCase,
    private val complete: CompleteOnboardingUseCase
) : ViewModel() {
    var form by mutableStateOf(ProfileForm())
        private set
    var step by mutableIntStateOf(0)
        private set
    var showErrors by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set

    fun update(transform: (ProfileForm) -> ProfileForm) {
        form = transform(form)
        saveFailed = false
    }

    /** Moves to the next step, or flags errors and stays if the current step is invalid. */
    fun next() {
        if (form.validate().hasErrorInStep(step)) {
            showErrors = true
            return
        }
        showErrors = false
        if (step < LAST_STEP) step++
    }

    fun previous() {
        if (step > 0) {
            step--
            showErrors = false
        }
    }

    /** Validates everything, saves profile + preferences, then marks onboarding done. */
    fun submit(onDone: () -> Unit) {
        if (isSaving) return
        val errors = form.validate()
        if (errors.hasAny) {
            showErrors = true
            // Jump back to the first step that has a problem.
            (0..LAST_STEP).firstOrNull { errors.hasErrorInStep(it) }?.let { step = it }
            return
        }
        isSaving = true
        saveFailed = false
        viewModelScope.launch {
            val saved = runCatching {
                saveDetails(form.toUserProfile(currentYear()), form.toPreferences())
                complete()
            }.isSuccess
            isSaving = false
            if (saved) onDone() else saveFailed = true
        }
    }

    companion object {
        const val LAST_STEP = 3
        const val STEP_COUNT = LAST_STEP + 1
    }
}

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    observeProfile: ObserveUserProfileUseCase,
    observePreferences: ObserveFitnessPreferencesUseCase,
    private val saveDetails: SaveProfileDetailsUseCase
) : ViewModel() {
    var form by mutableStateOf(ProfileForm())
        private set
    var isLoaded by mutableStateOf(false)
        private set
    var showErrors by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set

    private var initial = ProfileForm()
    val isDirty: Boolean get() = form != initial

    init {
        viewModelScope.launch {
            val profile = runCatching { observeProfile().first() }.getOrNull()
            val prefs = runCatching { observePreferences().first() }.getOrDefault(FitnessPreferences())
            initial = profileFormFrom(profile, prefs, currentYear())
            form = initial
            isLoaded = true
        }
    }

    fun update(transform: (ProfileForm) -> ProfileForm) {
        form = transform(form)
        saveFailed = false
    }

    fun save(onDone: () -> Unit) {
        if (isSaving) return
        if (form.validate().hasAny) {
            showErrors = true
            return
        }
        isSaving = true
        saveFailed = false
        viewModelScope.launch {
            val saved = runCatching { saveDetails(form.toUserProfile(currentYear()), form.toPreferences()) }.isSuccess
            isSaving = false
            if (saved) onDone() else saveFailed = true
        }
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
    val language = settings.language
        .map { LanguageManager.normalize(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LanguageManager.ENGLISH)

    fun setLanguage(code: String) {
        viewModelScope.launch {
            runCatching { settings.setLanguage(code) }
            LanguageManager.apply(code) // recreates the activity with the new locale / RTL
        }
    }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeProfile: ObserveUserProfileUseCase,
    observePreferences: ObserveFitnessPreferencesUseCase,
    observeHistory: com.gympro.app.domain.usecase.ObserveWorkoutHistoryUseCase,
    observeScheduled: com.gympro.app.domain.usecase.ObserveScheduledWorkoutsUseCase,
    observeDay: com.gympro.app.domain.usecase.ObserveDayNutritionUseCase,
    observeWater: com.gympro.app.domain.usecase.ObserveWaterUseCase
) : ViewModel() {
    private val todayEpoch = java.time.LocalDate.now().toEpochDay()
    private val history = observeHistory().catch { emit(emptyList()) }
    private val scheduledToday = observeScheduled(todayEpoch, todayEpoch).catch { emit(emptyList()) }

    /** Today's nutrition (rolls over at midnight): calories, protein, water. Null fields = nothing logged yet. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val nutritionToday = com.gympro.app.domain.logic.NutritionDates.todayTicker().flatMapLatest { d ->
        combine(observeDay(d), observeWater(d, d)) { day, water -> day to water.sumOf { it.amountMl } }
    }.catch { emit(com.gympro.app.domain.logic.NutritionReports.day(0, emptyList()) to 0) }

    val state: StateFlow<HomeUiState> = combine(observeProfile(), observePreferences(), history, scheduledToday, nutritionToday) { profile, prefs, sessions, today, nutrition ->
        val (dayNutrition, waterMl) = nutrition
        val zone = java.time.ZoneId.systemDefault()
        val now = java.time.LocalDate.now()
        val days = sessions.map { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        val weekStart = com.gympro.app.domain.logic.TrainingStatsCalculator.weekStart(now)
        HomeUiState(
            isLoading = false,
            userName = profile?.name?.takeIf { it.isNotBlank() },
            currentWeightKg = profile?.weightKg,
            targetWeightKg = prefs.targetWeightKg,
            weeklyWorkoutGoal = prefs.workoutDaysPerWeek,
            workoutsCompletedThisWeek = days.count { !it.isBefore(weekStart) && !it.isAfter(now) },
            todayCaloriesKcal = if (dayNutrition.entries.isEmpty()) null else Math.round(dayNutrition.total.kcal),
            todayProteinG = if (dayNutrition.entries.isEmpty()) null else Math.round(dayNutrition.total.protein),
            todayWaterMl = if (waterMl > 0) waterMl else null,
            todayWorkoutName = today.firstOrNull { !it.isCompleted }?.title,
            // Seven values, oldest first, ending today: completed workouts per day (real data only).
            weeklyActivity = if (sessions.isEmpty()) null else (6 downTo 0).map { back -> days.count { it == now.minusDays(back.toLong()) } }
        )
    }
        .catch { emit(HomeUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    observeProfile: ObserveUserProfileUseCase,
    private val saveProfile: SaveUserProfileUseCase,
    observePlans: com.gympro.app.domain.usecase.ObservePlansUseCase,
    observeActive: com.gympro.app.domain.usecase.ObserveActiveWorkoutUseCase
) : ViewModel() {
    /** null = still loading. */
    val plans: StateFlow<List<com.gympro.app.domain.model.PlanSummary>?> = observePlans()
        .map<List<com.gympro.app.domain.model.PlanSummary>, List<com.gympro.app.domain.model.PlanSummary>?> { it }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Name of the workout in progress, or null when none. */
    val activeWorkoutName: StateFlow<String?> = observeActive()
        .map { it?.name }.catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val profile = observeProfile().catch { emit(null) }
    private val override = MutableStateFlow<ExperienceLevel?>(null)

    val level: StateFlow<ExperienceLevel> = combine(profile, override) { p, chosen ->
        chosen ?: ExperienceLevel.from(p?.experienceLevel) ?: ExperienceLevel.BEGINNER
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExperienceLevel.BEGINNER)

    fun selectLevel(level: ExperienceLevel) {
        override.value = level
        viewModelScope.launch {
            runCatching {
                val current = profile.first() ?: return@runCatching
                saveProfile(current.copy(experienceLevel = level.name))
            }
        }
    }
}

data class ProfileUiState(
    val isLoading: Boolean = true,
    val name: String? = null,
    val age: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val experience: ExperienceLevel? = null,
    val prefs: FitnessPreferences = FitnessPreferences()
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    observeProfile: ObserveUserProfileUseCase,
    observePreferences: ObserveFitnessPreferencesUseCase
) : ViewModel() {
    val state: StateFlow<ProfileUiState> = combine(observeProfile(), observePreferences()) { profile, prefs ->
        ProfileUiState(
            isLoading = false,
            name = profile?.name?.takeIf { it.isNotBlank() },
            age = profile?.birthYear?.let { currentYear() - it },
            heightCm = profile?.heightCm,
            weightKg = profile?.weightKg,
            experience = ExperienceLevel.from(profile?.experienceLevel),
            prefs = prefs
        )
    }
        .catch { emit(ProfileUiState(isLoading = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())
}
