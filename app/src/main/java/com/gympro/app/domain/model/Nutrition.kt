package com.gympro.app.domain.model

import kotlin.math.max

/** Meal slots, stored as these strings in MealEntryEntity.mealType (same keys as the UI's MealType enum). */
object MealKeys {
    const val BREAKFAST = "BREAKFAST"
    const val LUNCH = "LUNCH"
    const val DINNER = "DINNER"
    const val SNACK = "SNACK"
    val all = listOf(BREAKFAST, LUNCH, DINNER, SNACK)
    fun isValid(key: String?) = key in all
}

/** Where a food's numbers come from. Nothing in the app is laboratory verified. */
object FoodSource {
    /** Built-in rounded approximation. */
    const val ESTIMATE = "ESTIMATE"
    /** Typed in by the user (custom food). */
    const val USER = "USER"
}

enum class FoodCategory {
    GRAINS, PROTEIN, DAIRY, FRUITS, VEGETABLES, LEGUMES, NUTS, DISHES, SNACKS, BEVERAGES, FATS, CUSTOM, OTHER;

    companion object {
        fun from(value: String?): FoodCategory? = values().firstOrNull { it.name == value }
    }
}

/**
 * Units a food can be measured in. [isMeasure] units (g, ml) are real weights/volumes; the others are household
 * units whose size is defined per food (Food.unitBaseAmount).
 */
enum class ServingUnit(val isMeasure: Boolean) {
    G(true), ML(true), PIECE(false), SLICE(false), CUP(false), BOWL(false), PLATE(false),
    GLASS(false), TBSP(false), TSP(false), HANDFUL(false), SCOOP(false);

    companion object {
        fun from(value: String?): ServingUnit = values().firstOrNull { it.name == value } ?: G
    }
}

/**
 * Energy and macros. Fibre is nullable on purpose: null means "no data", which is different from 0 g, and a sum
 * of nulls stays null (the dashboard then shows "no fibre data" instead of an invented 0).
 */
data class Nutrients(
    val kcal: Float = 0f,
    val protein: Float = 0f,
    val carbs: Float = 0f,
    val fat: Float = 0f,
    val fiber: Float? = null
) {
    operator fun plus(o: Nutrients) = Nutrients(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat,
        if (fiber == null && o.fiber == null) null else (fiber ?: 0f) + (o.fiber ?: 0f)
    )

    operator fun times(factor: Float) = Nutrients(kcal * factor, protein * factor, carbs * factor, fat * factor, fiber?.let { it * factor })

    companion object {
        val ZERO = Nutrients()
    }
}

/** A food from the built-in database or created by the user. [per100] is per 100 [baseUnit]. */
data class Food(
    val id: Long,
    val slug: String?,
    val name: String,
    val nameUr: String?,
    val category: String,
    val per100: Nutrients,
    val baseUnit: ServingUnit,
    val servingUnit: ServingUnit,
    /** Default quantity offered, in [servingUnit] (e.g. 1 piece, 100 g). */
    val servingSize: Float,
    /** How many [baseUnit]s one [servingUnit] equals (1 piece of roti = 40 g). 1 when both units are the same. */
    val unitBaseAmount: Float,
    val source: String,
    val isCustom: Boolean
) {
    val isApproximate: Boolean get() = source == FoodSource.ESTIMATE

    fun displayName(urdu: Boolean): String = if (urdu && !nameUr.isNullOrBlank()) nameUr else name

    /** Units the user may pick: the household serving unit (if any) and the base measure. */
    fun unitOptions(): List<ServingUnit> = if (servingUnit == baseUnit) listOf(baseUnit) else listOf(servingUnit, baseUnit)

    /** [quantity] of [unit] expressed in base units. */
    fun baseAmountFor(quantity: Float, unit: ServingUnit): Float =
        if (unit == baseUnit) quantity else if (unit == servingUnit) quantity * unitBaseAmount else quantity

    /** Nutrition of [quantity] [unit]: per-100 values scaled by the base amount (100 g = 200 kcal -> 150 g = 300 kcal). */
    fun nutrientsFor(quantity: Float, unit: ServingUnit): Nutrients =
        per100 * (max(0f, baseAmountFor(quantity, unit)) / 100f)

    fun defaultServing(): Nutrients = nutrientsFor(servingSize, servingUnit)
}

/** One logged food. Nutrition is a snapshot taken when logged, so editing a custom food later never rewrites history. */
data class MealEntry(
    val id: Long,
    val foodId: Long,
    val foodName: String,
    val foodNameUr: String?,
    val mealType: String,
    val quantity: Float,
    val unit: ServingUnit,
    val nutrients: Nutrients,
    val loggedAt: Long
) {
    fun displayName(urdu: Boolean): String = if (urdu && !foodNameUr.isNullOrBlank()) foodNameUr else foodName
}

data class WaterEntry(val id: Long, val amountMl: Int, val loggedAt: Long)

/** Fields of the custom-food form. Nutrition values are PER the given serving quantity + unit, as typed. */
data class CustomFoodDraft(
    val id: Long = 0,
    val name: String,
    val nameUr: String? = null,
    val servingQuantity: Float,
    val servingUnit: ServingUnit,
    val calories: Float,
    val protein: Float,
    val carbs: Float,
    val fat: Float,
    val fiber: Float? = null
)

enum class NutritionGoal {
    MUSCLE_GAIN, FAT_LOSS, MAINTENANCE, GENERAL_FITNESS;

    companion object {
        fun from(value: String?): NutritionGoal? = values().firstOrNull { it.name == value }

        /** Starting point only: maps the onboarding fitness goal to the closest nutrition goal. The user can change it. */
        fun fromFitness(goal: FitnessGoal?): NutritionGoal = when (goal) {
            FitnessGoal.MUSCLE_GAIN -> MUSCLE_GAIN
            FitnessGoal.FAT_LOSS -> FAT_LOSS
            FitnessGoal.STRENGTH -> MAINTENANCE
            FitnessGoal.BODY_TRANSFORMATION, FitnessGoal.GENERAL_FITNESS, null -> GENERAL_FITNESS
        }
    }
}

enum class ActivityLevel(val factor: Double) {
    SEDENTARY(1.2), LIGHT(1.375), MODERATE(1.55), VERY_ACTIVE(1.725);

    companion object {
        fun from(value: String?): ActivityLevel? = values().firstOrNull { it.name == value }
    }
}

/** The saved calorie + macro targets (one row). Every calorie number here is an ESTIMATE the user may override. */
data class NutritionTarget(
    val goal: NutritionGoal,
    val activity: ActivityLevel,
    val gender: String?,
    val ageYears: Int,
    val heightCm: Float,
    val weightKg: Float,
    val bmrKcal: Int,
    val maintenanceKcal: Int,
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    /** True when the user typed their own calorie figure instead of using the suggestion. */
    val caloriesCustom: Boolean,
    val updatedAt: Long
)

/** Everything for one calendar day. */
data class DayNutrition(
    val epochDay: Long,
    val entries: List<MealEntry>,
    val total: Nutrients,
    val byMeal: Map<String, Nutrients>
)

/** Totals for one day of a report range (days without entries are included, with zero totals). */
data class DayTotals(val epochDay: Long, val nutrients: Nutrients, val entryCount: Int) {
    val hasData: Boolean get() = entryCount > 0
}

data class WaterDay(val epochDay: Long, val totalMl: Int)
