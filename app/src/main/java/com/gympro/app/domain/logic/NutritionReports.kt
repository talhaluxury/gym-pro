package com.gympro.app.domain.logic

import com.gympro.app.domain.model.DayNutrition
import com.gympro.app.domain.model.DayTotals
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.MealKeys
import com.gympro.app.domain.model.Nutrients
import com.gympro.app.domain.model.WaterDay
import com.gympro.app.domain.model.WaterEntry
import java.time.ZoneId

/** Pure aggregation of logged data. No Android, no database: unit tested on the JVM. */
object NutritionReports {
    fun total(entries: List<MealEntry>): Nutrients = entries.fold(Nutrients.ZERO) { acc, e -> acc + e.nutrients }

    /** Totals per meal slot; slots with no entries are simply absent. */
    fun byMeal(entries: List<MealEntry>): Map<String, Nutrients> =
        entries.groupBy { it.mealType }.mapValues { (_, list) -> total(list) }

    fun day(epochDay: Long, entries: List<MealEntry>): DayNutrition =
        DayNutrition(epochDay, entries, total(entries), byMeal(entries))

    /** One [DayTotals] per day in [fromDay]..[toDay] (inclusive), oldest first, including days with nothing logged. */
    fun dailyTotals(entries: List<MealEntry>, fromDay: Long, toDay: Long, zone: ZoneId = ZoneId.systemDefault()): List<DayTotals> {
        val byDay = entries.groupBy { NutritionDates.epochDayOf(it.loggedAt, zone) }
        return (fromDay..toDay).map { d ->
            val list = byDay[d].orEmpty()
            DayTotals(d, total(list), list.size)
        }
    }

    /** Average of [selector] over days that have at least one entry (null when no day was logged). */
    fun averageOverLoggedDays(days: List<DayTotals>, selector: (Nutrients) -> Float): Float? {
        val logged = days.filter { it.hasData }
        if (logged.isEmpty()) return null
        return logged.sumOf { selector(it.nutrients).toDouble() }.toFloat() / logged.size
    }

    /** Total water per day in [fromDay]..[toDay], oldest first, including empty days. */
    fun waterByDay(entries: List<WaterEntry>, fromDay: Long, toDay: Long, zone: ZoneId = ZoneId.systemDefault()): List<WaterDay> {
        val byDay = entries.groupBy { NutritionDates.epochDayOf(it.loggedAt, zone) }
        return (fromDay..toDay).map { d -> WaterDay(d, byDay[d].orEmpty().sumOf { it.amountMl }) }
    }

    /** Fraction 0..1+ of [value] against [target]; 0 when there is no target. */
    fun fraction(value: Float, target: Float?): Float = if (target == null || target <= 0f) 0f else value / target

    /** Calories left to eat (negative = over the target). Food only: exercise is never added back. */
    fun remainingKcal(consumed: Float, target: Int): Int = target - Math.round(consumed)

    fun isValidMeal(key: String?) = MealKeys.isValid(key)
}
