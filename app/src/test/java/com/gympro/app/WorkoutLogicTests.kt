package com.gympro.app

import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.TrackingType
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

private fun ws(ex: Long, w: Float?, reps: Int?, t: Long, type: TrackingType = TrackingType.WEIGHT_REPS, dur: Int? = null) =
    LoggedSet(ex, type, w, reps, dur, t)

class RecordsCalculatorTest {
    @Test fun maxWeightAndBestRepsPerLoad() {
        val r = RecordsCalculator.compute(
            listOf(ws(1, 60f, 8, 1), ws(1, 60f, 10, 2), ws(1, 80f, 3, 3), ws(1, 40f, 15, 4))
        ).single()
        assertEquals(80f, r.maxWeight!!.weightKg, 0.001f)
        assertEquals(3, r.maxWeight!!.reps)
        // 10 reps at 60 kg is the best at that load and is never compared with other loads
        assertEquals(10, r.bestRepsAtWeight.first { it.weightKg == 60f }.reps)
        assertEquals(15, r.bestRepsAtWeight.first { it.weightKg == 40f }.reps)
    }

    @Test fun exercisesAreNeverMixed() {
        val list = RecordsCalculator.compute(listOf(ws(1, 100f, 5, 1), ws(2, 20f, 12, 2)))
        assertEquals(2, list.size)
        assertEquals(100f, list.first { it.exerciseId == 1L }.maxWeight!!.weightKg, 0.001f)
        assertEquals(20f, list.first { it.exerciseId == 2L }.maxWeight!!.weightKg, 0.001f)
    }

    @Test fun invalidSetsAreIgnored() {
        assertTrue(RecordsCalculator.compute(listOf(ws(1, 50f, 0, 1), ws(1, 50f, null, 2))).isEmpty())
    }

    @Test fun bodyweightSetsGiveRepRecordButNoMaxWeight() {
        val r = RecordsCalculator.compute(listOf(ws(3, null, 12, 1, TrackingType.BODYWEIGHT_REPS), ws(3, null, 15, 2, TrackingType.BODYWEIGHT_REPS))).single()
        assertNull(r.maxWeight)
        assertEquals(15, r.bestRepsAtWeight.single().reps)
        assertEquals(0f, r.bestRepsAtWeight.single().weightKg, 0.001f)
    }

    @Test fun timedExercisesOnlyHaveLongestDuration() {
        val r = RecordsCalculator.compute(
            listOf(ws(4, null, null, 1, TrackingType.DURATION, 30), ws(4, null, null, 2, TrackingType.DURATION, 45))
        ).single()
        assertEquals(45, r.longestDuration!!.seconds)
        assertNull(r.maxWeight)
        assertTrue(r.bestRepsAtWeight.isEmpty())
    }

    @Test fun tieKeepsEarliestAchievement() {
        val r = RecordsCalculator.compute(listOf(ws(1, 60f, 8, 5), ws(1, 60f, 8, 1))).single()
        assertEquals(1L, r.maxWeight!!.achievedAt)
    }
}

class ProgressionEngineTest {
    private fun session(id: Long, vararg sets: Pair<Float, Int>) = SessionPerformance(id, id, sets.map { PerformedSet(it.first, it.second) })

    @Test fun suggestsSmallIncreaseAfterTwoConsistentSessions() {
        val s = ProgressionEngine.suggest(
            TrackingType.WEIGHT_REPS,
            listOf(session(2, 60f to 8, 60f to 8, 60f to 9), session(1, 60f to 8, 60f to 8, 60f to 8)), 3, 8
        )
        assertNotNull(s)
        assertEquals(60f, s!!.currentWeightKg, 0.001f)
        assertEquals(62.5f, s.suggestedWeightKg, 0.001f)
    }

    @Test fun noSuggestionWithTooLittleHistory() =
        assertNull(ProgressionEngine.suggest(TrackingType.WEIGHT_REPS, listOf(session(1, 60f to 8, 60f to 8, 60f to 8)), 3, 8))

    @Test fun noSuggestionWhenATargetWasMissed() =
        assertNull(ProgressionEngine.suggest(TrackingType.WEIGHT_REPS, listOf(session(2, 60f to 8, 60f to 8, 60f to 6), session(1, 60f to 8, 60f to 8, 60f to 8)), 3, 8))

    @Test fun noSuggestionWhenWeightChangedBetweenSessions() =
        assertNull(ProgressionEngine.suggest(TrackingType.WEIGHT_REPS, listOf(session(2, 65f to 8, 65f to 8, 65f to 8), session(1, 60f to 8, 60f to 8, 60f to 8)), 3, 8))

    @Test fun noSuggestionForTooFewSets() =
        assertNull(ProgressionEngine.suggest(TrackingType.WEIGHT_REPS, listOf(session(2, 60f to 8, 60f to 8), session(1, 60f to 8, 60f to 8)), 3, 8))

    @Test fun neverSuggestsForBodyweightOrTimed() {
        val h = listOf(session(2, 0f to 10, 0f to 10, 0f to 10), session(1, 0f to 10, 0f to 10, 0f to 10))
        assertNull(ProgressionEngine.suggest(TrackingType.BODYWEIGHT_REPS, h, 3, 10))
        assertNull(ProgressionEngine.suggest(TrackingType.DURATION, h, 3, 10))
    }

    @Test fun incrementIsSmallAndClamped() {
        assertEquals(1.25f, ProgressionEngine.increment(20f), 0.001f)
        assertEquals(2.5f, ProgressionEngine.increment(60f), 0.001f)
        assertEquals(5f, ProgressionEngine.increment(300f), 0.001f)
    }
}

class SessionStatsTest {
    @Test fun totalsCountOnlyValidCompletedSets() {
        val t = SessionStatsCalculator.compute(
            listOf(
                ws(1, 60f, 8, 1), ws(1, 60f, 8, 2), ws(2, null, 10, 3, TrackingType.BODYWEIGHT_REPS),
                ws(3, null, null, 4, TrackingType.DURATION, 60), ws(1, 60f, 0, 5)
            )
        )
        assertEquals(3, t.exercisesCompleted)
        assertEquals(4, t.totalSets)
        assertEquals(26, t.totalReps) // timed sets add no reps; the 0-rep set is ignored
        assertEquals(960f, t.totalVolumeKg, 0.001f)
    }

    @Test fun emptyInputGivesZeros() = assertEquals(SessionTotals(0, 0, 0, 0f), SessionStatsCalculator.compute(emptyList()))
}

class TrainingStatsTest {
    private val zone = ZoneOffset.UTC
    private fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun countsPerWeekAndGoal() {
        val now = ms(LocalDate.of(2026, 12, 16)) // Wednesday; week starts Mon 14 Dec
        val sessions = listOf(
            ms(LocalDate.of(2026, 12, 14)), ms(LocalDate.of(2026, 12, 15)), // this week: 2
            ms(LocalDate.of(2026, 12, 8)), ms(LocalDate.of(2026, 12, 9)), ms(LocalDate.of(2026, 12, 11)) // last week: 3
        )
        val s = TrainingStatsCalculator.compute(sessions, goalPerWeek = 3, zone = zone, now = now)
        assertEquals(5, s.totalSessions)
        assertEquals(2, s.sessionsThisWeek)
        assertEquals(8, s.weeks.size)
        assertEquals(3, s.weeks[s.weeks.size - 2].sessions)
        assertEquals(2, s.activeWeeks)
        assertEquals(1, s.goalMetWeeks) // only last week reached 3
    }

    @Test fun noGoalMeansNoGoalMetCount() {
        val s = TrainingStatsCalculator.compute(emptyList(), goalPerWeek = null, zone = zone, now = 0L)
        assertNull(s.goalMetWeeks)
        assertEquals(0, s.activeWeeks)
    }
}
