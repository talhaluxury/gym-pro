package com.gympro.app.domain.logic

import com.gympro.app.domain.model.Days
import com.gympro.app.domain.model.Reminder
import com.gympro.app.domain.model.ReminderDraft
import com.gympro.app.domain.model.ReminderKind
import com.gympro.app.domain.model.ReminderValidation
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Pure reminder maths. Android scheduling (WorkManager) lives in data/reminder and only asks this class "when next?". */
object ReminderLogic {
    const val MAX_PER_DAY = 12
    val WATER_INTERVALS = listOf(1, 2, 3, 4)

    fun validate(d: ReminderDraft): ReminderValidation = when {
        d.hour !in 0..23 || d.minute !in 0..59 -> ReminderValidation.BAD_TIME
        d.daysMask and Days.ALL == 0 -> ReminderValidation.NO_DAYS
        d.intervalHours < 0 || d.intervalHours > 12 -> ReminderValidation.BAD_INTERVAL
        d.intervalHours > 0 && (d.kind != ReminderKind.WATER || d.endHour !in d.hour..23) -> ReminderValidation.BAD_INTERVAL
        else -> ReminderValidation.OK
    }

    /** Times of day (minutes after midnight) at which [r] fires on an allowed day. At most [MAX_PER_DAY]. */
    fun timesOfDay(r: Reminder): List<Int> {
        val start = r.hour * 60 + r.minute
        if (r.intervalHours <= 0) return listOf(start)
        val end = r.endHour * 60 + 59
        return generateSequence(start) { it + r.intervalHours * 60 }.takeWhile { it <= end }.take(MAX_PER_DAY).toList()
    }

    /** The first firing strictly after [now] (same zone as [now]); null when the reminder is disabled or has no days. */
    fun nextTrigger(r: Reminder, now: ZonedDateTime): ZonedDateTime? {
        if (!r.isEnabled || r.daysMask and Days.ALL == 0) return null
        val times = timesOfDay(r)
        var date: LocalDate = now.toLocalDate()
        repeat(8) {
            if (Days.contains(r.daysMask, date.dayOfWeek.value)) {
                for (t in times) {
                    val candidate = ZonedDateTime.of(date, LocalTime.of(t / 60, t % 60), now.zone)
                    if (candidate.isAfter(now)) return candidate
                }
            }
            date = date.plusDays(1)
        }
        return null
    }

    fun delayUntil(trigger: ZonedDateTime, now: ZonedDateTime): Duration =
        Duration.between(now, trigger).let { if (it.isNegative) Duration.ZERO else it }

    /** When a one-off workout reminder fires, or null if [reminderMinutes] is missing or already in the past. */
    fun workoutTrigger(epochDay: Long, reminderMinutes: Int?, now: ZonedDateTime): ZonedDateTime? {
        if (reminderMinutes == null) return null
        val t = ZonedDateTime.of(LocalDate.ofEpochDay(epochDay), LocalTime.of(reminderMinutes / 60, reminderMinutes % 60), now.zone)
        return t.takeIf { it.isAfter(now) }
    }
}
