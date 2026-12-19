package com.gympro.app.domain.model

// ---------------------------------------------------------------------------------------------------------------------
// Agent 5: progress / body transformation domain models. Everything is stored canonically (kg, cm); units only affect display.
// ---------------------------------------------------------------------------------------------------------------------

enum class WeightUnit {
    KG, LB;

    companion object {
        fun from(value: String?): WeightUnit = values().firstOrNull { it.name == value } ?: KG
    }
}

enum class LengthUnit {
    CM, IN;

    companion object {
        fun from(value: String?): LengthUnit = values().firstOrNull { it.name == value } ?: CM
    }
}

data class UnitPreferences(val weight: WeightUnit = WeightUnit.KG, val length: LengthUnit = LengthUnit.CM)

/** One weigh-in. [weightKg] is always kilograms. [epochDay] is the calendar day in the device time zone. */
data class WeightEntry(
    val id: Long,
    val epochDay: Long,
    val measuredAt: Long,
    val weightKg: Float,
    val note: String? = null
)

/** Every body measurement the user can track. Each one is optional. */
enum class MeasurementField {
    CHEST, WAIST, HIPS, LEFT_ARM, RIGHT_ARM, LEFT_THIGH, RIGHT_THIGH, LEFT_CALF, RIGHT_CALF, NECK, SHOULDERS
}

/** One measuring session. [values] only contains the fields that were measured, in centimetres. */
data class BodyMeasurement(
    val id: Long,
    val epochDay: Long,
    val measuredAt: Long,
    val values: Map<MeasurementField, Float>,
    val note: String? = null
) {
    operator fun get(field: MeasurementField): Float? = values[field]
}

/** What the measurement editor saves. [values] in centimetres, only measured fields. [id] == 0 creates a new entry. */
data class MeasurementDraft(
    val id: Long = 0,
    val epochDay: Long,
    val values: Map<MeasurementField, Float>,
    val note: String? = null
)

/** A progress photo that lives in private app storage. [filePath] is absolute and only meant for decoding on this device. */
data class ProgressPhoto(
    val id: Long,
    val epochDay: Long,
    val takenAt: Long,
    val note: String?,
    val filePath: String,
    val fileExists: Boolean,
    val widthPx: Int,
    val heightPx: Int
)

sealed interface AddPhotoResult {
    data class Added(val id: Long) : AddPhotoResult
    /** The very same picture is already stored (identified by its content hash). Nothing new was saved. */
    data class Duplicate(val existingId: Long) : AddPhotoResult
    object Failed : AddPhotoResult
}

/** Where the camera should write: [uri] is a FileProvider URI, [captureId] identifies the temporary file. */
data class CaptureTarget(val captureId: String, val uri: String)

enum class GoalType {
    TARGET_WEIGHT, WAIST, WORKOUT_CONSISTENCY, STRENGTH, GENERAL;

    companion object {
        fun from(value: String?): GoalType = values().firstOrNull { it.name == value } ?: GENERAL
    }
}

data class ProgressGoal(
    val id: Long,
    val type: GoalType,
    val title: String,
    /** kg (weight, strength) or cm (waist) at creation time; null for other types. */
    val startValue: Float?,
    /** kg, cm or sessions per week; null for GENERAL goals. */
    val targetValue: Float?,
    val exerciseId: Long?,
    val targetEpochDay: Long?,
    val note: String?,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val createdAt: Long
)

/** What the goal editor saves. [id] == 0 creates a goal. */
data class GoalDraft(
    val id: Long = 0,
    val type: GoalType,
    val title: String,
    val startValue: Float?,
    val targetValue: Float?,
    val exerciseId: Long?,
    val targetEpochDay: Long?,
    val note: String?
)

enum class MilestoneType {
    WORKOUT_COUNT, WEIGHT_CHANGE, GOAL_ACHIEVED;

    companion object {
        fun from(value: String?): MilestoneType = values().firstOrNull { it.name == value } ?: WORKOUT_COUNT
    }
}

data class ProgressMilestone(
    val id: Long,
    val key: String,
    val type: MilestoneType,
    val value: Float?,
    val achievedAt: Long,
    val goalId: Long?
)

/** A milestone that should exist according to the current data (see [com.gympro.app.domain.logic.MilestoneEvaluator]). */
data class MilestoneDraft(
    val key: String,
    val type: MilestoneType,
    val value: Float?,
    val achievedAt: Long,
    val goalId: Long?
)

// ---- BMI ----

enum class BmiCategory { UNDERWEIGHT, NORMAL, OVERWEIGHT, OBESE }

enum class BmiStatus {
    OK,
    MISSING_HEIGHT,
    MISSING_WEIGHT,
    MISSING_BOTH,
    INVALID_INPUT,
    /** The adult BMI categories do not apply (age under 18, or too close to 18 to be sure from a birth year). */
    NOT_FOR_MINORS
}

/** [value] is set whenever height and weight are valid; [category] only when the adult categories may be applied. */
data class BmiResult(val status: BmiStatus, val value: Float? = null, val category: BmiCategory? = null)

// ---- Statistics / charts ----

data class WeightStats(
    val start: WeightEntry?,
    val current: WeightEntry?,
    /** current - start in kg; null with fewer than two entries (there is nothing to compare yet). */
    val changeKg: Float?,
    val entryCount: Int
)

enum class ChartRange(val days: Int?) {
    D7(7), D30(30), D90(90), D180(180), Y1(365), ALL(null);

    companion object {
        val nutritionRanges = listOf(D7, D30, D90)
    }
}

data class ChartPoint(val epochDay: Long, val value: Float)

data class ChartSeries(val key: String, val points: List<ChartPoint>)

/** The chart groups of the measurement charts. */
enum class MeasurementChartGroup(val fields: List<MeasurementField>) {
    WAIST(listOf(MeasurementField.WAIST)),
    CHEST(listOf(MeasurementField.CHEST)),
    ARMS(listOf(MeasurementField.LEFT_ARM, MeasurementField.RIGHT_ARM)),
    HIPS(listOf(MeasurementField.HIPS)),
    LEGS(listOf(MeasurementField.LEFT_THIGH, MeasurementField.RIGHT_THIGH, MeasurementField.LEFT_CALF, MeasurementField.RIGHT_CALF))
}

/** One day of the nutrition charts. A null value means nothing was logged that day (it is NOT zero intake). */
data class DailyNutritionPoint(val epochDay: Long, val calories: Float?, val proteinG: Float?)

data class FieldDelta(val field: MeasurementField, val before: Float?, val after: Float?) {
    /** after - before, only when both were measured. */
    val delta: Float? get() = if (before != null && after != null) after - before else null
}

// ---- Goals ----

/**
 * [fraction] is 0..1 when a percentage is meaningful, null otherwise (general goals, missing data).
 * [current] is in the goal's canonical unit.
 */
data class GoalProgress(
    val fraction: Float?,
    val current: Float?,
    val reached: Boolean
)

// ---- Timeline ----

enum class TimelineCategory { WEIGHT, MEASUREMENT, PHOTO, WORKOUT, RECORD, GOAL }

sealed interface TimelineEvent {
    /** Stable unique key (list keys, tie-breaks). */
    val key: String
    val at: Long
    val category: TimelineCategory

    data class WeightLogged(val entry: WeightEntry, val changeFromPreviousKg: Float?) : TimelineEvent {
        override val key get() = "weight:${entry.id}"
        override val at get() = entry.measuredAt
        override val category get() = TimelineCategory.WEIGHT
    }

    data class MeasurementLogged(val measurement: BodyMeasurement) : TimelineEvent {
        override val key get() = "measurement:${measurement.id}"
        override val at get() = measurement.measuredAt
        override val category get() = TimelineCategory.MEASUREMENT
    }

    data class PhotoAdded(val photo: ProgressPhoto) : TimelineEvent {
        override val key get() = "photo:${photo.id}"
        override val at get() = photo.takenAt
        override val category get() = TimelineCategory.PHOTO
    }

    data class WorkoutMilestone(val count: Int, override val at: Long) : TimelineEvent {
        override val key get() = "workouts:$count"
        override val category get() = TimelineCategory.WORKOUT
    }

    data class WeightMilestone(val kgMoved: Float, override val at: Long) : TimelineEvent {
        override val key get() = "weightchange:$kgMoved"
        override val category get() = TimelineCategory.WEIGHT
    }

    data class PersonalRecord(
        val exerciseId: Long,
        val exerciseName: String,
        val exerciseNameUr: String?,
        val weightKg: Float,
        val reps: Int,
        override val at: Long
    ) : TimelineEvent {
        override val key get() = "pr:$exerciseId"
        override val category get() = TimelineCategory.RECORD
    }

    data class GoalAchieved(val goalId: Long, val title: String, override val at: Long) : TimelineEvent {
        override val key get() = "goal:$goalId"
        override val category get() = TimelineCategory.GOAL
    }
}

// ---- Report ----

enum class ReportSection { PROFILE, WEIGHT, MEASUREMENTS, CHARTS, WORKOUTS, NUTRITION, PHOTOS }

/** [photoIds] is only used when [ReportSection.PHOTOS] is selected. Photos are NEVER included implicitly. */
data class ReportRequest(
    val fromEpochDay: Long?,
    val toEpochDay: Long,
    val sections: Set<ReportSection>,
    val photoIds: Set<Long> = emptySet()
)
