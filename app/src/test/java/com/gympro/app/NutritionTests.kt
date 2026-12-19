package com.gympro.app

import com.gympro.app.data.repository.NutritionRepositoryImpl
import com.gympro.app.data.seed.FOOD_SEED
import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneOffset

private fun food(
    kcal: Float = 200f, p: Float = 10f, c: Float = 20f, f: Float = 8f, fiber: Float? = 2f,
    base: ServingUnit = ServingUnit.G, serving: ServingUnit = ServingUnit.G, size: Float = 100f, unitBase: Float = 1f
) = Food(1, "x", "x", null, "OTHER", Nutrients(kcal, p, c, f, fiber), base, serving, size, unitBase, FoodSource.ESTIMATE, false)

private fun entry(id: Long, meal: String, kcal: Float, p: Float, at: Long, fiber: Float? = null) =
    MealEntry(id, 1, "f", null, meal, 1f, ServingUnit.G, Nutrients(kcal, p, 0f, 0f, fiber), at)

class FoodSeedTest {
    private val validCategories = FoodCategory.values().map { it.name }.toSet()

    @Test fun slugsAreUnique() = assertEquals(FOOD_SEED.size, FOOD_SEED.map { it.slug }.toSet().size)

    @Test fun everyFoodHasBothNamesAndValidUnits() {
        FOOD_SEED.forEach {
            assertTrue("${it.slug} English name", it.name.isNotBlank())
            assertTrue("${it.slug} Urdu name", it.nameUr.isNotBlank())
            assertTrue("${it.slug} category", it.category in validCategories)
            assertTrue("${it.slug} base unit", it.baseUnit == "G" || it.baseUnit == "ML")
            assertTrue("${it.slug} serving unit", ServingUnit.values().any { u -> u.name == it.servingUnit })
            assertTrue("${it.slug} serving size", it.servingSize > 0f)
            assertTrue("${it.slug} unit amount", it.unitBaseAmount > 0f)
            if (it.servingUnit == it.baseUnit) assertEquals("${it.slug} same-unit amount", 1f, it.unitBaseAmount, 0f)
        }
    }

    @Test fun macroEnergyRoughlyMatchesCalories() {
        // Atwater check (4/4/9, fibre counted at 2 kcal/g): catches typos in the approximate values.
        FOOD_SEED.forEach {
            val estimate = 4 * it.protein + 4 * (it.carbs - it.fiber) + 2 * it.fiber + 9 * it.fat
            assertEquals("${it.slug} kcal vs macros", it.kcal.toDouble(), estimate.toDouble(), it.kcal * 0.12)
            assertTrue("${it.slug} fibre <= carbs", it.fiber <= it.carbs + 0.001f)
            assertTrue("${it.slug} non-negative", it.protein >= 0 && it.carbs >= 0 && it.fat >= 0 && it.kcal >= 0)
        }
    }

    @Test fun requiredPakistaniFoodsArePresent() {
        val needed = listOf(
            "roti", "paratha", "egg-boiled", "egg-fried", "omelette", "milk", "yogurt", "oats", "bread-white", "banana", "dates",
            "chicken-karahi", "chicken-biryani", "chicken-pulao", "daal", "beef-curry", "vegetable-curry", "chapati", "rice-cooked", "salad",
            "chana-boiled", "chicken-grilled", "chicken-curry", "fish-cooked", "mixed-vegetables", "apple", "orange", "almonds", "walnuts",
            "peanuts", "chicken-breast", "beef-cooked", "potato-boiled", "sweet-potato", "beans-boiled", "lentils-boiled"
        )
        val slugs = FOOD_SEED.map { it.slug }.toSet()
        needed.forEach { assertTrue("missing $it", it in slugs) }
    }
}

class QuantityMathTest {
    @Test fun hundredGramsToOneHundredFiftyGrams() {
        val f = food(kcal = 200f)
        assertEquals(300f, f.nutrientsFor(150f, ServingUnit.G).kcal, 0.001f)
        assertEquals(200f, f.nutrientsFor(100f, ServingUnit.G).kcal, 0.001f)
        assertEquals(0f, f.nutrientsFor(0f, ServingUnit.G).kcal, 0.001f)
    }

    @Test fun macrosScaleTogether() {
        val n = food(kcal = 200f, p = 10f, c = 20f, f = 8f, fiber = 2f).nutrientsFor(150f, ServingUnit.G)
        assertEquals(15f, n.protein, 0.001f); assertEquals(30f, n.carbs, 0.001f)
        assertEquals(12f, n.fat, 0.001f); assertEquals(3f, n.fiber!!, 0.001f)
    }

    @Test fun householdUnitsUseTheFoodsOwnSize() {
        // roti: 300 kcal / 100 g, 1 piece = 40 g
        val roti = food(kcal = 300f, serving = ServingUnit.PIECE, size = 1f, unitBase = 40f)
        assertEquals(120f, roti.nutrientsFor(1f, ServingUnit.PIECE).kcal, 0.001f)
        assertEquals(240f, roti.nutrientsFor(2f, ServingUnit.PIECE).kcal, 0.001f)
        assertEquals(150f, roti.nutrientsFor(50f, ServingUnit.G).kcal, 0.001f)
        assertEquals(40f, roti.baseAmountFor(1f, ServingUnit.PIECE), 0.001f)
        assertEquals(listOf(ServingUnit.PIECE, ServingUnit.G), roti.unitOptions())
    }

    @Test fun volumeFoodsStayInMillilitres() {
        val milk = food(kcal = 61f, base = ServingUnit.ML, serving = ServingUnit.GLASS, size = 1f, unitBase = 240f)
        assertEquals(146.4f, milk.nutrientsFor(1f, ServingUnit.GLASS).kcal, 0.01f)
        assertEquals(61f, milk.nutrientsFor(100f, ServingUnit.ML).kcal, 0.001f)
    }

    @Test fun missingFibreStaysUnknownInsteadOfZero() {
        val n = food(fiber = null).nutrientsFor(100f, ServingUnit.G)
        assertNull(n.fiber)
        assertNull((n + n).fiber)
        assertEquals(2f, (n + Nutrients(fiber = 2f)).fiber!!, 0.001f)
    }

    @Test fun displayNameFallsBackToEnglish() {
        val f = food().copy(name = "Roti", nameUr = "روٹی")
        assertEquals("روٹی", f.displayName(true)); assertEquals("Roti", f.displayName(false))
        assertEquals("Roti", f.copy(nameUr = null).displayName(true))
    }

    @Test fun customFoodStoredPerHundredRoundTrips() {
        // A custom food typed as "250 kcal for 150 g" is stored per 100 g and must give 250 kcal back for 150 g.
        val per100 = 250f * 100f / 150f
        val f = food(kcal = per100, serving = ServingUnit.G, size = 150f)
        assertEquals(250f, f.defaultServing().kcal, 0.01f)
    }
}

class CalorieCalculatorTest {
    private fun inputs(g: Gender?, age: Int, h: Float, w: Float, a: ActivityLevel, goal: NutritionGoal) = CalorieInputs(g, age, h, w, a, goal)

    @Test fun mifflinStJeorForMenWomenAndUnknown() {
        assertEquals(1748.75, CalorieCalculator.bmr(Gender.MALE, 30, 175f, 80f), 0.01)
        assertEquals(1214.0, CalorieCalculator.bmr(Gender.FEMALE, 25, 160f, 50f), 0.01)
        assertEquals(1297.0, CalorieCalculator.bmr(null, 25, 160f, 50f), 0.01) // midpoint of +5 / -161
    }

    @Test fun maintenanceUsesActivityMultiplier() {
        val e = CalorieCalculator.estimate(inputs(Gender.MALE, 30, 175f, 80f, ActivityLevel.LIGHT, NutritionGoal.MAINTENANCE))!!
        assertEquals(1749, e.bmr); assertEquals(2405, e.maintenance); assertEquals(2400, e.suggested)
    }

    @Test fun goalsAdjustConservatively() {
        val gain = CalorieCalculator.estimate(inputs(Gender.MALE, 30, 175f, 80f, ActivityLevel.LIGHT, NutritionGoal.MUSCLE_GAIN))!!
        val loss = CalorieCalculator.estimate(inputs(Gender.MALE, 30, 175f, 80f, ActivityLevel.LIGHT, NutritionGoal.FAT_LOSS))!!
        assertEquals(2640, gain.suggested)
        assertEquals(2040, loss.suggested)
        assertTrue(gain.suggested - gain.maintenance <= 300)
        assertTrue(loss.maintenance - loss.suggested <= 500)
    }

    @Test fun deficitNeverExceedsFiveHundredEvenForVeryActiveHeavyUsers() {
        val e = CalorieCalculator.estimate(inputs(Gender.MALE, 25, 190f, 140f, ActivityLevel.VERY_ACTIVE, NutritionGoal.FAT_LOSS))!!
        assertTrue(e.maintenance - e.suggested <= 505) // 500 + rounding to 10
    }

    @Test fun suggestionIsNotPushedBelowSafeFloor() {
        val e = CalorieCalculator.estimate(inputs(Gender.FEMALE, 25, 160f, 50f, ActivityLevel.SEDENTARY, NutritionGoal.FAT_LOSS))!!
        assertTrue(e.suggested >= 1200)
        // A very small, older person: floor is above maintenance, so the target stops at maintenance (no deficit), flagged as raised.
        val small = CalorieCalculator.estimate(inputs(Gender.FEMALE, 60, 150f, 40f, ActivityLevel.SEDENTARY, NutritionGoal.FAT_LOSS))!!
        assertTrue(small.suggested <= small.maintenance + 5)
        assertTrue(small.raisedToFloor)
    }

    @Test fun outOfRangeInputsGiveNoEstimate() {
        assertNull(CalorieCalculator.estimate(inputs(Gender.MALE, 10, 175f, 80f, ActivityLevel.LIGHT, NutritionGoal.MAINTENANCE)))
        assertNull(CalorieCalculator.estimate(inputs(Gender.MALE, 30, 20f, 80f, ActivityLevel.LIGHT, NutritionGoal.MAINTENANCE)))
        assertNull(CalorieCalculator.estimate(inputs(Gender.MALE, 30, 175f, 5f, ActivityLevel.LIGHT, NutritionGoal.MAINTENANCE)))
    }

    @Test fun warningsForUnsafeTargets() {
        val w = CalorieCalculator.warnings(1000, bmr = 1500, maintenance = 2200, gender = Gender.FEMALE)
        assertTrue(TargetWarning.BELOW_SAFE_MINIMUM in w); assertTrue(TargetWarning.BELOW_BMR in w); assertTrue(TargetWarning.LARGE_DEFICIT in w)
        assertTrue(CalorieCalculator.warnings(2100, 1500, 2200, Gender.MALE).isEmpty())
        assertTrue(TargetWarning.LARGE_SURPLUS in CalorieCalculator.warnings(3200, 1700, 2400, Gender.MALE))
        assertTrue(TargetWarning.BELOW_SAFE_MINIMUM in CalorieCalculator.warnings(1400, 1300, 1800, Gender.MALE)) // men: 1500
    }

    @Test fun goalMapping() {
        assertEquals(NutritionGoal.MUSCLE_GAIN, NutritionGoal.fromFitness(FitnessGoal.MUSCLE_GAIN))
        assertEquals(NutritionGoal.FAT_LOSS, NutritionGoal.fromFitness(FitnessGoal.FAT_LOSS))
        assertEquals(NutritionGoal.GENERAL_FITNESS, NutritionGoal.fromFitness(null))
    }
}

class MacroCalculatorTest {
    @Test fun suggestedMacrosMatchTheCalorieTarget() {
        NutritionGoal.values().forEach { goal ->
            listOf(1300 to 55f, 1800 to 65f, 2200 to 75f, 2650 to 80f, 3200 to 95f).forEach { (kcal, kg) ->
                val m = MacroCalculator.suggest(kcal, kg, goal)
                assertTrue("$goal $kcal: ${m.kcal}", Math.abs(m.kcal - kcal) <= 10)
                assertTrue(m.proteinG > 0 && m.fatG > 0 && m.carbsG >= 0)
            }
        }
    }

    @Test fun knownExample() {
        val m = MacroCalculator.suggest(2650, 80f, NutritionGoal.MUSCLE_GAIN)
        assertEquals(145, m.proteinG); assertEquals(74, m.fatG); assertEquals(351, m.carbsG); assertEquals(2650, m.kcal)
    }

    @Test fun lowCalorieTargetsKeepSomeCarbs() {
        val m = MacroCalculator.suggest(1200, 90f, NutritionGoal.FAT_LOSS) // 2 g/kg would eat the whole budget
        assertTrue(m.carbsG >= 60)
        assertTrue(Math.abs(m.kcal - 1200) <= 10)
    }

    @Test fun fibreAndWaterSuggestions() {
        assertEquals(37, MacroCalculator.fiberFor(2650)); assertEquals(20, MacroCalculator.fiberFor(1200)); assertEquals(40, MacroCalculator.fiberFor(5000))
        assertEquals(2750, MacroCalculator.suggestWaterMl(80f)); assertEquals(1750, MacroCalculator.suggestWaterMl(50f)); assertEquals(1500, MacroCalculator.suggestWaterMl(30f))
    }

    @Test fun macroEnergyDetectsMismatch() {
        val m = MacroTargets(150, 100, 50, 25) // 600 + 400 + 450 = 1450 kcal
        assertEquals(1450, m.kcal)
        assertTrue(TargetWarning.MACROS_DONT_MATCH in CalorieCalculator.warnings(2200, 1500, 2200, Gender.MALE, m))
        assertFalse(TargetWarning.MACROS_DONT_MATCH in CalorieCalculator.warnings(1450, 1000, 1450, Gender.MALE, m))
    }
}

class NutritionReportsTest {
    private val utc = ZoneOffset.UTC
    private val day = 86_400_000L

    @Test fun dailyTotalsGroupByCalendarDayAndKeepEmptyDays() {
        val entries = listOf(
            entry(1, "BREAKFAST", 300f, 10f, 1_000L), entry(2, "LUNCH", 500f, 30f, 5_000L),
            entry(3, "DINNER", 700f, 40f, 2 * day + 10L)
        )
        val days = NutritionReports.dailyTotals(entries, 0, 2, utc)
        assertEquals(3, days.size)
        assertEquals(800f, days[0].nutrients.kcal, 0.001f); assertEquals(2, days[0].entryCount)
        assertFalse(days[1].hasData); assertEquals(0f, days[1].nutrients.kcal, 0.001f)
        assertEquals(700f, days[2].nutrients.kcal, 0.001f)
    }

    @Test fun mealTotalsAndDayTotal() {
        val d = NutritionReports.day(0, listOf(entry(1, "LUNCH", 300f, 20f, 1L), entry(2, "LUNCH", 200f, 10f, 2L), entry(3, "SNACK", 100f, 1f, 3L)))
        assertEquals(600f, d.total.kcal, 0.001f)
        assertEquals(500f, d.byMeal.getValue("LUNCH").kcal, 0.001f)
        assertNull(d.byMeal["BREAKFAST"])
    }

    @Test fun averagesOnlyCountLoggedDays() {
        val entries = listOf(entry(1, "LUNCH", 1000f, 50f, 0L), entry(2, "LUNCH", 2000f, 100f, 2 * day))
        val days = NutritionReports.dailyTotals(entries, 0, 6, utc)
        assertEquals(1500f, NutritionReports.averageOverLoggedDays(days) { it.kcal }!!, 0.001f)
        assertEquals(75f, NutritionReports.averageOverLoggedDays(days) { it.protein }!!, 0.001f)
        assertNull(NutritionReports.averageOverLoggedDays(NutritionReports.dailyTotals(emptyList(), 0, 6, utc)) { it.kcal })
    }

    @Test fun remainingCaloriesCanGoNegative() {
        assertEquals(750, NutritionReports.remainingKcal(1450f, 2200))
        assertEquals(-100, NutritionReports.remainingKcal(2300f, 2200))
    }

    @Test fun waterIsGroupedPerDayWithoutLosingHistory() {
        val w = listOf(WaterEntry(1, 250, 100L), WaterEntry(2, 500, 200L), WaterEntry(3, 250, day + 5))
        val days = NutritionReports.waterByDay(w, 0, 2, utc)
        assertEquals(listOf(750, 250, 0), days.map { it.totalMl })
    }
}

class NutritionDatesTest {
    private val utc = ZoneOffset.UTC
    private val day = 86_400_000L

    @Test fun dayBoundsAreInclusiveAndContiguous() {
        assertEquals(0L, NutritionDates.startMillis(0, utc))
        assertEquals(day - 1, NutritionDates.endMillis(0, utc))
        assertEquals(0L, NutritionDates.epochDayOf(day - 1, utc))
        assertEquals(1L, NutritionDates.epochDayOf(day, utc))
    }

    @Test fun differentTimeZonesShiftTheBoundary() {
        val karachi = ZoneOffset.ofHours(5) // Pakistan Standard Time, UTC+5
        assertEquals(-5 * 3_600_000L, NutritionDates.startMillis(0, karachi))
        // 20:00 UTC on day 0 is already 01:00 on day 1 in Karachi
        assertEquals(1L, NutritionDates.epochDayOf(20 * 3_600_000L, karachi))
    }

    @Test fun backdatedEntriesLandInsideTheirDay() {
        val now = 3 * day + 1_000L
        assertEquals(now, NutritionDates.momentFor(3, now, utc))
        val past = NutritionDates.momentFor(1, now, utc)
        assertEquals(day + 12 * 3_600_000L, past)
        assertEquals(1L, NutritionDates.epochDayOf(past, utc))
    }

    @Test fun midnightRolloverIsComputed() {
        assertEquals(1L, NutritionDates.millisUntilNextDay(day - 1, utc))
        assertEquals(day, NutritionDates.millisUntilNextDay(0, utc))
    }
}

class NutritionInputTest {
    @Test fun parsesCommonFormats() {
        assertEquals(1.5f, NutritionInput.parseNonNegative("1.5")!!, 0f)
        assertEquals(1.5f, NutritionInput.parseNonNegative("1,5")!!, 0f)
        assertEquals(250f, NutritionInput.parseNonNegative(" 250 ")!!, 0f)
    }

    @Test fun parsesUrduAndArabicDigits() {
        assertEquals(250f, NutritionInput.parseNonNegative("٢٥٠")!!, 0f)
        assertEquals(1.5f, NutritionInput.parseNonNegative("۱٫۵")!!, 0f)
        assertEquals(500, NutritionInput.parseInt("۵۰۰"))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(NutritionInput.parseNonNegative("")); assertNull(NutritionInput.parseNonNegative("abc"))
        assertNull(NutritionInput.parseNonNegative("-3")); assertNull(NutritionInput.parseNonNegative("NaN"))
        assertNull(NutritionInput.parseInt("1.5")); assertNull(NutritionInput.parseInt("-1"))
    }
}

class NutritionRepositoryHelpersTest {
    @Test fun likeWildcardsAreEscaped() {
        assertEquals("50\\%", NutritionRepositoryImpl.escapeLike("50%"))
        assertEquals("a\\_b", NutritionRepositoryImpl.escapeLike("a_b"))
        assertEquals("\\\\", NutritionRepositoryImpl.escapeLike("\\"))
        assertEquals("roti", NutritionRepositoryImpl.escapeLike("roti"))
        assertEquals("روٹی", NutritionRepositoryImpl.escapeLike("روٹی"))
    }

    @Test fun quantityValidation() {
        assertTrue(NutritionRepositoryImpl.isValidQuantity(0.5f))
        assertFalse(NutritionRepositoryImpl.isValidQuantity(0f))
        assertFalse(NutritionRepositoryImpl.isValidQuantity(-1f))
        assertFalse(NutritionRepositoryImpl.isValidQuantity(Float.NaN))
        assertFalse(NutritionRepositoryImpl.isValidQuantity(1_000_000f))
    }

    @Test fun mealKeysMatchTheUiEnum() {
        assertEquals(listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK"), MealKeys.all)
        assertEquals(MealKeys.all, com.gympro.app.presentation.screens.MealType.values().map { it.key })
    }
}
