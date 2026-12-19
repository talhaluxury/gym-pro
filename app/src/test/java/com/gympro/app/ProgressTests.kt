package com.gympro.app

import com.gympro.app.domain.logic.AxisScale
import com.gympro.app.domain.logic.BmiCalculator
import com.gympro.app.domain.logic.ChartBuilder
import com.gympro.app.domain.logic.GoalCalculator
import com.gympro.app.domain.logic.MeasurementComparison
import com.gympro.app.domain.logic.MilestoneEvaluator
import com.gympro.app.domain.logic.NearestRecord
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.NumberInput
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.ProgressValidation
import com.gympro.app.domain.logic.ReportMath
import com.gympro.app.domain.logic.TimelineBuilder
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.logic.WeekStreak
import com.gympro.app.domain.logic.WeightStatsCalculator
import com.gympro.app.domain.model.BmiCategory
import com.gympro.app.domain.model.BmiStatus
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.DailyNutritionPoint
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.MilestoneType
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressMilestone
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.ServingUnit
import com.gympro.app.domain.model.TimelineCategory
import com.gympro.app.domain.model.TimelineEvent
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset

private val UTC: ZoneId = ZoneOffset.UTC
private const val DAY_MS = 86_400_000L

private fun w(id: Long, day: Long, kg: Float, hourMs: Long = 12 * 3_600_000L) =
    WeightEntry(id, day, day * DAY_MS + hourMs, kg)

private fun m(id: Long, day: Long, vararg v: Pair<MeasurementField, Float>) =
    BodyMeasurement(id, day, day * DAY_MS + 12 * 3_600_000L, v.toMap())

private fun goal(
    type: GoalType, start: Float?, target: Float?, completed: Boolean = false, completedAt: Long? = null, id: Long = 1
) = ProgressGoal(id, type, "g$id", start, target, null, null, null, completed, completedAt, 0L)

class UnitConversionTest {
    @Test fun poundsToKilogramsUsesExactFactor() = assertEquals(45.359237f, UnitConverter.displayToKg(100f, WeightUnit.LB), 1e-4f)
    @Test fun kgToPounds() = assertEquals(220.462f, UnitConverter.kgToDisplay(100f, WeightUnit.LB), 1e-2f)
    @Test fun kgIsIdentity() {
        assertEquals(80.3f, UnitConverter.kgToDisplay(80.3f, WeightUnit.KG), 0f)
        assertEquals(80.3f, UnitConverter.displayToKg(80.3f, WeightUnit.KG), 0f)
    }

    @Test fun switchingUnitsBackAndForthKeepsStoredKgAndDisplay() {
        // The stored value is never touched by a display-unit change: only the shown number is converted.
        val storedKg = UnitConverter.displayToKg(165.5f, WeightUnit.LB)
        repeat(50) {
            val asLb = NumberFormats.weight(storedKg, WeightUnit.LB)
            assertEquals("165.5", asLb)
            assertEquals(storedKg, UnitConverter.displayToKg(165.5f, WeightUnit.LB), 0f)
        }
        assertEquals(165.5f, UnitConverter.kgToDisplay(storedKg, WeightUnit.LB), 1e-3f)
    }

    @Test fun inchesAndCentimetres() {
        assertEquals(25.4f, UnitConverter.displayToCm(10f, LengthUnit.IN), 1e-4f)
        assertEquals(10f, UnitConverter.cmToDisplay(25.4f, LengthUnit.IN), 1e-4f)
        assertEquals(88f, UnitConverter.cmToDisplay(88f, LengthUnit.CM), 0f)
    }

    @Test fun formatting() {
        assertEquals("78", NumberFormats.decimal1(78f))
        assertEquals("78.5", NumberFormats.decimal1(78.5f))
        assertEquals("0", NumberFormats.decimal1(-0.04f))
        assertEquals("+0.5", NumberFormats.signed1(0.5f))
        assertEquals("-2", NumberFormats.signed1(-2f))
        assertEquals("0", NumberFormats.signed1(0f))
    }
}

class NumberInputTest {
    @Test fun plainAndDecimal() {
        assertEquals(78f, NumberInput.parse("78")!!, 0f)
        assertEquals(78.5f, NumberInput.parse(" 78.5 ")!!, 0f)
    }
    @Test fun commaDecimal() = assertEquals(78.5f, NumberInput.parse("78,5")!!, 0f)
    @Test fun arabicIndicDigitsAndSeparator() {
        assertEquals(78.5f, NumberInput.parse("\u0667\u0668\u066B\u0665")!!, 0f)
        assertEquals(72f, NumberInput.parse("\u06F7\u06F2")!!, 0f) // extended (Urdu / Persian) digits
    }
    @Test fun rejectsGarbage() {
        assertNull(NumberInput.parse(""))
        assertNull(NumberInput.parse("."))
        assertNull(NumberInput.parse("abc"))
        assertNull(NumberInput.parse("1.2.3"))
        assertNull(NumberInput.parse("-5"))
        assertNull(NumberInput.parse("7 8kg"))
    }
}

class ValidationTest {
    @Test fun weightBounds() {
        assertTrue(ProgressValidation.isValidWeightKg(78f))
        assertFalse(ProgressValidation.isValidWeightKg(0f))
        assertFalse(ProgressValidation.isValidWeightKg(19.9f))
        assertFalse(ProgressValidation.isValidWeightKg(500.1f))
        assertFalse(ProgressValidation.isValidWeightKg(Float.NaN))
        assertFalse(ProgressValidation.isValidWeightKg(Float.POSITIVE_INFINITY))
    }
    @Test fun measurementBounds() {
        assertTrue(ProgressValidation.isValidMeasurementCm(88f))
        assertFalse(ProgressValidation.isValidMeasurementCm(2f))
        assertFalse(ProgressValidation.isValidMeasurementCm(400f))
    }
}

class BmiTest {
    @Test fun normal() {
        val r = BmiCalculator.compute(70f, 175f, 30)
        assertEquals(BmiStatus.OK, r.status)
        assertEquals(22.86f, r.value!!, 0.01f)
        assertEquals(BmiCategory.NORMAL, r.category)
    }
    @Test fun boundaries() {
        assertEquals(BmiCategory.UNDERWEIGHT, BmiCalculator.category(18.49f))
        assertEquals(BmiCategory.NORMAL, BmiCalculator.category(18.5f))
        assertEquals(BmiCategory.NORMAL, BmiCalculator.category(24.99f))
        assertEquals(BmiCategory.OVERWEIGHT, BmiCalculator.category(25f))
        assertEquals(BmiCategory.OVERWEIGHT, BmiCalculator.category(29.99f))
        assertEquals(BmiCategory.OBESE, BmiCalculator.category(30f))
    }
    @Test fun missingData() {
        assertEquals(BmiStatus.MISSING_BOTH, BmiCalculator.compute(null, null, 30).status)
        assertEquals(BmiStatus.MISSING_HEIGHT, BmiCalculator.compute(70f, null, 30).status)
        assertEquals(BmiStatus.MISSING_WEIGHT, BmiCalculator.compute(null, 175f, 30).status)
    }
    @Test fun invalidInput() {
        assertEquals(BmiStatus.INVALID_INPUT, BmiCalculator.compute(70f, 10f, 30).status)
        assertEquals(BmiStatus.INVALID_INPUT, BmiCalculator.compute(5f, 175f, 30).status)
    }
    @Test fun noAdultCategoryForChildren() {
        val r = BmiCalculator.compute(45f, 155f, 14)
        assertEquals(BmiStatus.NOT_FOR_MINORS, r.status)
        assertNotNull(r.value)
        assertNull(r.category)
        assertNull(BmiCalculator.compute(60f, 170f, 18).category) // a birth year can be off by one
        assertNotNull(BmiCalculator.compute(60f, 170f, 19).category)
    }
    @Test fun unknownAgeStillGivesAdultCategory() = assertNotNull(BmiCalculator.compute(70f, 175f, null).category)
}

class WeightStatsTest {
    @Test fun empty() {
        val s = WeightStatsCalculator.compute(emptyList())
        assertNull(s.start); assertNull(s.current); assertNull(s.changeKg); assertEquals(0, s.entryCount)
    }
    @Test fun singleEntryHasNoChange() {
        val s = WeightStatsCalculator.compute(listOf(w(1, 10, 85f)))
        assertEquals(85f, s.start!!.weightKg, 0f)
        assertEquals(85f, s.current!!.weightKg, 0f)
        assertNull(s.changeKg)
    }
    @Test fun startIsOldestAndCurrentIsNewestRegardlessOfInputOrder() {
        val s = WeightStatsCalculator.compute(listOf(w(2, 20, 80f), w(3, 30, 78f), w(1, 10, 85f)))
        assertEquals(85f, s.start!!.weightKg, 0f)
        assertEquals(78f, s.current!!.weightKg, 0f)
        assertEquals(-7f, s.changeKg!!, 1e-4f)
    }
    @Test fun editingTheDateReordersStartAndCurrent() {
        // An entry back-dated before the old start becomes the new start.
        val s = WeightStatsCalculator.compute(listOf(w(1, 10, 85f), w(2, 5, 90f)))
        assertEquals(90f, s.start!!.weightKg, 0f)
        assertEquals(85f, s.current!!.weightKg, 0f)
    }
}

class ChartBuilderTest {
    private val today = 100L

    @Test fun rangesIncludeTodayAndExcludeOlder() {
        val e = listOf(w(1, 94, 80f), w(2, 93, 81f), w(3, 100, 79f))
        val pts = ChartBuilder.weightPoints(e, ChartRange.D7, today)
        assertEquals(listOf(94L, 100L), pts.map { it.epochDay }) // 7 days: 94..100
    }

    @Test fun allTimeKeepsEverything() {
        val e = listOf(w(1, 1, 80f), w(2, 50, 81f), w(3, 100, 79f))
        assertEquals(3, ChartBuilder.weightPoints(e, ChartRange.ALL, today).size)
    }

    @Test fun missingDaysAreNotInventedAndXIsTheRealDate() {
        val e = listOf(w(1, 90, 80f), w(2, 99, 79f))
        val pts = ChartBuilder.weightPoints(e, ChartRange.D30, today)
        assertEquals(2, pts.size) // nine empty days in between produce no points
        assertEquals(90L, pts[0].epochDay); assertEquals(99L, pts[1].epochDay)
    }

    @Test fun oneRealPointPerDayUsingTheLastEntry() {
        val e = listOf(w(1, 95, 80f, 8 * 3_600_000L), w(2, 95, 79.5f, 20 * 3_600_000L))
        val pts = ChartBuilder.weightPoints(e, ChartRange.D30, today)
        assertEquals(1, pts.size)
        assertEquals(79.5f, pts[0].value, 0f)
    }

    @Test fun futureEntriesAreIgnored() = assertTrue(ChartBuilder.weightPoints(listOf(w(1, 120, 80f)), ChartRange.ALL, today).isEmpty())

    @Test fun measurementSeriesOnlyContainsMeasuredFields() {
        val ms = listOf(
            m(1, 90, MeasurementField.LEFT_ARM to 33f),
            m(2, 95, MeasurementField.LEFT_ARM to 34f, MeasurementField.RIGHT_ARM to 34.5f),
            m(3, 96, MeasurementField.WAIST to 85f)
        )
        val arms = ChartBuilder.measurementSeries(ms, MeasurementChartGroup.ARMS, ChartRange.ALL, today)
        assertEquals(2, arms.size)
        assertEquals(2, arms.first { it.key == "LEFT_ARM" }.points.size)
        assertEquals(1, arms.first { it.key == "RIGHT_ARM" }.points.size)
        assertTrue(ChartBuilder.measurementSeries(ms, MeasurementChartGroup.LEGS, ChartRange.ALL, today).isEmpty())
        assertEquals(1, ChartBuilder.measurementSeries(ms, MeasurementChartGroup.WAIST, ChartRange.ALL, today).size)
    }

    private fun meal(id: Long, day: Long, kcal: Float, protein: Float) = MealEntry(
        id, 1, "Food", null, "LUNCH", 100f, ServingUnit.G, Nutrients(kcal, protein, 0f, 0f), day * DAY_MS + 12 * 3_600_000L
    )

    @Test fun nutritionDaysWithoutMealsAreNullNotZero() {
        val days = ChartBuilder.nutritionDaily(listOf(meal(1, 10, 500f, 30f), meal(2, 10, 300f, 20f), meal(3, 12, 700f, 40f)), 10, 12, UTC)
        assertEquals(3, days.size)
        assertEquals(800f, days[0].calories!!, 0f)
        assertEquals(50f, days[0].proteinG!!, 0f)
        assertNull(days[1].calories)
        assertNull(days[1].proteinG)
        assertEquals(700f, days[2].calories!!, 0f)
    }

    @Test fun nutritionInvertedRangeIsEmpty() = assertTrue(ChartBuilder.nutritionDaily(emptyList(), 5, 4, UTC).isEmpty())
}

class AxisScaleTest {
    @Test fun roundBounds() {
        val s = AxisScale.nice(77.3f, 84.9f)
        assertTrue(s.min <= 77.3f && s.max >= 84.9f)
        assertTrue(s.ticks.size in 2..8)
        assertEquals(s.min, s.ticks.first(), 1e-4f)
        assertEquals(s.max, s.ticks.last(), 1e-3f)
    }
    @Test fun flatDataStillHasARange() {
        val s = AxisScale.nice(80f, 80f)
        assertTrue(s.max > s.min)
        assertTrue(80f in s.min..s.max)
    }
}

class MeasurementComparisonTest {
    @Test fun deltasOnlyWhenBothSidesMeasured() {
        val a = m(1, 1, MeasurementField.WAIST to 90f, MeasurementField.CHEST to 100f)
        val b = m(2, 60, MeasurementField.WAIST to 85f, MeasurementField.NECK to 38f)
        val rows = MeasurementComparison.compare(a, b).associateBy { it.field }
        assertEquals(-5f, rows.getValue(MeasurementField.WAIST).delta!!, 1e-4f)
        assertNull(rows.getValue(MeasurementField.CHEST).delta)
        assertNull(rows.getValue(MeasurementField.NECK).delta)
        assertEquals(3, rows.size) // fields measured in neither entry are not listed
    }
}

class NearestRecordTest {
    private val ws = listOf(w(1, 10, 85f), w(2, 40, 80f))
    @Test fun picksClosestWithinGap() = assertEquals(85f, NearestRecord.weight(ws, 14)!!.weightKg, 0f)
    @Test fun nothingWhenTooFar() = assertNull(NearestRecord.weight(ws, 25))
    @Test fun measurementNearest() {
        val ms = listOf(m(1, 10, MeasurementField.WAIST to 90f), m(2, 20, MeasurementField.CHEST to 100f))
        assertEquals(10L to 90f, NearestRecord.measurement(ms, MeasurementField.WAIST, 12))
        assertNull(NearestRecord.measurement(ms, MeasurementField.WAIST, 100))
        assertNull(NearestRecord.measurement(ms, MeasurementField.NECK, 12))
    }
}

class GoalProgressTest {
    @Test fun weightLossProgress() {
        val p = GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 85f, 72f), 78.5f, null, null, 0)
        assertEquals(0.5f, p.fraction!!, 1e-4f)
        assertFalse(p.reached)
    }
    @Test fun weightGainProgress() {
        val p = GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 60f, 70f), 65f, null, null, 0)
        assertEquals(0.5f, p.fraction!!, 1e-4f)
    }
    @Test fun movingTheWrongWayIsZeroNotNegative() {
        assertEquals(0f, GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 85f, 72f), 88f, null, null, 0).fraction!!, 0f)
    }
    @Test fun overshootIsCappedAndReached() {
        val p = GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 85f, 72f), 70f, null, null, 0)
        assertEquals(1f, p.fraction!!, 0f)
        assertTrue(p.reached)
    }
    @Test fun noDataMeansNoPercentage() {
        assertNull(GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 85f, 72f), null, null, null, 0).fraction)
        assertNull(GoalCalculator.progress(goal(GoalType.WAIST, 95f, 85f), 78f, null, null, 0).fraction)
    }
    @Test fun waistGoalUsesLatestWaist() =
        assertEquals(0.5f, GoalCalculator.progress(goal(GoalType.WAIST, 95f, 85f), 70f, 90f, null, 0).fraction!!, 1e-4f)
    @Test fun strengthGoalStartsAtZeroWhenNoBaseline() =
        assertEquals(0.5f, GoalCalculator.progress(goal(GoalType.STRENGTH, null, 100f), null, null, 50f, 0).fraction!!, 1e-4f)
    @Test fun consistencyGoal() {
        val g = goal(GoalType.WORKOUT_CONSISTENCY, null, 4f)
        assertEquals(0.5f, GoalCalculator.progress(g, null, null, null, 2).fraction!!, 1e-4f)
        assertTrue(GoalCalculator.progress(g, null, null, null, 4).reached)
        assertEquals(1f, GoalCalculator.progress(g, null, null, null, 6).fraction!!, 0f)
    }
    @Test fun generalGoalHasNoPercentage() = assertNull(GoalCalculator.progress(goal(GoalType.GENERAL, null, null), 70f, 80f, 50f, 3).fraction)
    @Test fun startEqualsTarget() {
        assertTrue(GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 70f, 70f), 70f, null, null, 0).reached)
        assertNull(GoalCalculator.progress(goal(GoalType.TARGET_WEIGHT, 70f, 70f), 75f, null, null, 0).fraction)
    }
}

class WeekStreakTest {
    private val monday = java.time.LocalDate.of(2026, 12, 14) // a Monday
    private fun at(date: java.time.LocalDate) = date.atTime(12, 0).atZone(UTC).toInstant().toEpochMilli()

    @Test fun noWorkoutsNoStreak() = assertEquals(0, WeekStreak.current(emptyList(), null, UTC, at(monday.plusDays(2))))

    @Test fun consecutiveWeeksCount() {
        val sessions = listOf(at(monday.plusDays(1)), at(monday.minusWeeks(1).plusDays(2)), at(monday.minusWeeks(2).plusDays(3)))
        assertEquals(3, WeekStreak.current(sessions, null, UTC, at(monday.plusDays(2))))
    }
    @Test fun currentWeekNotYetDoneDoesNotBreakStreak() {
        val sessions = listOf(at(monday.minusWeeks(1).plusDays(2)), at(monday.minusWeeks(2).plusDays(3)))
        assertEquals(2, WeekStreak.current(sessions, null, UTC, at(monday.plusDays(1))))
    }
    @Test fun missedWeekBreaksIt() {
        val sessions = listOf(at(monday.plusDays(1)), at(monday.minusWeeks(2).plusDays(2)))
        assertEquals(1, WeekStreak.current(sessions, null, UTC, at(monday.plusDays(2))))
    }
    @Test fun weeklyGoalIsRespected() {
        val sessions = listOf(at(monday.plusDays(0)), at(monday.plusDays(1)), at(monday.minusWeeks(1).plusDays(0)))
        assertEquals(1, WeekStreak.current(sessions, 2, UTC, at(monday.plusDays(3)))) // last week had 1 of 2
    }
}

class MilestoneTest {
    private fun ms(id: Long, key: String, at: Long, value: Float? = null, goalId: Long? = null, type: MilestoneType = MilestoneType.WORKOUT_COUNT) =
        ProgressMilestone(id, key, type, value, at, goalId)

    @Test fun workoutMilestonesUseTheNthWorkoutDate() {
        val ends = (1..12).map { it * 1000L }
        val d = MilestoneEvaluator.evaluate(ends, emptyList(), null, emptyList()).associateBy { it.key }
        assertEquals(setOf("WORKOUT_COUNT:1", "WORKOUT_COUNT:5", "WORKOUT_COUNT:10"), d.keys)
        assertEquals(5000L, d.getValue("WORKOUT_COUNT:5").achievedAt)
        assertEquals(10000L, d.getValue("WORKOUT_COUNT:10").achievedAt)
    }
    @Test fun weightMilestonesOnlyTowardsTarget() {
        val ws = listOf(w(1, 1, 90f), w(2, 10, 88f), w(3, 20, 84f), w(4, 30, 86f))
        val d = MilestoneEvaluator.evaluate(emptyList(), ws, 80f, emptyList()).associateBy { it.key }
        assertEquals(setOf("WEIGHT_CHANGE:1", "WEIGHT_CHANGE:2", "WEIGHT_CHANGE:5"), d.keys)
        assertEquals(ws[1].measuredAt, d.getValue("WEIGHT_CHANGE:2").achievedAt)
        assertEquals(ws[2].measuredAt, d.getValue("WEIGHT_CHANGE:5").achievedAt)
        // moving away from the target never creates a milestone
        assertTrue(MilestoneEvaluator.evaluate(emptyList(), listOf(w(1, 1, 80f), w(2, 5, 85f)), 70f, emptyList()).isEmpty())
        // no target -> no weight milestones
        assertTrue(MilestoneEvaluator.evaluate(emptyList(), ws, null, emptyList()).isEmpty())
    }
    @Test fun thresholdsBeyondTheDistanceToTargetAreNotCreated() {
        val ws = listOf(w(1, 1, 90f), w(2, 10, 80f))
        val keys = MilestoneEvaluator.evaluate(emptyList(), ws, 87f, emptyList()).map { it.key }
        assertEquals(listOf("WEIGHT_CHANGE:1", "WEIGHT_CHANGE:2"), keys)
    }
    @Test fun completedGoalsBecomeMilestones() {
        val d = MilestoneEvaluator.evaluate(emptyList(), emptyList(), null, listOf(
            goal(GoalType.GENERAL, null, null, completed = true, completedAt = 777L, id = 4),
            goal(GoalType.GENERAL, null, null, completed = false, id = 5)
        ))
        assertEquals(1, d.size)
        assertEquals("GOAL_ACHIEVED:4", d[0].key)
        assertEquals(777L, d[0].achievedAt)
        assertEquals(4L, d[0].goalId)
    }
    @Test fun diffIsEmptyWhenInSync() {
        val desired = MilestoneEvaluator.evaluate(listOf(1000L), emptyList(), null, emptyList())
        val existing = desired.mapIndexed { i, x -> ms(i + 1L, x.key, x.achievedAt, x.value) }
        assertTrue(MilestoneEvaluator.diff(existing, desired).isEmpty)
    }
    @Test fun diffInsertsUpdatesAndDeletes() {
        val desired = MilestoneEvaluator.evaluate((1..5).map { it * 1000L }, emptyList(), null, emptyList()) // keys 1 and 5
        val existing = listOf(
            ms(1, "WORKOUT_COUNT:1", 999L, 1f),   // date changed -> update
            ms(2, "WORKOUT_COUNT:10", 1L, 10f)    // no longer true -> delete
        )
        val d = MilestoneEvaluator.diff(existing, desired)
        assertEquals(listOf("WORKOUT_COUNT:5"), d.insert.map { it.key })
        assertEquals(1, d.update.size)
        assertEquals(listOf(2L), d.deleteIds)
    }
}

class TimelineTest {
    private fun photo(id: Long, day: Long) =
        ProgressPhoto(id, day, day * DAY_MS, null, "/x/$id.jpg", true, 10, 10)

    @Test fun orderedNewestFirstAcrossCategories() {
        val events = TimelineBuilder.build(
            weights = listOf(w(1, 10, 85f), w(2, 30, 83f)),
            measurements = listOf(m(1, 20, MeasurementField.WAIST to 90f)),
            photos = listOf(photo(1, 25)),
            milestones = listOf(ProgressMilestone(1, "WORKOUT_COUNT:1", MilestoneType.WORKOUT_COUNT, 1f, 15 * DAY_MS, null)),
            goals = emptyList(),
            records = listOf(TimelineEvent.PersonalRecord(7, "Bench", null, 80f, 5, 28 * DAY_MS))
        )
        assertEquals(listOf("weight:2", "pr:7", "photo:1", "measurement:1", "workouts:1", "weight:1"), events.map { it.key })
        assertTrue(events.zipWithNext().all { (a, b) -> a.at >= b.at })
    }
    @Test fun weightChangeIsRelativeToThePreviousEntry() {
        val ev = TimelineBuilder.build(listOf(w(1, 10, 85f), w(2, 20, 83f), w(3, 30, 84f)), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
            .filterIsInstance<TimelineEvent.WeightLogged>().associateBy { it.entry.id }
        assertNull(ev.getValue(1).changeFromPreviousKg)
        assertEquals(-2f, ev.getValue(2).changeFromPreviousKg!!, 1e-4f)
        assertEquals(1f, ev.getValue(3).changeFromPreviousKg!!, 1e-4f)
    }
    @Test fun goalMilestoneNeedsItsGoal() {
        val g = goal(GoalType.GENERAL, null, null, completed = true, completedAt = DAY_MS, id = 9)
        val ms = listOf(ProgressMilestone(1, "GOAL_ACHIEVED:9", MilestoneType.GOAL_ACHIEVED, null, DAY_MS, 9), ProgressMilestone(2, "GOAL_ACHIEVED:8", MilestoneType.GOAL_ACHIEVED, null, DAY_MS, 8))
        val ev = TimelineBuilder.build(emptyList(), emptyList(), emptyList(), ms, listOf(g), emptyList())
        assertEquals(listOf("goal:9"), ev.map { it.key })
    }
    @Test fun filteringByCategory() {
        val events = TimelineBuilder.build(listOf(w(1, 10, 85f)), listOf(m(1, 20, MeasurementField.WAIST to 90f)), listOf(photo(1, 25)), emptyList(), emptyList(), emptyList())
        assertEquals(3, TimelineBuilder.filter(events, emptySet()).size)
        assertEquals(listOf("photo:1"), TimelineBuilder.filter(events, setOf(TimelineCategory.PHOTO)).map { it.key })
        assertEquals(2, TimelineBuilder.filter(events, setOf(TimelineCategory.WEIGHT, TimelineCategory.MEASUREMENT)).size)
    }
    @Test fun sameTimestampIsStable() {
        val a = TimelineBuilder.build(listOf(w(1, 10, 85f), w(2, 10, 84f, 12 * 3_600_000L)), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        val b = TimelineBuilder.build(listOf(w(2, 10, 84f, 12 * 3_600_000L), w(1, 10, 85f)), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals(a.map { it.key }, b.map { it.key })
    }
}

class ReportMathTest {
    @Test fun weightSummaryOnlyCountsThePeriod() {
        val ws = listOf(w(1, 1, 90f), w(2, 50, 85f), w(3, 60, 83f), w(4, 200, 70f))
        val s = ReportMath.weightSummary(ws, 40, 100)
        assertEquals(85f, s.first!!.weightKg, 0f)
        assertEquals(83f, s.last!!.weightKg, 0f)
        assertEquals(-2f, s.changeKg!!, 1e-4f)
        assertEquals(2, s.count)
        assertEquals(0, ReportMath.weightSummary(ws, 300, 400).count)
        assertNull(ReportMath.weightSummary(ws, 300, 400).changeKg)
    }
    @Test fun nutritionAveragesIgnoreUnloggedDays() {
        val days = listOf(DailyNutritionPoint(1, 2000f, 100f), DailyNutritionPoint(2, null, null), DailyNutritionPoint(3, 1000f, 50f))
        val s = ReportMath.nutritionSummary(days)
        assertEquals(2, s.loggedDays); assertEquals(3, s.totalDays)
        assertEquals(1500f, s.averageCalories!!, 0f)
        assertEquals(75f, s.averageProteinG!!, 0f)
        assertNull(ReportMath.nutritionSummary(listOf(DailyNutritionPoint(1, null, null))).averageCalories)
    }
    @Test fun inPeriodBounds() {
        assertTrue(ReportMath.inPeriod(5, 5, 10)); assertTrue(ReportMath.inPeriod(10, 5, 10))
        assertFalse(ReportMath.inPeriod(4, 5, 10)); assertFalse(ReportMath.inPeriod(11, 5, 10))
        assertTrue(ReportMath.inPeriod(-100, null, 10))
    }
    @Test fun dateRoundTrip() {
        val ms = NutritionDates.momentFor(20_000L, 0L, UTC)
        assertEquals(20_000L, NutritionDates.epochDayOf(ms, UTC))
    }
}
