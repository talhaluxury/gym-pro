package com.gympro.app.data.repository

import com.gympro.app.data.local.dao.MealEntryRow
import com.gympro.app.data.local.entity.FoodItemEntity
import com.gympro.app.data.local.entity.NutritionTargetEntity
import com.gympro.app.data.local.entity.WaterEntryEntity
import com.gympro.app.domain.model.ActivityLevel
import com.gympro.app.domain.model.Food
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.NutritionGoal
import com.gympro.app.domain.model.NutritionTarget
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.model.WaterEntry

fun FoodItemEntity.toDomain() = Food(
    id = id, slug = slug, name = name, nameUr = nameUr, category = category,
    per100 = Nutrients(caloriesPer100g, proteinPer100g, carbsPer100g, fatPer100g, fiberPer100g),
    baseUnit = ServingUnit.from(baseUnit), servingUnit = ServingUnit.from(servingUnit),
    servingSize = servingSize, unitBaseAmount = unitBaseAmount, source = source, isCustom = isCustom
)

fun MealEntryRow.toDomain() = MealEntry(
    id = entry.id, foodId = entry.foodItemId, foodName = foodName, foodNameUr = foodNameUr,
    mealType = entry.mealType, quantity = entry.quantity, unit = ServingUnit.from(entry.unit),
    nutrients = Nutrients(entry.caloriesKcal, entry.proteinG, entry.carbsG, entry.fatG, entry.fiberG),
    loggedAt = entry.loggedAt
)

fun WaterEntryEntity.toDomain() = WaterEntry(id, amountMl, loggedAt)

fun NutritionTargetEntity.toDomain() = NutritionTarget(
    goal = NutritionGoal.from(goal) ?: NutritionGoal.GENERAL_FITNESS,
    activity = ActivityLevel.from(activityLevel) ?: ActivityLevel.LIGHT,
    gender = gender, ageYears = ageYears, heightCm = heightCm, weightKg = weightKg,
    bmrKcal = bmrKcal, maintenanceKcal = maintenanceKcal, calories = caloriesTarget,
    proteinG = proteinG, carbsG = carbsG, fatG = fatG, fiberG = fiberG,
    caloriesCustom = caloriesCustom, updatedAt = updatedAt
)

fun NutritionTarget.toEntity() = NutritionTargetEntity(
    id = 1, goal = goal.name, activityLevel = activity.name, gender = gender, ageYears = ageYears,
    heightCm = heightCm, weightKg = weightKg, bmrKcal = bmrKcal, maintenanceKcal = maintenanceKcal,
    caloriesTarget = calories, proteinG = proteinG, carbsG = carbsG, fatG = fatG, fiberG = fiberG,
    caloriesCustom = caloriesCustom, updatedAt = updatedAt
)
