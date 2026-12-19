package com.gympro.app.domain.logic

import com.gympro.app.domain.model.ActivityLevel
import com.gympro.app.domain.model.Gender
import com.gympro.app.domain.model.NutritionGoal
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

data class CalorieInputs(
    val gender: Gender?,
    val ageYears: Int,
    val heightCm: Float,
    val weightKg: Float,
    val activity: ActivityLevel,
    val goal: NutritionGoal
)

/** All numbers are ESTIMATES. [floor] is the lowest calorie figure the app suggests without a warning. */
data class CalorieEstimate(val bmr: Int, val maintenance: Int, val suggested: Int, val floor: Int, val raisedToFloor: Boolean)

data class MacroTargets(val proteinG: Int, val carbsG: Int, val fatG: Int, val fiberG: Int) {
    /** Energy implied by the macros (4 / 4 / 9 kcal per gram). Fibre is already part of carbohydrate. */
    val kcal: Int get() = 4 * proteinG + 4 * carbsG + 9 * fatG
}

enum class TargetWarning {
    /** Below 1,200 kcal (women) / 1,500 kcal (men) / 1,350 kcal (unknown sex). */
    BELOW_SAFE_MINIMUM,
    /** Below the estimated basal metabolic rate. */
    BELOW_BMR,
    /** More than 25% under the estimated maintenance calories. */
    LARGE_DEFICIT,
    /** More than 25% over the estimated maintenance calories. */
    LARGE_SURPLUS,
    /** The macro grams add up to a different number of kcal than the calorie target (more than 10% apart). */
    MACROS_DONT_MATCH
}

object CalorieCalculator {
    const val MIN_AGE = 14
    const val MAX_AGE = 100
    const val MIN_HEIGHT_CM = 100f
    const val MAX_HEIGHT_CM = 250f
    const val MIN_WEIGHT_KG = 30f
    const val MAX_WEIGHT_KG = 300f

    private const val FLOOR_FEMALE = 1200
    private const val FLOOR_MALE = 1500
    private const val FLOOR_UNKNOWN = 1350

    /** Mifflin-St Jeor: 10*kg + 6.25*cm - 5*age + 5 (men) / - 161 (women). Unknown sex uses the midpoint (-78). */
    fun bmr(gender: Gender?, ageYears: Int, heightCm: Float, weightKg: Float): Double {
        val sexOffset = when (gender) {
            Gender.MALE -> 5.0
            Gender.FEMALE -> -161.0
            null -> -78.0
        }
        return 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears + sexOffset
    }

    fun floorFor(gender: Gender?): Int = when (gender) {
        Gender.MALE -> FLOOR_MALE
        Gender.FEMALE -> FLOOR_FEMALE
        null -> FLOOR_UNKNOWN
    }

    fun isValid(i: CalorieInputs): Boolean =
        i.ageYears in MIN_AGE..MAX_AGE && i.heightCm in MIN_HEIGHT_CM..MAX_HEIGHT_CM && i.weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG

    /**
     * Conservative goal adjustment on top of maintenance:
     *  - fat loss: 15% below maintenance, never more than 500 kcal/day (roughly 0.4 kg a week at most)
     *  - muscle gain: 10% above maintenance, never more than 300 kcal/day
     *  - maintenance / general fitness: maintenance
     * The result is never pushed under the safe floor (but never above maintenance for fat loss either).
     */
    fun estimate(i: CalorieInputs): CalorieEstimate? {
        if (!isValid(i)) return null
        val bmr = bmr(i.gender, i.ageYears, i.heightCm, i.weightKg)
        val maintenance = bmr * i.activity.factor
        val raw = when (i.goal) {
            NutritionGoal.FAT_LOSS -> maintenance - min(maintenance * 0.15, 500.0)
            NutritionGoal.MUSCLE_GAIN -> maintenance + min(maintenance * 0.10, 300.0)
            NutritionGoal.MAINTENANCE, NutritionGoal.GENERAL_FITNESS -> maintenance
        }
        val floor = floorFor(i.gender)
        val minAllowed = min(floor.toDouble(), maintenance)
        val clamped = maxOf(raw, minAllowed)
        val rounded = roundTo10(clamped)
        return CalorieEstimate(
            bmr = bmr.roundToInt(),
            maintenance = maintenance.roundToInt(),
            suggested = rounded,
            floor = floor,
            raisedToFloor = clamped > raw + 0.5
        )
    }

    private fun roundTo10(v: Double): Int = ((v / 10.0).roundToInt()) * 10

    /** Warnings for a calorie target (suggested or user-typed). An empty list means nothing unusual. */
    fun warnings(calories: Int, bmr: Int, maintenance: Int, gender: Gender?, macros: MacroTargets? = null): List<TargetWarning> {
        val out = mutableListOf<TargetWarning>()
        if (calories < floorFor(gender)) out += TargetWarning.BELOW_SAFE_MINIMUM
        if (calories < bmr) out += TargetWarning.BELOW_BMR
        if (maintenance > 0) {
            if (calories < maintenance * 0.75) out += TargetWarning.LARGE_DEFICIT
            if (calories > maintenance * 1.25) out += TargetWarning.LARGE_SURPLUS
        }
        if (macros != null && calories > 0 && abs(macros.kcal - calories) > calories * 0.10) out += TargetWarning.MACROS_DONT_MATCH
        return out
    }
}

object MacroCalculator {
    private const val MIN_CARBS_G = 80
    private const val MIN_PROTEIN_PER_KG = 1.2

    private fun proteinPerKg(goal: NutritionGoal): Double = when (goal) {
        NutritionGoal.MUSCLE_GAIN -> 1.8
        NutritionGoal.FAT_LOSS -> 2.0
        NutritionGoal.MAINTENANCE, NutritionGoal.GENERAL_FITNESS -> 1.4
    }

    private fun fatShare(goal: NutritionGoal): Double = when (goal) {
        NutritionGoal.MUSCLE_GAIN, NutritionGoal.FAT_LOSS -> 0.25
        NutritionGoal.MAINTENANCE, NutritionGoal.GENERAL_FITNESS -> 0.30
    }

    /** About 14 g of fibre per 1,000 kcal, kept within 20-40 g. */
    fun fiberFor(calories: Int): Int = (calories / 1000.0 * 14.0).roundToInt().coerceIn(20, 40)

    /**
     * Goal-based STARTING suggestion that always adds up to [calories] (protein and fat are set first, carbohydrate
     * is the remainder, so the energy of the macros matches the calorie target to within rounding).
     * If the remainder would leave under 80 g of carbs, fat is cut to 20% and then protein is lowered towards
     * 1.2 g/kg.
     */
    fun suggest(calories: Int, weightKg: Float, goal: NutritionGoal): MacroTargets {
        var protein = roundTo5(proteinPerKg(goal) * weightKg)
        var fat = (calories * fatShare(goal) / 9.0).roundToInt()
        var carbs = ((calories - 4 * protein - 9 * fat) / 4.0).roundToInt()
        if (carbs < MIN_CARBS_G) {
            fat = (calories * 0.20 / 9.0).roundToInt()
            carbs = ((calories - 4 * protein - 9 * fat) / 4.0).roundToInt()
        }
        if (carbs < MIN_CARBS_G) {
            protein = minOf(protein, roundTo5(MIN_PROTEIN_PER_KG * weightKg))
            carbs = ((calories - 4 * protein - 9 * fat) / 4.0).roundToInt()
        }
        return MacroTargets(protein, carbs.coerceAtLeast(0), fat, fiberFor(calories))
    }

    /** Percentage of energy from each macro, for display. */
    fun energyShares(m: MacroTargets): Triple<Int, Int, Int> {
        val total = m.kcal
        if (total <= 0) return Triple(0, 0, 0)
        return Triple(
            (4.0 * m.proteinG * 100 / total).roundToInt(),
            (4.0 * m.carbsG * 100 / total).roundToInt(),
            (9.0 * m.fatG * 100 / total).roundToInt()
        )
    }

    private fun roundTo5(v: Double): Int = ((v / 5.0).roundToInt()) * 5

    /** Suggested daily water in ml: 35 ml per kg, rounded to 250 ml, within 1,500-4,000 ml. */
    fun suggestWaterMl(weightKg: Float): Int = ((weightKg * 35.0 / 250.0).roundToInt() * 250).coerceIn(1500, 4000)
}
