package com.gympro.app.data.repository

import androidx.room.withTransaction
import com.gympro.app.data.local.dao.FoodItemDao
import com.gympro.app.data.local.dao.MealEntryDao
import com.gympro.app.data.local.dao.NutritionTargetDao
import com.gympro.app.data.local.dao.WaterEntryDao
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.data.local.entity.FoodItemEntity
import com.gympro.app.data.local.entity.MealEntryEntity
import com.gympro.app.data.local.entity.WaterEntryEntity
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.CustomFoodDraft
import com.gympro.app.domain.model.FoodCategory
import com.gympro.app.domain.model.FoodSource
import com.gympro.app.domain.model.Food
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.MealKeys
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.model.WaterEntry
import com.gympro.app.domain.repository.NutritionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class NutritionRepositoryImpl @Inject constructor(
    private val db: GymProDatabase,
    private val foods: FoodItemDao,
    private val meals: MealEntryDao,
    private val targets: NutritionTargetDao,
    private val water: WaterEntryDao,
    private val settings: SettingsDataStore
) : NutritionRepository {

    // ---- foods ----
    override fun observeFoods(query: String, category: String?): Flow<List<Food>> =
        foods.observeFiltered(escapeLike(query.trim()), category).map { list -> list.map { it.toDomain() } }

    override fun observeFood(id: Long): Flow<Food?> = foods.observeById(id).map { it?.toDomain() }

    override suspend fun getFood(id: Long): Food? = foods.getById(id)?.toDomain()

    override suspend fun saveCustomFood(draft: CustomFoodDraft): Long {
        val name = draft.name.trim()
        val qty = draft.servingQuantity
        if (name.isEmpty() || qty <= 0f || draft.calories < 0f || draft.protein < 0f || draft.carbs < 0f || draft.fat < 0f ||
            (draft.fiber ?: 0f) < 0f
        ) return 0L
        // The user types nutrition for "qty unit". Store it per 100 base units so every food uses the same maths.
        // g / ml are real measures. A household unit (piece, cup, ...) becomes its own base unit: 100 "pieces" of
        // values, scaled back to one serving when displayed.
        val factor = 100f / qty
        val unit = draft.servingUnit.name
        val entity = FoodItemEntity(
            id = draft.id,
            name = name,
            caloriesPer100g = draft.calories * factor,
            proteinPer100g = draft.protein * factor,
            carbsPer100g = draft.carbs * factor,
            fatPer100g = draft.fat * factor,
            isCustom = true,
            slug = null,
            nameUr = draft.nameUr?.trim()?.ifEmpty { null },
            category = FoodCategory.CUSTOM.name,
            fiberPer100g = draft.fiber?.let { it * factor },
            baseUnit = unit,
            servingUnit = unit,
            servingSize = qty,
            unitBaseAmount = 1f,
            source = FoodSource.USER,
            isArchived = false
        )
        return if (draft.id == 0L) foods.insert(entity)
        else {
            val existing = foods.getById(draft.id)
            if (existing == null || !existing.isCustom) return 0L
            foods.update(entity)
            draft.id
        }
    }

    override suspend fun deleteCustomFood(id: Long): Boolean = db.withTransaction {
        val food = foods.getById(id) ?: return@withTransaction false
        if (!food.isCustom) return@withTransaction false
        if (foods.entryCountFor(id) > 0) foods.archiveCustomById(id) > 0 else foods.deleteCustomById(id) > 0
    }

    // ---- meals ----
    override fun observeMealEntries(fromEpochDay: Long, toEpochDay: Long): Flow<List<MealEntry>> =
        meals.observeRowsBetween(NutritionDates.startMillis(fromEpochDay), NutritionDates.endMillis(toEpochDay))
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun getMealEntry(id: Long): MealEntry? {
        val entry = meals.getById(id) ?: return null
        val food = foods.getById(entry.foodItemId) ?: return null
        return com.gympro.app.data.local.dao.MealEntryRow(entry, food.name, food.nameUr).toDomain()
    }

    override suspend fun addMealEntry(foodId: Long, mealType: String, quantity: Float, unit: ServingUnit, epochDay: Long): Long {
        if (!MealKeys.isValid(mealType) || !isValidQuantity(quantity)) return 0L
        val food = foods.getById(foodId)?.toDomain() ?: return 0L
        val n = food.nutrientsFor(quantity, unit)
        return meals.insert(
            MealEntryEntity(
                foodItemId = foodId, mealType = mealType,
                quantityGrams = food.baseAmountFor(quantity, unit),
                loggedAt = NutritionDates.momentFor(epochDay, System.currentTimeMillis()),
                quantity = quantity, unit = unit.name,
                caloriesKcal = n.kcal, proteinG = n.protein, carbsG = n.carbs, fatG = n.fat, fiberG = n.fiber
            )
        )
    }

    override suspend fun updateMealEntry(id: Long, mealType: String, quantity: Float, unit: ServingUnit): Boolean {
        if (!MealKeys.isValid(mealType) || !isValidQuantity(quantity)) return false
        val entry = meals.getById(id) ?: return false
        val food = foods.getById(entry.foodItemId)?.toDomain() ?: return false
        // Re-compute from the food's CURRENT values: editing an entry is the user saying "this is what I ate now".
        val n = food.nutrientsFor(quantity, unit)
        meals.update(
            entry.copy(
                mealType = mealType, quantity = quantity, unit = unit.name,
                quantityGrams = food.baseAmountFor(quantity, unit),
                caloriesKcal = n.kcal, proteinG = n.protein, carbsG = n.carbs, fatG = n.fat, fiberG = n.fiber
            )
        )
        return true
    }

    override suspend fun deleteMealEntry(id: Long) = meals.deleteById(id)

    // ---- targets ----
    override fun observeTarget(): Flow<NutritionTarget?> = targets.observe().map { it?.toDomain() }

    override suspend fun saveTarget(target: NutritionTarget) = targets.upsert(target.toEntity())

    override fun observeWaterGoal(): Flow<Int?> = settings.waterGoalMl

    override suspend fun setWaterGoal(ml: Int) {
        if (ml in MIN_WATER_GOAL_ML..MAX_WATER_GOAL_ML) settings.setWaterGoalMl(ml)
    }

    // ---- water ----
    override fun observeWater(fromEpochDay: Long, toEpochDay: Long): Flow<List<WaterEntry>> =
        water.observeBetween(NutritionDates.startMillis(fromEpochDay), NutritionDates.endMillis(toEpochDay))
            .map { list -> list.map { it.toDomain() } }

    override suspend fun addWater(amountMl: Int, epochDay: Long): Boolean {
        if (amountMl !in 1..MAX_WATER_ENTRY_ML) return false
        water.insert(WaterEntryEntity(amountMl = amountMl, loggedAt = NutritionDates.momentFor(epochDay, System.currentTimeMillis())))
        return true
    }

    override suspend fun deleteWater(id: Long) = water.deleteById(id)

    companion object {
        const val MAX_QUANTITY = 100_000f
        const val MIN_WATER_GOAL_ML = 500
        const val MAX_WATER_GOAL_ML = 10_000
        const val MAX_WATER_ENTRY_ML = 5_000

        fun isValidQuantity(q: Float) = q > 0f && q <= MAX_QUANTITY && !q.isNaN()

        /** Escapes LIKE wildcards so searching for "50%" or "a_b" matches the literal text (the DAO uses ESCAPE '\'). */
        fun escapeLike(q: String): String = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    }
}
