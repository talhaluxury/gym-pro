package com.gympro.app.domain.logic

import com.gympro.app.domain.model.TrackingType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** A set the user actually completed. Pure data so the maths below is unit-testable without Android. */
data class LoggedSet(
    val exerciseId: Long,
    val trackingType: TrackingType,
    val weightKg: Float?,
    val reps: Int?,
    val durationSec: Int?,
    val performedAt: Long
)

// ------------------------------------------------------------------ session totals

data class SessionTotals(val exercisesCompleted: Int, val totalSets: Int, val totalReps: Int, val totalVolumeKg: Float)

object SessionStatsCalculator {
    /** [completedSets] must only contain sets that were marked completed. */
    fun compute(completedSets: List<LoggedSet>): SessionTotals {
        val sets = completedSets.filter { it.isValid() }
        val reps = sets.filter { it.trackingType != TrackingType.DURATION }.sumOf { it.reps ?: 0 }
        val volume = sets
            .filter { it.trackingType != TrackingType.DURATION && (it.weightKg ?: 0f) > 0f }
            .sumOf { ((it.weightKg ?: 0f) * (it.reps ?: 0)).toDouble() }
            .toFloat()
        return SessionTotals(
            exercisesCompleted = sets.map { it.exerciseId }.distinct().size,
            totalSets = sets.size,
            totalReps = reps,
            totalVolumeKg = volume
        )
    }
}

internal fun LoggedSet.isValid(): Boolean =
    if (trackingType == TrackingType.DURATION) (durationSec ?: 0) > 0 else (reps ?: 0) > 0

// ------------------------------------------------------------------ personal records

data class MaxWeightRecord(val weightKg: Float, val reps: Int, val achievedAt: Long)
data class RepsAtWeightRecord(val weightKg: Float, val reps: Int, val achievedAt: Long) // weightKg == 0 -> bodyweight
data class DurationRecord(val seconds: Int, val achievedAt: Long)

data class ExerciseRecords(
    val exerciseId: Long,
    val trackingType: TrackingType,
    val maxWeight: MaxWeightRecord?,
    val bestRepsAtWeight: List<RepsAtWeightRecord>,
    val longestDuration: DurationRecord?,
    val totalSets: Int
)

object RecordsCalculator {
    private fun key(weightKg: Float?): Int = (((weightKg ?: 0f).coerceAtLeast(0f)) * 100f).roundToInt()

    /**
     * Records are computed per exercise and never mixed across exercises. Inside an exercise:
     * - max weight only considers sets with an actual load (> 0 kg) and at least one rep;
     * - best reps are bucketed by the exact load, so 10 reps at 40 kg is never compared with 8 reps at 60 kg;
     * - timed exercises only produce a longest-duration record.
     * Ties keep the earliest achievement.
     */
    fun compute(sets: List<LoggedSet>): List<ExerciseRecords> =
        sets.filter { it.isValid() }
            .groupBy { it.exerciseId }
            .map { (exerciseId, list) ->
                val type = list.first().trackingType
                val ordered = list.sortedBy { it.performedAt }
                if (type == TrackingType.DURATION) {
                    val best = ordered.maxWithOrNull(compareBy<LoggedSet> { it.durationSec ?: 0 }.thenByDescending { it.performedAt })
                    ExerciseRecords(
                        exerciseId, type, null, emptyList(),
                        best?.let { DurationRecord(it.durationSec ?: 0, it.performedAt) },
                        ordered.size
                    )
                } else {
                    val loaded = ordered.filter { (it.weightKg ?: 0f) > 0f }
                    val maxSet = loaded.maxWithOrNull(
                        compareBy<LoggedSet> { key(it.weightKg) }.thenBy { it.reps ?: 0 }.thenByDescending { it.performedAt }
                    )
                    val byWeight = ordered.groupBy { key(it.weightKg) }.map { (k, group) ->
                        val best = group.maxWithOrNull(compareBy<LoggedSet> { it.reps ?: 0 }.thenByDescending { it.performedAt })!!
                        RepsAtWeightRecord(k / 100f, best.reps ?: 0, best.performedAt)
                    }.sortedByDescending { it.weightKg }
                    ExerciseRecords(
                        exerciseId, type,
                        maxSet?.let { MaxWeightRecord(it.weightKg ?: 0f, it.reps ?: 0, it.performedAt) },
                        byWeight, null, ordered.size
                    )
                }
            }
}

// ------------------------------------------------------------------ progressive overload

data class PerformedSet(val weightKg: Float, val reps: Int)

/** Completed sets of one earlier session for one exercise. */
data class SessionPerformance(val sessionId: Long, val startedAt: Long, val sets: List<PerformedSet>)

data class OverloadSuggestion(val currentWeightKg: Float, val suggestedWeightKg: Float)

object ProgressionEngine {
    /** How many past sessions must have met the target before a suggestion is made. */
    const val REQUIRED_CONSISTENT_SESSIONS = 2

    /**
     * Suggests a small increase only when the user has hit every target rep, in every target set, at the same
     * (top) weight in each of the last [REQUIRED_CONSISTENT_SESSIONS] sessions. Consistency over several sessions
     * is the only proxy the app has for "form is solid"; the UI additionally asks the user to confirm form.
     * Never applied automatically: it is only a suggestion the user may accept or ignore.
     *
     * [history] is newest first.
     */
    fun suggest(
        trackingType: TrackingType,
        history: List<SessionPerformance>,
        targetSets: Int,
        targetReps: Int
    ): OverloadSuggestion? {
        if (trackingType != TrackingType.WEIGHT_REPS || targetSets <= 0 || targetReps <= 0) return null
        if (history.size < REQUIRED_CONSISTENT_SESSIONS) return null
        val recent = history.take(REQUIRED_CONSISTENT_SESSIONS)
        val topWeights = recent.map { s -> s.sets.maxOfOrNull { it.weightKg } ?: return null }
        val weight = topWeights.first()
        if (weight <= 0f) return null
        if (topWeights.any { kotlin.math.abs(it - weight) > 0.01f }) return null
        val allMet = recent.all { s ->
            val atTop = s.sets.filter { kotlin.math.abs(it.weightKg - weight) <= 0.01f }
            atTop.size >= targetSets && atTop.all { it.reps >= targetReps }
        }
        if (!allMet) return null
        return OverloadSuggestion(weight, weight + increment(weight))
    }

    /** About 5% of the load, rounded to the nearest 1.25 kg plate step, clamped to 1.25..5 kg. */
    fun increment(weightKg: Float): Float {
        val step = ((weightKg * 0.05f) / 1.25f).roundToInt() * 1.25f
        return step.coerceIn(1.25f, 5f)
    }
}

// ------------------------------------------------------------------ frequency / consistency

data class WeekCount(val weekStart: LocalDate, val sessions: Int)

data class TrainingStats(
    val totalSessions: Int,
    val sessionsThisWeek: Int,
    val weeks: List<WeekCount>, // oldest -> newest, last element is the current week
    val activeWeeks: Int, // weeks with at least one session
    val goalPerWeek: Int?,
    val goalMetWeeks: Int? // null when the user has no weekly goal
)

object TrainingStatsCalculator {
    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun compute(
        sessionStartTimes: List<Long>,
        goalPerWeek: Int?,
        zone: ZoneId,
        now: Long,
        weeks: Int = 8
    ): TrainingStats {
        val currentWeek = weekStart(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
        val counts = sessionStartTimes
            .map { weekStart(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }
            .groupingBy { it }.eachCount()
        val list = (weeks - 1 downTo 0).map { back ->
            val start = currentWeek.minus(back.toLong(), ChronoUnit.WEEKS)
            WeekCount(start, counts[start] ?: 0)
        }
        val goal = goalPerWeek?.takeIf { it > 0 }
        return TrainingStats(
            totalSessions = sessionStartTimes.size,
            sessionsThisWeek = list.last().sessions,
            weeks = list,
            activeWeeks = list.count { it.sessions > 0 },
            goalPerWeek = goal,
            goalMetWeeks = goal?.let { g -> list.count { it.sessions >= g } }
        )
    }
}
