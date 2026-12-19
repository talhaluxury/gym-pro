package com.gympro.app.presentation.screens.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.domain.logic.CalorieCalculator
import com.gympro.app.domain.logic.CalorieEstimate
import com.gympro.app.domain.logic.MacroCalculator
import com.gympro.app.domain.logic.MacroTargets
import com.gympro.app.domain.logic.NutritionInput
import com.gympro.app.domain.logic.TargetWarning
import com.gympro.app.domain.model.ActivityLevel
import com.gympro.app.domain.model.Gender
import com.gympro.app.domain.model.NutritionGoal
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.usecase.ObserveFitnessPreferencesUseCase
import com.gympro.app.domain.usecase.ObserveNutritionTargetUseCase
import com.gympro.app.domain.usecase.ObserveUserProfileUseCase
import com.gympro.app.domain.usecase.ObserveWaterGoalUseCase
import com.gympro.app.domain.usecase.SaveNutritionTargetUseCase
import com.gympro.app.domain.usecase.SuggestNutritionTargetUseCase
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.CustomTextField
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.LoadingState
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.components.SelectionCard
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * Calorie + macro target calculator and editor. Inputs prefill from the profile; the calculator output
 * (Mifflin-St Jeor x activity, goal-adjusted, with a safety floor) is only a SUGGESTION. Every number can be edited.
 */
@HiltViewModel
class TargetSettingsViewModel @Inject constructor(
    observeProfile: ObserveUserProfileUseCase,
    observePrefs: ObserveFitnessPreferencesUseCase,
    observeTarget: ObserveNutritionTargetUseCase,
    observeWaterGoal: ObserveWaterGoalUseCase,
    private val suggestTarget: SuggestNutritionTargetUseCase,
    private val saveTarget: SaveNutritionTargetUseCase
) : ViewModel() {
    var isLoaded by mutableStateOf(false)
        private set
    var gender by mutableStateOf<Gender?>(null)
        private set
    var age by mutableStateOf("")
        private set
    var height by mutableStateOf("")
        private set
    var weight by mutableStateOf("")
        private set
    var activity by mutableStateOf(ActivityLevel.LIGHT)
        private set
    var goal by mutableStateOf(NutritionGoal.GENERAL_FITNESS)
        private set
    var calories by mutableStateOf("")
        private set
    var protein by mutableStateOf("")
        private set
    var carbs by mutableStateOf("")
        private set
    var fat by mutableStateOf("")
        private set
    var fiber by mutableStateOf("")
        private set
    var water by mutableStateOf("")
        private set
    var showErrors by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<SaveNutritionTargetUseCase.Result?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val existing = runCatching { observeTarget().first() }.getOrNull()
            val waterGoal = runCatching { observeWaterGoal().first() }.getOrNull()
            if (existing != null) {
                gender = Gender.from(existing.gender)
                age = existing.ageYears.toString()
                height = formatQuantity(existing.heightCm)
                weight = formatQuantity(existing.weightKg)
                activity = existing.activity
                goal = existing.goal
                calories = existing.calories.toString()
                protein = existing.proteinG.toString()
                carbs = existing.carbsG.toString()
                fat = existing.fatG.toString()
                fiber = existing.fiberG.toString()
                water = (waterGoal ?: DEFAULT_WATER_GOAL_ML).toString()
            } else {
                val profile = runCatching { observeProfile().first() }.getOrNull()
                val prefs = runCatching { observePrefs().first() }.getOrNull()
                gender = Gender.from(profile?.gender)
                profile?.birthYear?.let { age = (Calendar.getInstance().get(Calendar.YEAR) - it).toString() }
                profile?.heightCm?.let { height = formatQuantity(it) }
                profile?.weightKg?.let { weight = formatQuantity(it) }
                goal = NutritionGoal.fromFitness(prefs?.goal)
                // Starting suggestion only (not saved until the user presses Save).
                applySuggestion(includeWater = waterGoal == null)
                if (waterGoal != null) water = waterGoal.toString()
            }
            isLoaded = true
        }
    }

    // ---- derived values ----
    private val ageValue get() = NutritionInput.parseInt(age)
    private val heightValue get() = NutritionInput.parseNonNegative(height)
    private val weightValue get() = NutritionInput.parseNonNegative(weight)

    val suggestion get() = suggestionFor()

    private fun suggestionFor() = run {
        val a = ageValue; val h = heightValue; val w = weightValue
        if (a == null || h == null || w == null) null else suggestTarget(gender, a, h, w, activity, goal)
    }

    val estimate: CalorieEstimate? get() = suggestion?.estimate
    val caloriesValue: Int? get() = NutritionInput.parseInt(calories)
    val macros: MacroTargets?
        get() {
            val p = NutritionInput.parseInt(protein); val c = NutritionInput.parseInt(carbs)
            val f = NutritionInput.parseInt(fat); val fi = NutritionInput.parseInt(fiber)
            return if (p == null || c == null || f == null) null else MacroTargets(p, c, f, fi ?: 0)
        }

    val warnings: List<TargetWarning>
        get() {
            val est = estimate ?: return emptyList()
            val cal = caloriesValue ?: return emptyList()
            return CalorieCalculator.warnings(cal, est.bmr, est.maintenance, gender, macros)
        }

    val inputsValid: Boolean get() = estimate != null

    // ---- edits ----
    @JvmName("updateGender") fun setGender(g: Gender?) { gender = g }
    @JvmName("updateAge") fun setAge(v: String) { age = v.take(3) }
    @JvmName("updateHeight") fun setHeight(v: String) { height = v.take(6) }
    @JvmName("updateWeight") fun setWeight(v: String) { weight = v.take(6) }
    @JvmName("updateActivity") fun setActivity(a: ActivityLevel) { activity = a }
    @JvmName("updateGoal") fun setGoal(g: NutritionGoal) { goal = g }
    @JvmName("updateCalories") fun setCalories(v: String) { calories = v.take(5) }
    @JvmName("updateProtein") fun setProtein(v: String) { protein = v.take(4) }
    @JvmName("updateCarbs") fun setCarbs(v: String) { carbs = v.take(4) }
    @JvmName("updateFat") fun setFat(v: String) { fat = v.take(4) }
    @JvmName("updateFiber") fun setFiber(v: String) { fiber = v.take(3) }
    @JvmName("updateWater") fun setWater(v: String) { water = v.take(5) }

    /** Fills calories, macros (and optionally water) from the calculator. */
    fun applySuggestion(includeWater: Boolean = true) {
        val s = suggestionFor() ?: return
        calories = s.estimate.suggested.toString()
        fillMacros(s.macros)
        if (includeWater) water = s.waterMl.toString()
    }

    /** Re-derives macros from the CURRENT calorie field (e.g. after the user typed their own calories). */
    fun recalculateMacros() {
        val cal = caloriesValue ?: return
        val w = weightValue ?: return
        fillMacros(MacroCalculator.suggest(cal, w, goal))
    }

    /** Makes the calorie target equal to the energy of the typed macros, so both are consistent. */
    fun caloriesFromMacros() {
        val m = macros ?: return
        calories = m.kcal.toString()
    }

    private fun fillMacros(m: MacroTargets) {
        protein = m.proteinG.toString(); carbs = m.carbsG.toString(); fat = m.fatG.toString(); fiber = m.fiberG.toString()
    }

    fun save(onDone: () -> Unit) {
        val est = estimate
        val cal = caloriesValue
        val m = macros
        if (est == null || cal == null || m == null) {
            showErrors = true
            return
        }
        if (isSaving) return
        isSaving = true
        saveError = null
        viewModelScope.launch {
            val result = runCatching {
                saveTarget(
                    NutritionTarget(
                        goal = goal, activity = activity, gender = gender?.name, ageYears = ageValue!!,
                        heightCm = heightValue!!, weightKg = weightValue!!, bmrKcal = est.bmr, maintenanceKcal = est.maintenance,
                        calories = cal, proteinG = m.proteinG, carbsG = m.carbsG, fatG = m.fatG, fiberG = m.fiberG,
                        caloriesCustom = cal != est.suggested, updatedAt = System.currentTimeMillis()
                    ),
                    NutritionInput.parseInt(water)
                )
            }.getOrNull()
            isSaving = false
            if (result is SaveNutritionTargetUseCase.Result.Saved) onDone()
            else { saveError = result ?: SaveNutritionTargetUseCase.Result.InvalidCalories; showErrors = true }
        }
    }
}

private val goals = listOf(NutritionGoal.MUSCLE_GAIN, NutritionGoal.FAT_LOSS, NutritionGoal.MAINTENANCE, NutritionGoal.GENERAL_FITNESS)

@Composable
fun TargetSettingsScreen(onBack: () -> Unit, vm: TargetSettingsViewModel = hiltViewModel()) {
    val invalid = stringResource(R.string.error_number)
    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.nutrition_targets_title), onBack = onBack)
        if (!vm.isLoaded) {
            LoadingState()
            return@Column
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.targets_intro), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)

            SectionHeader(stringResource(R.string.targets_about_you))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(stringResource(R.string.gender_male), vm.gender == Gender.MALE, { vm.setGender(Gender.MALE) }, Modifier.weight(1f))
                ChoicePill(stringResource(R.string.gender_female), vm.gender == Gender.FEMALE, { vm.setGender(Gender.FEMALE) }, Modifier.weight(1f))
            }
            if (vm.gender == null) {
                Text(stringResource(R.string.targets_gender_unknown), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            val ageErr = vm.showErrors && (vm.age.isBlank() || NutritionInput.parseInt(vm.age) !in CalorieCalculator.MIN_AGE..CalorieCalculator.MAX_AGE)
            CustomTextField(vm.age, vm::setAge, stringResource(R.string.targets_age), keyboardType = KeyboardType.Number,
                errorText = if (ageErr) stringResource(R.string.error_age_range, CalorieCalculator.MIN_AGE, CalorieCalculator.MAX_AGE) else null)
            val hVal = NutritionInput.parseNonNegative(vm.height)
            CustomTextField(vm.height, vm::setHeight, stringResource(R.string.targets_height), suffix = stringResource(R.string.unit_cm), keyboardType = KeyboardType.Decimal,
                errorText = if (vm.showErrors && (hVal == null || hVal !in CalorieCalculator.MIN_HEIGHT_CM..CalorieCalculator.MAX_HEIGHT_CM)) stringResource(R.string.error_range, 100, 250) else null)
            val wVal = NutritionInput.parseNonNegative(vm.weight)
            CustomTextField(vm.weight, vm::setWeight, stringResource(R.string.targets_weight), suffix = stringResource(R.string.unit_kg), keyboardType = KeyboardType.Decimal,
                errorText = if (vm.showErrors && (wVal == null || wVal !in CalorieCalculator.MIN_WEIGHT_KG..CalorieCalculator.MAX_WEIGHT_KG)) stringResource(R.string.error_range, 30, 300) else null)

            SectionHeader(stringResource(R.string.targets_activity))
            ActivityLevel.values().forEach { a ->
                SelectionCard(stringResource(a.labelRes()), vm.activity == a, { vm.setActivity(a) }, description = stringResource(a.descriptionRes()))
            }
            SectionHeader(stringResource(R.string.targets_goal))
            goals.forEach { g -> SelectionCard(stringResource(g.labelRes()), vm.goal == g, { vm.setGoal(g) }) }

            EstimateCard(vm)

            SectionHeader(stringResource(R.string.targets_your_targets))
            CustomTextField(vm.calories, vm::setCalories, stringResource(R.string.diet_calories), suffix = stringResource(R.string.unit_kcal), keyboardType = KeyboardType.Number,
                errorText = if (vm.showErrors && vm.caloriesValue == null) invalid else null)
            WarningsCard(vm)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CustomTextField(vm.protein, vm::setProtein, stringResource(R.string.macro_protein), suffix = stringResource(R.string.unit_g), keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f),
                    errorText = if (vm.showErrors && NutritionInput.parseInt(vm.protein) == null) invalid else null)
                CustomTextField(vm.carbs, vm::setCarbs, stringResource(R.string.macro_carbs), suffix = stringResource(R.string.unit_g), keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f),
                    errorText = if (vm.showErrors && NutritionInput.parseInt(vm.carbs) == null) invalid else null)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CustomTextField(vm.fat, vm::setFat, stringResource(R.string.macro_fat), suffix = stringResource(R.string.unit_g), keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f),
                    errorText = if (vm.showErrors && NutritionInput.parseInt(vm.fat) == null) invalid else null)
                CustomTextField(vm.fiber, vm::setFiber, stringResource(R.string.macro_fiber), suffix = stringResource(R.string.unit_g), keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            }
            vm.macros?.let { m ->
                val (p, c, f) = MacroCalculator.energyShares(m)
                Text(stringResource(R.string.targets_macro_energy, m.kcal, p, c, f), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.targets_macros_from_calories), onClick = vm::recalculateMacros, modifier = Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.targets_calories_from_macros), onClick = vm::caloriesFromMacros, modifier = Modifier.weight(1f))
            }
            CustomTextField(vm.water, vm::setWater, stringResource(R.string.water_goal_label), suffix = stringResource(R.string.unit_ml), keyboardType = KeyboardType.Number)

            if (vm.saveError != null) {
                Text(
                    stringResource(if (vm.saveError is SaveNutritionTargetUseCase.Result.InvalidMacros) R.string.targets_error_macros else R.string.targets_error_calories),
                    style = MaterialTheme.typography.bodyMedium, color = GymColors.Error
                )
            }
            PrimaryButton(stringResource(R.string.action_save), onClick = { vm.save(onBack) }, loading = vm.isSaving, leadingIcon = Icons.Filled.Check)
            Text(stringResource(R.string.targets_disclaimer), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EstimateCard(vm: TargetSettingsViewModel) {
    val s = vm.suggestion
    GymSurfaceCard {
        Text(stringResource(R.string.targets_estimate_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        if (s == null) {
            Text(stringResource(R.string.targets_estimate_incomplete), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        } else {
            EstimateLine(stringResource(R.string.targets_bmr), stringResource(R.string.unit_value_kcal, s.estimate.bmr.toString()))
            EstimateLine(stringResource(R.string.targets_maintenance), stringResource(R.string.unit_value_kcal, s.estimate.maintenance.toString()))
            EstimateLine(stringResource(R.string.targets_suggested), stringResource(R.string.unit_value_kcal, s.estimate.suggested.toString()))
            if (s.estimate.raisedToFloor) {
                Text(stringResource(R.string.targets_raised_to_floor, s.estimate.floor), style = MaterialTheme.typography.bodySmall, color = GymColors.Orange)
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.targets_use_suggested), onClick = { vm.applySuggestion() })
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.targets_estimate_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
private fun EstimateLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WarningsCard(vm: TargetSettingsViewModel) {
    val warnings = vm.warnings
    if (warnings.isEmpty()) return
    GymSurfaceCard {
        warnings.forEach { w ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = GymColors.Orange)
                Text(
                    stringResource(
                        when (w) {
                            TargetWarning.BELOW_SAFE_MINIMUM -> R.string.warn_below_minimum
                            TargetWarning.BELOW_BMR -> R.string.warn_below_bmr
                            TargetWarning.LARGE_DEFICIT -> R.string.warn_large_deficit
                            TargetWarning.LARGE_SURPLUS -> R.string.warn_large_surplus
                            TargetWarning.MACROS_DONT_MATCH -> R.string.warn_macros_mismatch
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
