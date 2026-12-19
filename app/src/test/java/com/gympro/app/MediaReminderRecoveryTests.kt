package com.gympro.app

import com.gympro.app.data.media.CatalogVideo
import com.gympro.app.data.media.VideoCatalog
import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class VideoSourcePolicyTest {
    @Test fun onlyHttpsIsAccepted() {
        assertTrue(VideoSourcePolicy.isAllowed("https://videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("http://videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("file:///sdcard/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("javascript:alert(1)", null))
        assertFalse(VideoSourcePolicy.isAllowed("https://user:pw@videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("https://videos.example.org/a b.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("", null))
        assertFalse(VideoSourcePolicy.isAllowed(null, null))
    }

    @Test fun hostAllowListMatchesHostAndSubdomainsOnly() {
        val hosts = setOf("cdn.example.org")
        assertTrue(VideoSourcePolicy.isAllowed("https://cdn.example.org/a.mp4", hosts))
        assertTrue(VideoSourcePolicy.isAllowed("https://eu.cdn.example.org/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://notcdn.example.org/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://cdn.example.org.evil.com/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://cdn.example.org/a.mp4", emptySet()))
    }

    @Test fun qualityOptionsContainOnlyWhatTheSourceOffers() {
        assertEquals(listOf(720, 1080), VideoSourcePolicy.standardQualities(listOf(1080, 720, 240)))
        assertEquals(emptyList<Int>(), VideoSourcePolicy.standardQualities(listOf(240, 540)))
    }
}

class VideoCatalogTest {
    private val json = """
        {"allowedHosts":["cdn.example.org"],"videos":[
          {"exerciseSlug":"bench-press","url":"https://cdn.example.org/b.mp4","thumbnail":"https://cdn.example.org/b.jpg","title":"Bench","durationSec":45},
          {"exerciseSlug":"squat","url":"http://cdn.example.org/s.mp4"},
          {"exerciseSlug":"deadlift","url":"https://other.example.net/d.mp4"},
          {"exerciseSlug":"","url":"https://cdn.example.org/x.mp4"}
        ]}
    """.trimIndent()

    @Test fun invalidEntriesAreDropped() {
        val valid = VideoCatalog.parse(json).validVideos()
        assertEquals(listOf("bench-press"), valid.map { it.exerciseSlug })
        assertEquals(45L, valid.first().durationSec)
    }

    @Test fun mediaKeyIsStableAndChangesWithTheUrl() {
        val a = CatalogVideo("bench-press", "https://cdn.example.org/b.mp4", null, null, null, null)
        assertEquals(a.mediaKey, a.copy().mediaKey)
        assertNotEquals(a.mediaKey, a.copy(url = "https://cdn.example.org/b2.mp4").mediaKey)
        assertTrue(a.mediaKey.startsWith("catalog:bench-press:"))
    }

    /** The shipped catalog must not contain invented or scraped URLs. */
    @Test fun shippedCatalogIsEmptyUntilAuthorizedVideosAreAdded() {
        val file = listOf("src/main/assets/video_sources.json", "app/src/main/assets/video_sources.json").map(::File).first { it.exists() }
        val catalog = VideoCatalog.parse(file.readText())
        assertTrue(catalog.videos.isEmpty())
    }
}

class ReminderLogicTest {
    private val zone = ZoneId.of("UTC")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone)
    private fun reminder(h: Int, m: Int, mask: Int = Days.ALL, enabled: Boolean = true, interval: Int = 0, end: Int = 21, kind: ReminderKind = ReminderKind.GENERAL) =
        Reminder(1, kind, "", h, m, mask, enabled, interval, end)

    @Test fun nextTriggerIsStrictlyInTheFuture() {
        val r = reminder(8, 0)
        assertEquals(at(2026, 12, 19, 8, 0), ReminderLogic.nextTrigger(r, at(2026, 12, 19, 7, 0)))
        assertEquals(at(2026, 12, 20, 8, 0), ReminderLogic.nextTrigger(r, at(2026, 12, 19, 8, 0)))
    }

    @Test fun onlyChosenDaysFire() {
        val mondays = reminder(8, 0, mask = 1)
        // 2026-12-16 is a Wednesday, the next Monday is 2026-12-21
        assertEquals(at(2026, 12, 21, 8, 0), ReminderLogic.nextTrigger(mondays, at(2026, 12, 16, 12, 0)))
    }

    @Test fun disabledOrDaylessRemindersNeverFire() {
        assertNull(ReminderLogic.nextTrigger(reminder(8, 0, enabled = false), at(2026, 12, 19, 7, 0)))
        assertNull(ReminderLogic.nextTrigger(reminder(8, 0, mask = 0), at(2026, 12, 19, 7, 0)))
    }

    @Test fun waterRemindersRepeatInsideTheirWindow() {
        val r = reminder(9, 0, interval = 2, end = 21, kind = ReminderKind.WATER)
        assertEquals(listOf(9, 11, 13, 15, 17, 19, 21).map { it * 60 }, ReminderLogic.timesOfDay(r))
        assertEquals(at(2026, 12, 19, 13, 0), ReminderLogic.nextTrigger(r, at(2026, 12, 19, 12, 30)))
        assertEquals(at(2026, 12, 20, 9, 0), ReminderLogic.nextTrigger(r, at(2026, 12, 19, 21, 30)))
    }

    @Test fun neverMoreThanTwelveNotificationsPerDay() {
        val r = reminder(0, 0, interval = 1, end = 23, kind = ReminderKind.WATER)
        assertEquals(ReminderLogic.MAX_PER_DAY, ReminderLogic.timesOfDay(r).size)
    }

    @Test fun validation() {
        fun draft(h: Int = 8, m: Int = 0, mask: Int = Days.ALL, interval: Int = 0, end: Int = 21, kind: ReminderKind = ReminderKind.GENERAL) =
            ReminderDraft(kind = kind, hour = h, minute = m, daysMask = mask, intervalHours = interval, endHour = end)
        assertEquals(ReminderValidation.OK, ReminderLogic.validate(draft()))
        assertEquals(ReminderValidation.NO_DAYS, ReminderLogic.validate(draft(mask = 0)))
        assertEquals(ReminderValidation.BAD_TIME, ReminderLogic.validate(draft(h = 24)))
        assertEquals(ReminderValidation.BAD_INTERVAL, ReminderLogic.validate(draft(interval = 2))) // interval only for water
        assertEquals(ReminderValidation.BAD_INTERVAL, ReminderLogic.validate(draft(h = 22, interval = 2, end = 20, kind = ReminderKind.WATER)))
        assertEquals(ReminderValidation.OK, ReminderLogic.validate(draft(interval = 2, kind = ReminderKind.WATER)))
    }

    @Test fun workoutReminderInThePastIsIgnored() {
        val day = LocalDate.of(2026, 12, 19).toEpochDay()
        assertNull(ReminderLogic.workoutTrigger(day, null, at(2026, 12, 19, 7, 0)))
        assertNull(ReminderLogic.workoutTrigger(day, 6 * 60, at(2026, 12, 19, 7, 0)))
        assertEquals(at(2026, 12, 19, 18, 0), ReminderLogic.workoutTrigger(day, 18 * 60, at(2026, 12, 19, 7, 0)))
    }

    @Test fun legacyReminderTypesAreReadLeniently() {
        assertEquals(ReminderKind.GENERAL, ReminderKind.from("CUSTOM"))
        assertEquals(ReminderKind.MEAL_LUNCH, ReminderKind.from("MEAL"))
        assertEquals(ReminderKind.WATER, ReminderKind.from("WATER"))
        assertEquals(ReminderKind.GENERAL, ReminderKind.from("???"))
    }
}

class SleepLogicTest {
    private val zone = ZoneId.of("UTC")
    private val wake = LocalDate.of(2026, 12, 19)

    private fun entry(id: Long, wakeDate: LocalDate, bed: Int, wakeMin: Int, quality: Int? = null): SleepEntry {
        val (s, e) = SleepLogic.resolve(wakeDate, bed, wakeMin, zone)
        return SleepEntry(id, s, e, quality, null)
    }

    @Test fun bedtimeBeforeMidnightBelongsToThePreviousDay() {
        val (s, e) = SleepLogic.resolve(wake, 23 * 60 + 30, 7 * 60, zone)
        assertEquals(450, ((e - s) / 60_000).toInt())
    }

    @Test fun bedtimeAfterMidnightIsTheSameDay() {
        val (s, e) = SleepLogic.resolve(wake, 60, 7 * 60, zone)
        assertEquals(360, ((e - s) / 60_000).toInt())
    }

    @Test fun durationLimits() {
        assertFalse(SleepLogic.isValidDuration(0, 10 * 60_000L))
        assertTrue(SleepLogic.isValidDuration(0, 8 * 3_600_000L))
        assertFalse(SleepLogic.isValidDuration(0, 21 * 3_600_000L))
        val (s, e) = SleepLogic.resolve(wake, 7 * 60, 7 * 60, zone) // same time = zero length
        assertFalse(SleepLogic.isValidDuration(s, e))
    }

    @Test fun summaryAveragesOnlyDaysWithData() {
        val entries = listOf(entry(1, wake, 23 * 60, 7 * 60, 4), entry(2, wake.minusDays(1), 23 * 60, 6 * 60, 2))
        val s = SleepLogic.summarize(entries, wake, 7, zone)
        assertEquals(7, s.days.size)
        assertEquals(wake, s.days.last().date)
        assertEquals((480 + 420) / 2, s.averageMinutes)
        assertEquals(480, s.lastNightMinutes)
        assertEquals(3f, s.averageQuality!!, 0.001f)
    }

    @Test fun noEntriesMeansNoAverage() {
        val s = SleepLogic.summarize(emptyList(), wake, 7, zone)
        assertNull(s.averageMinutes)
        assertNull(s.lastNightMinutes)
        assertEquals(SleepConsistency.NOT_ENOUGH_DATA, s.consistency)
    }

    @Test fun consistencyFromBedtimeSpread() {
        val steady = (0..3).map { entry(it.toLong() + 1, wake.minusDays(it.toLong()), 23 * 60, 7 * 60) }
        assertEquals(SleepConsistency.HIGH, SleepLogic.summarize(steady, wake, 7, zone).consistency)
        val irregular = listOf(entry(1, wake, 22 * 60, 6 * 60), entry(2, wake.minusDays(1), 30, 8 * 60), entry(3, wake.minusDays(2), 2 * 60, 9 * 60))
        assertEquals(SleepConsistency.LOW, SleepLogic.summarize(irregular, wake, 7, zone).consistency)
        assertEquals(SleepConsistency.NOT_ENOUGH_DATA, SleepLogic.consistencyOf(2, 10))
    }
}

class RecoveryLogicTest {
    private val today = LocalDate.of(2026, 12, 19)
    private val t = today.toEpochDay()

    @Test fun trainingLoadCountsStreakAndGap() {
        val load = RecoveryLogic.trainingLoad(setOf(t, t - 1, t - 2, t - 5), today)
        assertEquals(3, load.currentStreak)
        assertEquals(4, load.daysTrainedLast7)
        assertEquals(0, load.daysSinceLast)
        val rested = RecoveryLogic.trainingLoad(setOf(t - 3), today)
        assertEquals(0, rested.currentStreak)
        assertEquals(3, rested.daysSinceLast)
    }

    @Test fun streakEndingYesterdayStillCounts() {
        assertEquals(4, RecoveryLogic.trainingLoad(setOf(t - 1, t - 2, t - 3, t - 4), today).currentStreak)
    }

    @Test fun adviceReflectsOnlyWhatTheUserRecorded() {
        val none = RecoveryLogic.trainingLoad(emptySet(), today)
        assertEquals(listOf(RecoveryAdvice.NO_DATA), RecoveryLogic.advice(none, null, null, null))
        assertEquals(listOf(RecoveryAdvice.GET_MOVING), RecoveryLogic.advice(none, 2, 4, null))
        val streak = RecoveryLogic.trainingLoad(setOf(t, t - 1, t - 2, t - 3), today)
        assertTrue(RecoveryAdvice.REST_SUGGESTED_STREAK in RecoveryLogic.advice(streak, null, null, null))
        assertTrue(RecoveryAdvice.TAKE_IT_EASY in RecoveryLogic.advice(none, 5, 3, null))
        assertTrue(RecoveryAdvice.TAKE_IT_EASY in RecoveryLogic.advice(none, 2, 2, null))
        assertTrue(RecoveryAdvice.SLEEP_LOW in RecoveryLogic.advice(none, null, null, 5 * 60))
        val ok = RecoveryLogic.trainingLoad(setOf(t - 1), today)
        assertEquals(listOf(RecoveryAdvice.LOOKING_GOOD), RecoveryLogic.advice(ok, 2, 4, 7 * 60))
    }
}
