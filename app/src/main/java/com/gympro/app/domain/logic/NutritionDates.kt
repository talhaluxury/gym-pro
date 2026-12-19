package com.gympro.app.domain.logic

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Calendar-day maths for nutrition data. Days are identified by LocalDate.toEpochDay() in the device time zone. */
object NutritionDates {
    fun startMillis(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Last millisecond of the day (inclusive), so it can be used with SQL BETWEEN. */
    fun endMillis(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long = startMillis(epochDay + 1, zone) - 1

    fun epochDayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun today(zone: ZoneId = ZoneId.systemDefault()): Long = LocalDate.now(zone).toEpochDay()

    /**
     * Timestamp used for an entry logged on [epochDay]: the current moment when that day is today, otherwise
     * noon of that day, so back-dated entries always land inside the chosen date.
     */
    fun momentFor(epochDay: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (epochDayOf(now, zone) == epochDay) now
        else LocalDate.ofEpochDay(epochDay).atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()

    fun millisUntilNextDay(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        startMillis(epochDayOf(now, zone) + 1, zone) - now

    /** Emits today's epoch day now and again right after every midnight (also after a time-zone / clock change within a minute). */
    fun todayTicker(): Flow<Long> = flow {
        while (true) {
            emit(today())
            delay(minOf(millisUntilNextDay(System.currentTimeMillis()) + 500L, 60_000L))
        }
    }.distinctUntilChanged()
}
