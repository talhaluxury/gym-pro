package com.gympro.app.domain.model

data class SleepEntry(
    val id: Long,
    val sleepStart: Long,
    val sleepEnd: Long,
    /** 1..5 or null */
    val quality: Int?,
    val note: String?
) {
    val durationMinutes: Int get() = ((sleepEnd - sleepStart) / 60_000L).toInt()
}

data class SleepDraft(val id: Long = 0, val sleepStart: Long, val sleepEnd: Long, val quality: Int?, val note: String?)

enum class SleepSaveResult { SAVED, INVALID_DURATION, OVERLAP, IN_FUTURE }

data class RecoveryEntry(val id: Long, val epochDay: Long, val soreness: Int, val energy: Int, val recovery: Int, val note: String?)

data class RecoveryDraft(val epochDay: Long, val soreness: Int, val energy: Int, val recovery: Int, val note: String?)

enum class RestDayResult { MARKED, HAS_SCHEDULED_WORKOUT, HAS_COMPLETED_WORKOUT }

/** Results of [com.gympro.app.domain.repository.CalendarRepository.scheduleWorkout]. */
sealed interface ScheduleResult {
    data class Scheduled(val id: Long) : ScheduleResult
    object Duplicate : ScheduleResult
    object InvalidDay : ScheduleResult
}
