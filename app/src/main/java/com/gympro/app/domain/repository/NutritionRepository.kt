package com.gympro.app.domain.repository

import com.gympro.app.domain.model.CustomFoodDraft
import com.gympro.app.domain.model.Food
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.model.WaterEntry
import kotlinx.coroutines.flow.Flow

/** Single entry point to everything nutrition related. All data is local (Room + DataStore); nothing needs a network. */
interface NutritionRepository {
    // ---- foods ----
    /** Search by English or Urdu name; [category] null = all, "CUSTOM" = the user's own foods. */
    fun observeFoods(query: String, category: String?): Flow<List<Food>>
    fun observeFood(id: Long): Flow<Food?>
    suspend fun getFood(id: Long): Food?
    /** Creates (id == 0) or updates a custom food. Returns its id. */
    suspend fun saveCustomFood(draft: CustomFoodDraft): Long
    /** Deletes a custom food; if logged meals still reference it, it is archived (hidden) so history stays intact. Built-in foods cannot be deleted. */
    suspend fun deleteCustomFood(id: Long): Boolean

    // ---- meals (a day = a calendar day in the device time zone) ----
    fun observeMealEntries(fromEpochDay: Long, toEpochDay: Long): Flow<List<MealEntry>>
    suspend fun getMealEntry(id: Long): MealEntry?
    /** Returns the new entry id, or 0 when the food, meal or quantity is invalid. */
    suspend fun addMealEntry(foodId: Long, mealType: String, quantity: Float, unit: ServingUnit, epochDay: Long): Long
    /** Changes meal / quantity / unit of an entry and re-computes its nutrition from the food. Returns false when invalid. */
    suspend fun updateMealEntry(id: Long, mealType: String, quantity: Float, unit: ServingUnit): Boolean
    suspend fun deleteMealEntry(id: Long)

    // ---- targets ----
    fun observeTarget(): Flow<NutritionTarget?>
    suspend fun saveTarget(target: NutritionTarget)
    /** Daily water goal in ml, or null when never set. */
    fun observeWaterGoal(): Flow<Int?>
    suspend fun setWaterGoal(ml: Int)

    // ---- water ----
    fun observeWater(fromEpochDay: Long, toEpochDay: Long): Flow<List<WaterEntry>>
    /** Returns false for a non-positive or absurd amount. */
    suspend fun addWater(amountMl: Int, epochDay: Long): Boolean
    suspend fun deleteWater(id: Long)
}
