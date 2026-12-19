package com.gympro.app.domain.logic

import com.gympro.app.domain.model.SleepEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.sqrt

enum class SleepConsistency { NOT_ENOUGH_DATA, HIGH, MEDIUM, LOW }

data class SleepDay(val date: LocalDate, val minutes: Int)

data class SleepSummary(
    /** One row per day of the window (oldest first); days without an entry have 0 minutes. */
    val days: List<SleepDay>,
    val lastNightMinutes: Int?,
    /** Average over the days that have at least one entry. null = no data. */
    val averageMinutes: Int?,
    val averageQuality: Float?,
    val consistency: SleepConsistency,
    val bedtimeSpreadMinutes: Int?
)

/** Manual sleep records only. Nothing here measures sleep; it just adds up what the user entered. */
object SleepLogic {
    const val MIN_MINUTES = 15
    const val MAX_MINUTES = 20 * 60

    fun isValidDuration(start: Long, end: Long): Boolean {
        val minutes = (end - start) / 60_000L
        return minutes in MIN_MINUTES..MAX_MINUTES
    }

    /**
     * Bedtime on [wakeDate] given the clock times: a bedtime later than the wake time means the previous evening/night.
     * (23:30 -> 07:00 is 7.5 h; 01:00 -> 07:00 is 6 h.) Returns (start, end) in epoch millis.
     */
    fun resolve(wakeDate: LocalDate, bedMinutes: Int, wakeMinutes: Int, zone: ZoneId): Pair<Long, Long> {
        val wake = wakeDate.atStartOfDay(zone).plusMinutes(wakeMinutes.toLong())
        val bedDate = if (bedMinutes > wakeMinutes) wakeDate.minusDays(1) else wakeDate
        val bed = bedDate.atStartOfDay(zone).plusMinutes(bedMinutes.toLong())
        return bed.toInstant().toEpochMilli() to wake.toInstant().toEpochMilli()
    }

    /** Sleep is assigned to the day the user woke up. [days] days ending on [today]. */
    fun summarize(entries: List<SleepEntry>, today: LocalDate, days: Int, zone: ZoneId): SleepSummary {
        val byDay = entries.groupBy { Instant.ofEpochMilli(it.sleepEnd).atZone(zone).toLocalDate() }
        val window = (days - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val rows = window.map { d -> SleepDay(d, byDay[d].orEmpty().sumOf { it.durationMinutes }) }
        val withData = rows.filter { it.minutes > 0 }
        val inWindow = window.flatMap { byDay[it].orEmpty() }
        val qualities = inWindow.mapNotNull { it.quality }
        val spread = bedtimeSpreadMinutes(inWindow, zone)
        return SleepSummary(
            days = rows,
            lastNightMinutes = (byDay[today].orEmpty().takeIf { it.isNotEmpty() } ?: byDay[today.minusDays(1)].orEmpty())
                .takeIf { it.isNotEmpty() }?.sumOf { it.durationMinutes },
            averageMinutes = withData.takeIf { it.isNotEmpty() }?.let { it.sumOf { d -> d.minutes } / it.size },
            averageQuality = qualities.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            consistency = consistencyOf(inWindow.size, spread),
            bedtimeSpreadMinutes = spread
        )
    }

    /** Standard deviation of the bedtime clock time; times after midnight and before noon count as "late night" (+24 h). */
    fun bedtimeSpreadMinutes(entries: List<SleepEntry>, zone: ZoneId): Int? {
        if (entries.size < 2) return null
        val minutes = entries.map {
            val t = Instant.ofEpochMilli(it.sleepStart).atZone(zone)
            val m = t.hour * 60 + t.minute
            if (m < 12 * 60) m + 24 * 60 else m
        }
        val mean = minutes.average()
        return sqrt(minutes.sumOf { (it - mean) * (it - mean) } / minutes.size).toInt()
    }

    fun consistencyOf(entryCount: Int, spread: Int?): SleepConsistency = when {
        entryCount < 3 || spread == null -> SleepConsistency.NOT_ENOUGH_DATA
        spread <= 30 -> SleepConsistency.HIGH
        spread <= 60 -> SleepConsistency.MEDIUM
        else -> SleepConsistency.LOW
    }
}

enum class RecoveryAdvice { REST_SUGGESTED_STREAK, TAKE_IT_EASY, SLEEP_LOW, GET_MOVING, LOOKING_GOOD, NO_DATA }

data class TrainingLoad(
    /** Training days in the last 7 days (today included) */
    val daysTrainedLast7: Int,
    /** Training days in the last 28 days, per week */
    val perWeekAverage: Float,
    /** Consecutive training days ending today or yesterday */
    val currentStreak: Int,
    val daysSinceLast: Int?
)

object RecoveryLogic {
    fun trainingLoad(workoutDays: Set<Long>, today: LocalDate): TrainingLoad {
        val t = today.toEpochDay()
        val last7 = (0..6).count { (t - it) in workoutDays }
        val last28 = (0..27).count { (t - it) in workoutDays }
        var streak = 0
        var d = if (t in workoutDays) t else t - 1
        while (d in workoutDays) { streak++; d-- }
        val last = workoutDays.filter { it <= t }.maxOrNull()
        return TrainingLoad(last7, last28 / 4f, streak, last?.let { (t - it).toInt() })
    }

    /**
     * General, non-medical hints from the user's own numbers. Not a diagnosis and not a measure of biological recovery.
     * [latestSoreness] / [latestEnergy] are the most recent check-in (1..5); sleep average is in minutes.
     */
    fun advice(load: TrainingLoad, latestSoreness: Int?, latestEnergy: Int?, avgSleepMinutes: Int?): List<RecoveryAdvice> {
        val out = ArrayList<RecoveryAdvice>()
        if (load.currentStreak >= 4) out += RecoveryAdvice.REST_SUGGESTED_STREAK
        if ((latestSoreness ?: 0) >= 4 || (latestEnergy ?: 5) <= 2) out += RecoveryAdvice.TAKE_IT_EASY
        if (avgSleepMinutes != null && avgSleepMinutes < 6 * 60) out += RecoveryAdvice.SLEEP_LOW
        if (out.isEmpty()) {
            val hasAnyData = load.daysSinceLast != null || latestSoreness != null || latestEnergy != null || avgSleepMinutes != null
            out += when {
                !hasAnyData -> RecoveryAdvice.NO_DATA
                load.daysTrainedLast7 == 0 -> RecoveryAdvice.GET_MOVING
                else -> RecoveryAdvice.LOOKING_GOOD
            }
        }
        return out
    }
}
