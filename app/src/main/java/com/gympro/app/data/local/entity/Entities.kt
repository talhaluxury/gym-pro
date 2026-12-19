package com.gympro.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// All timestamps are epoch millis (UTC). Enum-like values are stored as Strings
// so later agents can extend them without a schema migration.

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val gender: String? = null,
    val birthYear: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val experienceLevel: String = "BEGINNER", // BEGINNER | INTERMEDIATE | ADVANCED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fitness_goal",
    foreignKeys = [ForeignKey(UserProfileEntity::class, ["id"], ["userId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("userId")]
)
data class FitnessGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val type: String, // e.g. LOSE_WEIGHT, BUILD_MUSCLE, MAINTAIN
    val targetValue: Float? = null,
    val targetDate: Long? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exercise",
    indices = [Index("muscleGroup"), Index("name"), Index("slug", unique = true)]
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String, // CHEST | BACK | SHOULDERS | BICEPS | TRICEPS | FOREARMS | LEGS | ABS | CARDIO | FULL_BODY
    val equipment: String? = null,
    val difficulty: String = "BEGINNER",
    val instructions: String? = null, // '\n' separated steps
    val mediaUri: String? = null,
    val isCustom: Boolean = false,
    // ---- Agent 3 additions (DB v2). Multi-line text columns use '\n' as the item separator. ----
    val slug: String? = null, // stable key for built-in exercises (seeding is idempotent on it)
    val nameUr: String? = null,
    val secondaryMuscles: String? = null, // comma separated
    val formGuidance: String? = null,
    val commonMistakes: String? = null,
    @ColumnInfo(defaultValue = "3") val recommendedSets: Int = 3,
    @ColumnInfo(defaultValue = "'8-12'") val recommendedReps: String = "8-12",
    @ColumnInfo(defaultValue = "90") val restSeconds: Int = 90,
    /** WEIGHT_REPS | BODYWEIGHT_REPS | DURATION */
    @ColumnInfo(defaultValue = "'WEIGHT_REPS'") val trackingType: String = "WEIGHT_REPS"
)

@Entity(tableName = "workout_plan", indices = [Index("slug", unique = true)])
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val difficulty: String = "BEGINNER",
    val isCustom: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    // ---- Agent 3 additions (DB v2) ----
    val slug: String? = null, // set for built-in programs only
    val goal: String? = null // FitnessGoal name, e.g. MUSCLE_GAIN
)

/**
 * One row per weekday of a plan's weekly template. [dayIndex] 0..6 = Monday..Sunday for programs;
 * a custom single workout is a plan with one day at index 0.
 */
@Entity(
    tableName = "workout_day",
    foreignKeys = [ForeignKey(WorkoutPlanEntity::class, ["id"], ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["planId", "dayIndex"], unique = true)]
)
data class WorkoutDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val dayIndex: Int,
    val name: String,
    val isRest: Boolean = false
)

/**
 * Join table so plans can reference exercises. This is the "WorkoutExerciseEntity" of the Agent 3 spec:
 * it already existed from Agent 1, so it is extended instead of duplicated.
 */
@Entity(
    tableName = "plan_exercise",
    foreignKeys = [
        ForeignKey(WorkoutPlanEntity::class, ["id"], ["planId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("planId"), Index("exerciseId")]
)
data class PlanExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val exerciseId: Long,
    val dayIndex: Int = 0,
    val orderIndex: Int = 0,
    val targetSets: Int = 3,
    val targetReps: Int = 10, // seconds for DURATION exercises
    // ---- Agent 3 additions (DB v2) ----
    val targetWeightKg: Float? = null,
    @ColumnInfo(defaultValue = "90") val restSeconds: Int = 90
)

@Entity(
    tableName = "workout_session",
    foreignKeys = [ForeignKey(WorkoutPlanEntity::class, ["id"], ["planId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("planId"), Index("startedAt"), Index("status")]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
    val notes: String? = null,
    // ---- Agent 3 additions (DB v2). The whole live session (incl. rest timer) is persisted here, ----
    // ---- so it survives process death and activity recreation. ----
    @ColumnInfo(defaultValue = "''") val name: String = "",
    /** IN_PROGRESS | PAUSED | COMPLETED | CANCELLED. Only COMPLETED sessions count anywhere. */
    @ColumnInfo(defaultValue = "'COMPLETED'") val status: String = "IN_PROGRESS",
    val dayIndex: Int? = null,
    val scheduledId: Long? = null,
    @ColumnInfo(defaultValue = "0") val currentExerciseOrder: Int = 0,
    val pausedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val pausedTotalMs: Long = 0,
    @ColumnInfo(defaultValue = "90") val restDurationSec: Int = 90,
    val restEndsAt: Long? = null, // wall-clock end of a running rest timer
    val restRemainingMs: Long? = null // remaining time of a paused rest timer
)

/**
 * One row per planned/performed set. Rows are created when the session starts (targets filled in),
 * then [reps]/[weightKg]/[durationSec] hold what the user actually did once [isCompleted] is true.
 */
@Entity(
    tableName = "workout_set",
    foreignKeys = [
        ForeignKey(WorkoutSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("sessionId"), Index("exerciseId")]
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val reps: Int? = null,
    val weightKg: Float? = null,
    val durationSec: Int? = null,
    // ---- Agent 3 additions (DB v2) ----
    @ColumnInfo(defaultValue = "0") val exerciseOrder: Int = 0,
    @ColumnInfo(defaultValue = "0") val targetReps: Int = 0,
    val targetWeightKg: Float? = null,
    @ColumnInfo(defaultValue = "0") val isCompleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isSkipped: Boolean = false,
    @ColumnInfo(defaultValue = "90") val restSeconds: Int = 90,
    val completedAt: Long? = null
)

/** Immutable summary written once, when a session is finished. Cancelled sessions never get one. */
@Entity(
    tableName = "workout_history",
    foreignKeys = [ForeignKey(WorkoutSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId", unique = true), Index("startedAt")]
)
data class WorkoutHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val name: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Int,
    val exercisesCompleted: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolumeKg: Float
)

/** A workout placed on a calendar date (program schedule or a manual booking). */
@Entity(
    tableName = "scheduled_workout",
    foreignKeys = [ForeignKey(WorkoutPlanEntity::class, ["id"], ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("epochDay"), Index("planId")]
)
data class ScheduledWorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long, // LocalDate.toEpochDay() in the device time zone
    val planId: Long,
    val dayIndex: Int,
    val title: String,
    val source: String, // PROGRAM | MANUAL
    val sessionId: Long? = null, // set when the workout was completed
    // ---- Agent 6 (DB v5) ----
    /** Minutes after midnight at which to notify the user about this workout; null = no reminder. */
    val reminderMinutes: Int? = null,
    val note: String? = null
)

/**
 * "FoodEntity" of the Agent 4 spec. It already existed from Agent 1, so it is extended instead of duplicated;
 * custom foods are the same table with isCustom = true (no separate CustomFoodEntity table).
 *
 * Nutrition columns keep their Agent 1 names but are per 100 [baseUnit] (g or ml; a household unit for custom foods
 * entered in pieces/cups). Fibre is nullable = "no data".
 */
@Entity(
    tableName = "food_item",
    indices = [Index("name"), Index("slug", unique = true), Index("category")]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val caloriesPer100g: Float,
    val proteinPer100g: Float = 0f,
    val carbsPer100g: Float = 0f,
    val fatPer100g: Float = 0f,
    val isCustom: Boolean = false,
    // ---- Agent 4 additions (DB v3) ----
    val slug: String? = null, // stable key for built-in foods (seeding is idempotent on it)
    val nameUr: String? = null,
    /** FoodCategory name. */
    @ColumnInfo(defaultValue = "'OTHER'") val category: String = "OTHER",
    val fiberPer100g: Float? = null,
    /** ServingUnit name the per-100 values refer to: G | ML (or a household unit for custom foods). */
    @ColumnInfo(defaultValue = "'G'") val baseUnit: String = "G",
    /** ServingUnit name of the household serving (PIECE, CUP, ...); equal to [baseUnit] when there is none. */
    @ColumnInfo(defaultValue = "'G'") val servingUnit: String = "G",
    /** Default quantity, in [servingUnit]. */
    @ColumnInfo(defaultValue = "100") val servingSize: Float = 100f,
    /** Base units in ONE [servingUnit] (1 piece = 40 g). 1 when the units are the same. */
    @ColumnInfo(defaultValue = "1") val unitBaseAmount: Float = 1f,
    /** ESTIMATE (built-in approximation) | USER (typed by the user). */
    @ColumnInfo(defaultValue = "'ESTIMATE'") val source: String = "ESTIMATE",
    /** A custom food that was deleted but is still referenced by logged meals (hidden from search, kept for history). */
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
)

@Entity(
    tableName = "meal_entry",
    foreignKeys = [ForeignKey(FoodItemEntity::class, ["id"], ["foodItemId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("foodItemId"), Index("loggedAt")]
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodItemId: Long,
    val mealType: String, // BREAKFAST | LUNCH | DINNER | SNACK
    /** Amount in the food's BASE unit (g / ml / household unit). Name kept from Agent 1. */
    val quantityGrams: Float,
    val loggedAt: Long,
    // ---- Agent 4 additions (DB v3) ----
    /** Amount as the user entered it, in [unit]. */
    @ColumnInfo(defaultValue = "0") val quantity: Float = 0f,
    /** ServingUnit name of [quantity]. */
    @ColumnInfo(defaultValue = "'G'") val unit: String = "G",
    // Nutrition snapshot of exactly what was eaten, taken when the entry was saved.
    @ColumnInfo(defaultValue = "0") val caloriesKcal: Float = 0f,
    @ColumnInfo(defaultValue = "0") val proteinG: Float = 0f,
    @ColumnInfo(defaultValue = "0") val carbsG: Float = 0f,
    @ColumnInfo(defaultValue = "0") val fatG: Float = 0f,
    val fiberG: Float? = null
)

@Entity(tableName = "water_entry", indices = [Index("loggedAt")])
data class WaterEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMl: Int,
    val loggedAt: Long
)

/**
 * "BodyMeasurementEntity" of the Agent 5 spec. It already existed from Agent 1, so it is extended instead of duplicated.
 * One row = one measuring session; every circumference is optional (null = "not measured that day").
 * All lengths are stored in centimetres whatever unit the user displays; weight lives in [WeightEntryEntity].
 */
@Entity(tableName = "body_measurement", indices = [Index("measuredAt")])
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val measuredAt: Long,
    /** Legacy Agent 1 column. Weight is now tracked in weight_entry; migration v3->v4 copied existing values there. */
    val weightKg: Float? = null,
    val bodyFatPercent: Float? = null,
    val chestCm: Float? = null,
    val waistCm: Float? = null,
    val hipsCm: Float? = null,
    /** Legacy single-arm value (no side). Shown for both sides when the side columns are empty. */
    val armCm: Float? = null,
    /** Legacy single-thigh value (no side). Shown for both sides when the side columns are empty. */
    val thighCm: Float? = null,
    // ---- Agent 5 additions (DB v4) ----
    val leftArmCm: Float? = null,
    val rightArmCm: Float? = null,
    val leftThighCm: Float? = null,
    val rightThighCm: Float? = null,
    val leftCalfCm: Float? = null,
    val rightCalfCm: Float? = null,
    val neckCm: Float? = null,
    val shouldersCm: Float? = null,
    val note: String? = null
)

/**
 * "ProgressPhotoEntity" of the Agent 5 spec (extended from Agent 1). Photos are copied ONCE into the app's private
 * storage (files/progress_photos). [uri] holds the path RELATIVE to the app files directory ("progress_photos/<name>.jpg"),
 * never an absolute path or a content:// URI, so backups and app updates stay valid.
 */
@Entity(tableName = "progress_photo", indices = [Index("takenAt"), Index("contentHash")])
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val takenAt: Long,
    val note: String? = null,
    // ---- Agent 5 additions (DB v4) ----
    /** SHA-256 (hex) of the stored file; used to refuse saving the same picture twice. */
    val contentHash: String? = null,
    @ColumnInfo(defaultValue = "0") val widthPx: Int = 0,
    @ColumnInfo(defaultValue = "0") val heightPx: Int = 0,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0
)

/** "WeightEntryEntity" of the Agent 5 spec. Always stored in kilograms; lb is only a display unit. */
@Entity(tableName = "weight_entry", indices = [Index("measuredAt")])
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val measuredAt: Long,
    val weightKg: Float,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * "ProgressGoalEntity" of the Agent 5 spec. Values are canonical units: kg (TARGET_WEIGHT, STRENGTH), cm (WAIST),
 * sessions per week (WORKOUT_CONSISTENCY). GENERAL goals have no numbers.
 */
@Entity(
    tableName = "progress_goal",
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("exerciseId"), Index("isCompleted")]
)
data class ProgressGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** TARGET_WEIGHT | WAIST | WORKOUT_CONSISTENCY | STRENGTH | GENERAL */
    val type: String,
    val title: String,
    val startValue: Float? = null,
    val targetValue: Float? = null,
    val exerciseId: Long? = null,
    /** Optional personal deadline (epoch day). It is only a reminder, never a promise. */
    val targetEpochDay: Long? = null,
    val note: String? = null,
    @ColumnInfo(defaultValue = "0") val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * "ProgressMilestoneEntity" of the Agent 5 spec: achievements derived from real data (Nth workout, kg moved towards the
 * target, completed goals). Rows are kept in sync with the data, see ProgressRepository.replaceMilestones.
 */
@Entity(
    tableName = "progress_milestone",
    foreignKeys = [ForeignKey(ProgressGoalEntity::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("milestoneKey", unique = true), Index("goalId"), Index("achievedAt")]
)
data class ProgressMilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stable identity, e.g. "WORKOUT_COUNT:10", "WEIGHT_CHANGE:5", "GOAL_ACHIEVED:12". */
    val milestoneKey: String,
    /** WORKOUT_COUNT | WEIGHT_CHANGE | GOAL_ACHIEVED */
    val type: String,
    val value: Float? = null,
    val achievedAt: Long,
    val goalId: Long? = null
)

/** Optional note the user wrote for one before/after photo pair. */
@Entity(
    tableName = "progress_comparison",
    foreignKeys = [
        ForeignKey(ProgressPhotoEntity::class, ["id"], ["beforePhotoId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ProgressPhotoEntity::class, ["id"], ["afterPhotoId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["beforePhotoId", "afterPhotoId"], unique = true), Index("afterPhotoId")]
)
data class ProgressComparisonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val beforePhotoId: Long,
    val afterPhotoId: Long,
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sleep_entry", indices = [Index("sleepStart")])
data class SleepEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sleepStart: Long,
    val sleepEnd: Long,
    val quality: Int? = null, // 1..5
    // ---- Agent 6 (DB v5) ----
    val note: String? = null
)

@Entity(tableName = "reminder")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // WORKOUT | WATER | MEAL | SLEEP | CUSTOM
    val hour: Int,
    val minute: Int,
    val daysMask: Int = 127, // bit 0 = Monday ... bit 6 = Sunday
    val isEnabled: Boolean = true,
    // ---- Agent 6 (DB v5). type now holds a ReminderKind name (legacy values are read leniently). ----
    /** 0 = once a day at hour:minute. N > 0 = every N hours from hour:minute until [endHour] (water reminders). */
    @ColumnInfo(defaultValue = "0") val intervalHours: Int = 0,
    @ColumnInfo(defaultValue = "21") val endHour: Int = 21
)

/** Single row (id = 1): the user's calorie + macro targets and the inputs they were calculated from. */
@Entity(tableName = "nutrition_target")
data class NutritionTargetEntity(
    @PrimaryKey val id: Long = 1,
    val goal: String, // NutritionGoal name
    val activityLevel: String, // ActivityLevel name
    val gender: String? = null,
    val ageYears: Int,
    val heightCm: Float,
    val weightKg: Float,
    val bmrKcal: Int,
    val maintenanceKcal: Int,
    val caloriesTarget: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val caloriesCustom: Boolean = false,
    val updatedAt: Long
)
