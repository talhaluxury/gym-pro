package com.gympro.app.domain.usecase

import com.gympro.app.domain.logic.CalorieCalculator
import com.gympro.app.domain.logic.CalorieEstimate
import com.gympro.app.domain.logic.CalorieInputs
import com.gympro.app.domain.logic.MacroCalculator
import com.gympro.app.domain.logic.MacroTargets
import com.gympro.app.domain.logic.NutritionReports
import com.gympro.app.domain.model.ActivityLevel
import com.gympro.app.domain.model.CustomFoodDraft
import com.gympro.app.domain.model.DayNutrition
import com.gympro.app.domain.model.Gender
import com.gympro.app.domain.model.NutritionGoal
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.repository.NutritionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

// ---- foods ----
class ObserveFoodsUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke(query: String, category: String?) = repo.observeFoods(query, category)
}

class ObserveFoodUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke(id: Long) = repo.observeFood(id)
}

class GetFoodUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long) = repo.getFood(id)
}

/** Validates the custom-food form, then saves it. */
class SaveCustomFoodUseCase @Inject constructor(private val repo: NutritionRepository) {
    sealed interface Result {
        data class Saved(val id: Long) : Result
        object NameMissing : Result
        object InvalidServing : Result
        object InvalidNutrition : Result
    }

    suspend operator fun invoke(draft: CustomFoodDraft): Result {
        if (draft.name.isBlank()) return Result.NameMissing
        if (draft.servingQuantity <= 0f || draft.servingQuantity > MAX_SERVING) return Result.InvalidServing
        val values = listOfNotNull(draft.calories, draft.protein, draft.carbs, draft.fat, draft.fiber)
        if (values.any { it < 0f || it.isNaN() || it > MAX_VALUE }) return Result.InvalidNutrition
        val id = repo.saveCustomFood(draft)
        return if (id > 0) Result.Saved(id) else Result.InvalidNutrition
    }

    companion object {
        const val MAX_SERVING = 10_000f
        const val MAX_VALUE = 10_000f
    }
}

class DeleteCustomFoodUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long) = repo.deleteCustomFood(id)
}

// ---- meals ----
class ObserveDayNutritionUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke(epochDay: Long): Flow<DayNutrition> =
        repo.observeMealEntries(epochDay, epochDay).map { NutritionReports.day(epochDay, it) }
}

class ObserveMealEntriesUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke(fromEpochDay: Long, toEpochDay: Long) = repo.observeMealEntries(fromEpochDay, toEpochDay)
}

class GetMealEntryUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long) = repo.getMealEntry(id)
}

class AddMealEntryUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(foodId: Long, mealType: String, quantity: Float, unit: ServingUnit, epochDay: Long): Boolean =
        repo.addMealEntry(foodId, mealType, quantity, unit, epochDay) > 0L
}

class UpdateMealEntryUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long, mealType: String, quantity: Float, unit: ServingUnit) =
        repo.updateMealEntry(id, mealType, quantity, unit)
}

class DeleteMealEntryUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long) = repo.deleteMealEntry(id)
}

// ---- targets ----
class ObserveNutritionTargetUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke() = repo.observeTarget()
}

class ObserveWaterGoalUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke() = repo.observeWaterGoal()
}

class SetWaterGoalUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(ml: Int) = repo.setWaterGoal(ml)
}

/** Result of the target calculator for the settings screen: estimate + suggested macros for it. */
data class TargetSuggestion(val estimate: CalorieEstimate, val macros: MacroTargets, val waterMl: Int)

class SuggestNutritionTargetUseCase @Inject constructor() {
    /** Null when an input is outside the supported range (the form shows field errors instead). */
    operator fun invoke(gender: Gender?, ageYears: Int, heightCm: Float, weightKg: Float, activity: ActivityLevel, goal: NutritionGoal): TargetSuggestion? {
        val estimate = CalorieCalculator.estimate(CalorieInputs(gender, ageYears, heightCm, weightKg, activity, goal)) ?: return null
        return TargetSuggestion(estimate, MacroCalculator.suggest(estimate.suggested, weightKg, goal), MacroCalculator.suggestWaterMl(weightKg))
    }
}

class SaveNutritionTargetUseCase @Inject constructor(private val repo: NutritionRepository) {
    sealed interface Result {
        object Saved : Result
        object InvalidCalories : Result
        object InvalidMacros : Result
    }

    suspend operator fun invoke(target: NutritionTarget, waterGoalMl: Int?): Result {
        if (target.calories !in MIN_CALORIES..MAX_CALORIES) return Result.InvalidCalories
        if (target.proteinG < 0 || target.carbsG < 0 || target.fatG < 0 || target.fiberG < 0 ||
            target.proteinG > 1000 || target.carbsG > 1500 || target.fatG > 600 || target.fiberG > 200
        ) return Result.InvalidMacros
        repo.saveTarget(target)
        if (waterGoalMl != null) repo.setWaterGoal(waterGoalMl)
        return Result.Saved
    }

    companion object {
        const val MIN_CALORIES = 800
        const val MAX_CALORIES = 8000
    }
}

// ---- water ----
class ObserveWaterUseCase @Inject constructor(private val repo: NutritionRepository) {
    operator fun invoke(fromEpochDay: Long, toEpochDay: Long) = repo.observeWater(fromEpochDay, toEpochDay)
}

class AddWaterUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(amountMl: Int, epochDay: Long) = repo.addWater(amountMl, epochDay)
}

class DeleteWaterUseCase @Inject constructor(private val repo: NutritionRepository) {
    suspend operator fun invoke(id: Long) = repo.deleteWater(id)
}
