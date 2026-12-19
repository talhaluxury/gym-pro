package com.gympro.app.domain.logic

import com.gympro.app.domain.model.DailyNutritionPoint
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.GoalProgress
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.HistoryItem
import com.gympro.app.domain.model.MilestoneDraft
import com.gympro.app.domain.model.MilestoneType
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressMilestone
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.TimelineCategory
import com.gympro.app.domain.model.TimelineEvent
import com.gympro.app.domain.model.WeightEntry
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

// ---------------------------------------------------------------------------------------------------------------------
// Goals
// ---------------------------------------------------------------------------------------------------------------------

object GoalCalculator {
    /**
     * Progress of one goal from real data only.
     * - TARGET_WEIGHT / WAIST: how far [current] moved from the goal's start value to its target (works for losing and gaining).
     * - STRENGTH: best logged weight for the exercise relative to the start value (0 when the goal was created).
     * - WORKOUT_CONSISTENCY: sessions completed this week / sessions per week wanted.
     * - GENERAL: no number, so no percentage.
     * The fraction is null whenever a percentage would not mean anything (missing data, no numeric target).
     */
    fun progress(
        goal: ProgressGoal,
        currentWeightKg: Float?,
        latestWaistCm: Float?,
        strengthBestKg: Float?,
        sessionsThisWeek: Int
    ): GoalProgress = when (goal.type) {
        GoalType.TARGET_WEIGHT -> linear(goal.startValue, currentWeightKg, goal.targetValue)
        GoalType.WAIST -> linear(goal.startValue, latestWaistCm, goal.targetValue)
        GoalType.STRENGTH -> linear(goal.startValue ?: 0f, strengthBestKg, goal.targetValue)
        GoalType.WORKOUT_CONSISTENCY -> {
            val target = goal.targetValue
            if (target == null || target <= 0f) GoalProgress(null, sessionsThisWeek.toFloat(), false)
            else GoalProgress((sessionsThisWeek / target).coerceIn(0f, 1f), sessionsThisWeek.toFloat(), sessionsThisWeek >= target)
        }
        GoalType.GENERAL -> GoalProgress(null, null, false)
    }

    private fun linear(start: Float?, current: Float?, target: Float?): GoalProgress {
        if (current == null || target == null) return GoalProgress(null, current, false)
        if (start == null) return GoalProgress(null, current, abs(current - target) < 0.05f)
        if (abs(start - target) < 1e-4f) {
            val reached = abs(current - target) < 0.05f
            return GoalProgress(if (reached) 1f else null, current, reached)
        }
        val reached = if (start > target) current <= target else current >= target
        val fraction = ((start - current) / (start - target)).coerceIn(0f, 1f)
        return GoalProgress(if (reached) 1f else fraction, current, reached)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Streaks
// ---------------------------------------------------------------------------------------------------------------------

object WeekStreak {
    /**
     * Consecutive weeks (Mon-Sun) in which the user completed at least [goalPerWeek] workouts (1 when no goal is set).
     * The current week counts when it already meets the target; a current week that has not met it YET does not break
     * the streak. A day streak would break on every planned rest day, so weeks are used.
     */
    fun current(sessionTimes: List<Long>, goalPerWeek: Int?, zone: ZoneId, now: Long): Int {
        val need = (goalPerWeek ?: 1).coerceAtLeast(1)
        val counts = sessionTimes
            .map { TrainingStatsCalculator.weekStart(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }
            .groupingBy { it }.eachCount()
        var week = TrainingStatsCalculator.weekStart(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
        var streak = 0
        if ((counts[week] ?: 0) >= need) streak++
        week = week.minusWeeks(1)
        while ((counts[week] ?: 0) >= need) {
            streak++
            week = week.minusWeeks(1)
        }
        return streak
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Milestones
// ---------------------------------------------------------------------------------------------------------------------

object MilestoneEvaluator {
    val workoutThresholds = listOf(1, 5, 10, 25, 50, 100, 250, 500, 1000)
    val weightThresholdsKg = listOf(1f, 2f, 5f, 10f, 15f, 20f, 25f, 30f, 40f, 50f)

    fun workoutKey(count: Int) = "WORKOUT_COUNT:$count"
    fun weightKey(kg: Float) = "WEIGHT_CHANGE:${kg.toInt()}"
    fun goalKey(goalId: Long) = "GOAL_ACHIEVED:$goalId"

    /**
     * Everything the user has really achieved, according to the data right now.
     * @param workoutEndTimes completion time of every finished workout
     * @param weights all weigh-ins
     * @param targetWeightKg the user's target; weight milestones only exist for movement TOWARDS it
     */
    fun evaluate(
        workoutEndTimes: List<Long>,
        weights: List<WeightEntry>,
        targetWeightKg: Float?,
        goals: List<ProgressGoal>
    ): List<MilestoneDraft> {
        val out = ArrayList<MilestoneDraft>()

        val ends = workoutEndTimes.sorted()
        workoutThresholds.filter { it <= ends.size }.forEach { n ->
            out += MilestoneDraft(workoutKey(n), MilestoneType.WORKOUT_COUNT, n.toFloat(), ends[n - 1], null)
        }

        val ordered = weights.sortedWith(compareBy({ it.measuredAt }, { it.id }))
        if (ordered.size >= 2 && targetWeightKg != null) {
            val start = ordered.first().weightKg
            val distance = abs(targetWeightKg - start)
            if (distance >= 0.05f) {
                val towardsLower = targetWeightKg < start
                weightThresholdsKg.filter { it <= distance }.forEach { t ->
                    val hit = ordered.firstOrNull { e -> if (towardsLower) start - e.weightKg >= t else e.weightKg - start >= t }
                    if (hit != null) out += MilestoneDraft(weightKey(t), MilestoneType.WEIGHT_CHANGE, t, hit.measuredAt, null)
                }
            }
        }

        goals.filter { it.isCompleted && it.completedAt != null }.forEach { g ->
            out += MilestoneDraft(goalKey(g.id), MilestoneType.GOAL_ACHIEVED, null, g.completedAt!!, g.id)
        }
        return out
    }

    data class Diff(
        val insert: List<MilestoneDraft>,
        val update: List<Pair<ProgressMilestone, MilestoneDraft>>,
        val deleteIds: List<Long>
    ) {
        val isEmpty get() = insert.isEmpty() && update.isEmpty() && deleteIds.isEmpty()
    }

    /** What has to change in the table so it equals [desired]. An already correct table gives an empty diff. */
    fun diff(existing: List<ProgressMilestone>, desired: List<MilestoneDraft>): Diff {
        val byKey = existing.associateBy { it.key }
        val desiredKeys = desired.map { it.key }.toSet()
        val insert = desired.filter { it.key !in byKey }
        val update = desired.mapNotNull { d ->
            val e = byKey[d.key]
            if (e != null && (e.achievedAt != d.achievedAt || e.value != d.value || e.goalId != d.goalId)) e to d else null
        }
        val delete = existing.filter { it.key !in desiredKeys }.map { it.id }
        return Diff(insert, update, delete)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Timeline
// ---------------------------------------------------------------------------------------------------------------------

object TimelineBuilder {
    /** Newest first; ties are broken by key so the order is stable. */
    fun build(
        weights: List<WeightEntry>,
        measurements: List<BodyMeasurement>,
        photos: List<ProgressPhoto>,
        milestones: List<ProgressMilestone>,
        goals: List<ProgressGoal>,
        records: List<TimelineEvent.PersonalRecord>
    ): List<TimelineEvent> {
        val events = ArrayList<TimelineEvent>()

        val ascending = weights.sortedWith(compareBy({ it.measuredAt }, { it.id }))
        ascending.forEachIndexed { i, e ->
            val previous = ascending.getOrNull(i - 1)
            events += TimelineEvent.WeightLogged(e, previous?.let { e.weightKg - it.weightKg })
        }
        measurements.forEach { events += TimelineEvent.MeasurementLogged(it) }
        photos.forEach { events += TimelineEvent.PhotoAdded(it) }

        val goalsById = goals.associateBy { it.id }
        milestones.forEach { m ->
            when (m.type) {
                MilestoneType.WORKOUT_COUNT -> m.value?.let { events += TimelineEvent.WorkoutMilestone(it.toInt(), m.achievedAt) }
                MilestoneType.WEIGHT_CHANGE -> m.value?.let { events += TimelineEvent.WeightMilestone(it, m.achievedAt) }
                MilestoneType.GOAL_ACHIEVED -> goalsById[m.goalId]?.let { events += TimelineEvent.GoalAchieved(it.id, it.title, m.achievedAt) }
            }
        }
        events += records
        return events.sortedWith(compareByDescending<TimelineEvent> { it.at }.thenBy { it.key })
    }

    /** An empty [categories] set means "no filter". */
    fun filter(events: List<TimelineEvent>, categories: Set<TimelineCategory>): List<TimelineEvent> =
        if (categories.isEmpty()) events else events.filter { it.category in categories }
}

// ---------------------------------------------------------------------------------------------------------------------
// Report maths
// ---------------------------------------------------------------------------------------------------------------------

data class PeriodWeightSummary(val first: WeightEntry?, val last: WeightEntry?, val changeKg: Float?, val count: Int)

data class WorkoutSummary(
    val sessions: Int,
    val totalMinutes: Int,
    val totalVolumeKg: Float,
    val averagePerWeek: Float?
)

data class NutritionSummary(
    val loggedDays: Int,
    val totalDays: Int,
    val averageCalories: Float?,
    val averageProteinG: Float?
)

object ReportMath {
    fun inPeriod(epochDay: Long, from: Long?, to: Long) = epochDay <= to && (from == null || epochDay >= from)

    fun weightSummary(weights: List<WeightEntry>, from: Long?, to: Long): PeriodWeightSummary {
        val list = weights.filter { inPeriod(it.epochDay, from, to) }.sortedWith(compareBy({ it.measuredAt }, { it.id }))
        if (list.isEmpty()) return PeriodWeightSummary(null, null, null, 0)
        val change = if (list.size >= 2) list.last().weightKg - list.first().weightKg else null
        return PeriodWeightSummary(list.first(), list.last(), change, list.size)
    }

    fun workoutSummary(history: List<HistoryItem>, from: Long?, to: Long, zone: ZoneId = ZoneId.systemDefault()): WorkoutSummary {
        val list = history.filter { inPeriod(NutritionDates.epochDayOf(it.endedAt, zone), from, to) }
        if (list.isEmpty()) return WorkoutSummary(0, 0, 0f, null)
        val first = from ?: NutritionDates.epochDayOf(list.minOf { it.endedAt }, zone)
        val days = (to - first + 1).coerceAtLeast(1)
        val weeks = days / 7f
        return WorkoutSummary(
            sessions = list.size,
            totalMinutes = (list.sumOf { it.durationSec.toLong() } / 60L).toInt(),
            totalVolumeKg = list.sumOf { it.totalVolumeKg.toDouble() }.toFloat(),
            averagePerWeek = if (weeks >= 1f) list.size / weeks else null
        )
    }

    /** Averages over the days that have data only; days without logged meals are not counted as zero. */
    fun nutritionSummary(days: List<DailyNutritionPoint>): NutritionSummary {
        val logged = days.filter { it.calories != null }
        return NutritionSummary(
            loggedDays = logged.size,
            totalDays = days.size,
            averageCalories = if (logged.isEmpty()) null else logged.sumOf { it.calories!!.toDouble() }.toFloat() / logged.size,
            averageProteinG = if (logged.isEmpty()) null else logged.sumOf { (it.proteinG ?: 0f).toDouble() }.toFloat() / logged.size
        )
    }
}
