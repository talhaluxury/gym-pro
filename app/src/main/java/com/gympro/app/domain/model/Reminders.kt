package com.gympro.app.domain.model

/** What a reminder is about. Also decides the notification channel and the screen that opens when it is tapped. */
enum class ReminderKind {
    WORKOUT, WATER, MEAL_BREAKFAST, MEAL_LUNCH, MEAL_DINNER,
    PROGRESS_WEIGHT, PROGRESS_MEASUREMENTS, PROGRESS_PHOTO,
    REST_DAY, SLEEP, GENERAL;

    companion object {
        /** Lenient: Agent 1 stored WORKOUT | WATER | MEAL | SLEEP | CUSTOM. */
        fun from(type: String?): ReminderKind = when (type) {
            "MEAL" -> MEAL_LUNCH
            "CUSTOM" -> GENERAL
            else -> values().firstOrNull { it.name == type } ?: GENERAL
        }
    }
}

/** Monday = bit 0 ... Sunday = bit 6 (same as Agent 1's `daysMask`). */
object Days {
    const val ALL = 127
    fun contains(mask: Int, isoDayOfWeek: Int): Boolean = mask and (1 shl (isoDayOfWeek - 1)) != 0
    fun toggle(mask: Int, isoDayOfWeek: Int): Int = mask xor (1 shl (isoDayOfWeek - 1))
}

data class Reminder(
    val id: Long,
    val kind: ReminderKind,
    val title: String,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val isEnabled: Boolean,
    /** 0 = once a day; N > 0 = every N hours from hour:minute until [endHour] (only used for water). */
    val intervalHours: Int,
    val endHour: Int
)

data class ReminderDraft(
    val id: Long = 0,
    val kind: ReminderKind,
    val title: String = "",
    val hour: Int,
    val minute: Int,
    val daysMask: Int = Days.ALL,
    val isEnabled: Boolean = true,
    val intervalHours: Int = 0,
    val endHour: Int = 21
)

enum class ReminderValidation { OK, NO_DAYS, BAD_TIME, BAD_INTERVAL }
