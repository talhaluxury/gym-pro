package com.gympro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gympro.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

interface BaseDao<T> {
    @Insert suspend fun insert(item: T): Long
    @Update suspend fun update(item: T)
    @Delete suspend fun delete(item: T)
}

@Dao
interface UserProfileDao : BaseDao<UserProfileEntity> {
    @Query("SELECT * FROM user_profile ORDER BY id LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>
    @Query("SELECT * FROM user_profile WHERE id = :id") suspend fun getById(id: Long): UserProfileEntity?
}

@Dao
interface FitnessGoalDao : BaseDao<FitnessGoalEntity> {
    @Query("SELECT * FROM fitness_goal WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long): Flow<List<FitnessGoalEntity>>
    @Query("SELECT * FROM fitness_goal WHERE userId = :userId AND isActive = 1")
    fun observeActive(userId: Long): Flow<List<FitnessGoalEntity>>
}

@Dao
interface ExerciseDao : BaseDao<ExerciseEntity> {
    @Query("SELECT * FROM exercise ORDER BY name") fun observeAll(): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM exercise WHERE muscleGroup = :group ORDER BY name")
    fun observeByMuscleGroup(group: String): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM exercise WHERE name LIKE '%' || :query || '%' ORDER BY name")
    fun search(query: String): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM exercise WHERE id = :id") suspend fun getById(id: Long): ExerciseEntity?

    // ---- Agent 3 ----
    @Query(
        "SELECT * FROM exercise WHERE (:group IS NULL OR muscleGroup = :group) AND " +
            "(name LIKE '%' || :query || '%' OR IFNULL(nameUr, '') LIKE '%' || :query || '%') ORDER BY name"
    )
    fun observeFiltered(group: String?, query: String): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM exercise WHERE id = :id") fun observeById(id: Long): Flow<ExerciseEntity?>
    @Query("SELECT * FROM exercise") suspend fun getAll(): List<ExerciseEntity>
    @Query("SELECT * FROM exercise WHERE slug = :slug LIMIT 1") suspend fun getBySlug(slug: String): ExerciseEntity?
    @Query("SELECT * FROM exercise WHERE id IN (:ids)") suspend fun getByIds(ids: List<Long>): List<ExerciseEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(items: List<ExerciseEntity>): List<Long>
}

@Dao
interface WorkoutPlanDao : BaseDao<WorkoutPlanEntity> {
    @Query("SELECT * FROM workout_plan ORDER BY createdAt DESC") fun observeAll(): Flow<List<WorkoutPlanEntity>>
    @Query("SELECT * FROM workout_plan WHERE id = :id") suspend fun getById(id: Long): WorkoutPlanEntity?

    // ---- Agent 3 ----
    @Query("SELECT * FROM workout_plan WHERE id = :id") fun observeById(id: Long): Flow<WorkoutPlanEntity?>
    @Query("SELECT slug FROM workout_plan WHERE slug IS NOT NULL") suspend fun allSlugs(): List<String>
    @Query("DELETE FROM workout_plan WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface WorkoutDayDao : BaseDao<WorkoutDayEntity> {
    @Query("SELECT * FROM workout_day WHERE planId = :planId ORDER BY dayIndex")
    fun observeForPlan(planId: Long): Flow<List<WorkoutDayEntity>>
    @Query("SELECT * FROM workout_day WHERE planId = :planId ORDER BY dayIndex")
    suspend fun getForPlan(planId: Long): List<WorkoutDayEntity>
    @Query("SELECT * FROM workout_day") fun observeAll(): Flow<List<WorkoutDayEntity>>
    @Query("DELETE FROM workout_day WHERE planId = :planId") suspend fun deleteForPlan(planId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<WorkoutDayEntity>)
}

@Dao
interface PlanExerciseDao : BaseDao<PlanExerciseEntity> {
    @Query("SELECT * FROM plan_exercise WHERE planId = :planId ORDER BY dayIndex, orderIndex")
    fun observeForPlan(planId: Long): Flow<List<PlanExerciseEntity>>

    // ---- Agent 3 ----
    @Query("SELECT * FROM plan_exercise WHERE planId = :planId ORDER BY dayIndex, orderIndex")
    suspend fun getForPlan(planId: Long): List<PlanExerciseEntity>
    @Query("SELECT * FROM plan_exercise") fun observeAll(): Flow<List<PlanExerciseEntity>>
    @Query("DELETE FROM plan_exercise WHERE planId = :planId") suspend fun deleteForPlan(planId: Long)
    @Insert suspend fun insertAll(items: List<PlanExerciseEntity>)
}

@Dao
interface WorkoutSessionDao : BaseDao<WorkoutSessionEntity> {
    @Query("SELECT * FROM workout_session ORDER BY startedAt DESC") fun observeAll(): Flow<List<WorkoutSessionEntity>>
    @Query("SELECT * FROM workout_session WHERE startedAt BETWEEN :from AND :to ORDER BY startedAt")
    fun observeBetween(from: Long, to: Long): Flow<List<WorkoutSessionEntity>>
    @Query("SELECT * FROM workout_session WHERE id = :id") suspend fun getById(id: Long): WorkoutSessionEntity?

    // ---- Agent 3 ----
    @Query("SELECT * FROM workout_session WHERE status IN ('IN_PROGRESS', 'PAUSED') ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<WorkoutSessionEntity?>
    @Query("SELECT * FROM workout_session WHERE status IN ('IN_PROGRESS', 'PAUSED') ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): WorkoutSessionEntity?
    @Query("SELECT * FROM workout_session WHERE id = :id") fun observeById(id: Long): Flow<WorkoutSessionEntity?>
}

@Dao
interface WorkoutSetDao : BaseDao<WorkoutSetEntity> {
    @Query("SELECT * FROM workout_set WHERE sessionId = :sessionId ORDER BY setNumber")
    fun observeForSession(sessionId: Long): Flow<List<WorkoutSetEntity>>
    @Query("SELECT * FROM workout_set WHERE exerciseId = :exerciseId ORDER BY id DESC")
    fun observeForExercise(exerciseId: Long): Flow<List<WorkoutSetEntity>>

    // ---- Agent 3 ----
    @Query("SELECT * FROM workout_set WHERE sessionId = :sessionId ORDER BY exerciseOrder, setNumber")
    fun observeOrderedForSession(sessionId: Long): Flow<List<WorkoutSetEntity>>
    @Query("SELECT * FROM workout_set WHERE sessionId = :sessionId ORDER BY exerciseOrder, setNumber")
    suspend fun getOrderedForSession(sessionId: Long): List<WorkoutSetEntity>
    @Query("SELECT * FROM workout_set WHERE id = :id") suspend fun getById(id: Long): WorkoutSetEntity?
    @Insert suspend fun insertAll(items: List<WorkoutSetEntity>)
    @Query("DELETE FROM workout_set WHERE id = :id AND isCompleted = 0") suspend fun deleteIfIncomplete(id: Long): Int
    @Query("DELETE FROM workout_set WHERE sessionId = :sessionId AND isCompleted = 0") suspend fun deleteIncomplete(sessionId: Long)
    /** Coach mode: removes the planned (not yet performed) sets of one exercise slot so another exercise can take its place. */
    @Query("DELETE FROM workout_set WHERE sessionId = :sessionId AND exerciseOrder = :order AND isCompleted = 0")
    suspend fun deleteIncompleteForOrder(sessionId: Long, order: Int)
    @Query("UPDATE workout_set SET isSkipped = :skipped WHERE sessionId = :sessionId AND exerciseOrder = :order AND isCompleted = 0")
    suspend fun setSkipped(sessionId: Long, order: Int, skipped: Boolean)
    @Query("UPDATE workout_set SET reps = :reps, weightKg = :weightKg, durationSec = :durationSec WHERE id = :id AND isCompleted = 0")
    suspend fun saveDraft(id: Long, reps: Int?, weightKg: Float?, durationSec: Int?)

    /** Newest completed sessions (excluding [excludeSessionId]) in which [exerciseId] has completed sets. */
    @Query(
        "SELECT ws.id FROM workout_session ws JOIN workout_set s ON s.sessionId = ws.id " +
            "WHERE s.exerciseId = :exerciseId AND s.isCompleted = 1 AND ws.status = 'COMPLETED' AND ws.id != :excludeSessionId " +
            "GROUP BY ws.id ORDER BY MAX(ws.startedAt) DESC LIMIT :limit"
    )
    suspend fun recentSessionIdsForExercise(exerciseId: Long, excludeSessionId: Long, limit: Int): List<Long>
    @Query("SELECT * FROM workout_set WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND isCompleted = 1 ORDER BY setNumber")
    suspend fun completedForExercise(sessionId: Long, exerciseId: Long): List<WorkoutSetEntity>

    /** Every completed set of every COMPLETED session (cancelled / unfinished sessions are excluded). */
    @Query(
        "SELECT s.*, ws.startedAt AS sessionStartedAt FROM workout_set s JOIN workout_session ws ON ws.id = s.sessionId " +
            "WHERE s.isCompleted = 1 AND ws.status = 'COMPLETED'"
    )
    fun observeAllCompleted(): Flow<List<SetWithDate>>
}

data class SetWithDate(@Embedded val set: WorkoutSetEntity, val sessionStartedAt: Long)

@Dao
interface WorkoutHistoryDao : BaseDao<WorkoutHistoryEntity> {
    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC") fun observeAll(): Flow<List<WorkoutHistoryEntity>>
    @Query("SELECT * FROM workout_history WHERE sessionId = :sessionId") fun observeBySessionId(sessionId: Long): Flow<WorkoutHistoryEntity?>
    @Query("SELECT * FROM workout_history WHERE sessionId = :sessionId") suspend fun getBySessionId(sessionId: Long): WorkoutHistoryEntity?
}

data class ProgramRange(val firstDay: Long?, val lastDay: Long?)

@Dao
interface ScheduledWorkoutDao : BaseDao<ScheduledWorkoutEntity> {
    @Query("SELECT * FROM scheduled_workout WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, id")
    fun observeBetween(from: Long, to: Long): Flow<List<ScheduledWorkoutEntity>>
    @Query("SELECT * FROM scheduled_workout WHERE id = :id") suspend fun getById(id: Long): ScheduledWorkoutEntity?
    @Insert suspend fun insertAll(items: List<ScheduledWorkoutEntity>)
    @Query("UPDATE scheduled_workout SET epochDay = :epochDay WHERE id = :id") suspend fun move(id: Long, epochDay: Long)
    @Query("UPDATE scheduled_workout SET sessionId = :sessionId WHERE id = :id") suspend fun markCompleted(id: Long, sessionId: Long)
    @Query("DELETE FROM scheduled_workout WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("DELETE FROM scheduled_workout WHERE source = 'PROGRAM' AND sessionId IS NULL AND epochDay >= :fromDay")
    suspend fun deleteUpcomingProgramEntries(fromDay: Long)
    @Query("SELECT MIN(epochDay) AS firstDay, MAX(epochDay) AS lastDay FROM scheduled_workout WHERE source = 'PROGRAM'")
    fun observeProgramRange(): Flow<ProgramRange>

    // ---- Agent 6 ----
    @Query("SELECT * FROM scheduled_workout WHERE reminderMinutes IS NOT NULL AND sessionId IS NULL AND epochDay >= :fromDay ORDER BY epochDay")
    suspend fun getRemindable(fromDay: Long): List<ScheduledWorkoutEntity>
    @Query("SELECT COUNT(*) FROM scheduled_workout WHERE epochDay = :epochDay AND planId = :planId AND dayIndex = :dayIndex AND id != :excludeId")
    suspend fun duplicateCount(epochDay: Long, planId: Long, dayIndex: Int, excludeId: Long): Int
    @Query("SELECT COUNT(*) FROM scheduled_workout WHERE epochDay = :epochDay AND sessionId IS NULL")
    suspend fun pendingCountOn(epochDay: Long): Int
    @Query("SELECT COUNT(*) FROM scheduled_workout WHERE epochDay = :epochDay AND sessionId IS NOT NULL")
    suspend fun completedCountOn(epochDay: Long): Int
}

@Dao
interface FoodItemDao : BaseDao<FoodItemEntity> {
    @Query("SELECT * FROM food_item ORDER BY name") fun observeAll(): Flow<List<FoodItemEntity>>
    @Query("SELECT * FROM food_item WHERE name LIKE '%' || :query || '%' ORDER BY name")
    fun search(query: String): Flow<List<FoodItemEntity>>

    // ---- Agent 4 ----
    /**
     * Search by English OR Urdu name, optionally within one category. [query] must already be LIKE-escaped
     * (see NutritionRepositoryImpl.escapeLike); an empty query returns everything. Archived foods are hidden.
     */
    @Query(
        "SELECT * FROM food_item WHERE isArchived = 0 AND (:category IS NULL OR category = :category) AND " +
            "(:query = '' OR name LIKE '%' || :query || '%' ESCAPE '\\' OR IFNULL(nameUr, '') LIKE '%' || :query || '%' ESCAPE '\\') " +
            "ORDER BY isCustom DESC, name COLLATE NOCASE"
    )
    fun observeFiltered(query: String, category: String?): Flow<List<FoodItemEntity>>
    @Query("SELECT * FROM food_item WHERE id = :id") suspend fun getById(id: Long): FoodItemEntity?
    @Query("SELECT * FROM food_item WHERE id = :id") fun observeById(id: Long): Flow<FoodItemEntity?>
    @Query("SELECT slug FROM food_item WHERE slug IS NOT NULL") suspend fun allSlugs(): List<String>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(items: List<FoodItemEntity>): List<Long>
    @Query("SELECT COUNT(*) FROM meal_entry WHERE foodItemId = :foodId") suspend fun entryCountFor(foodId: Long): Int
    @Query("DELETE FROM food_item WHERE id = :id AND isCustom = 1") suspend fun deleteCustomById(id: Long): Int
    @Query("UPDATE food_item SET isArchived = 1 WHERE id = :id AND isCustom = 1") suspend fun archiveCustomById(id: Long): Int
}

/** A meal entry together with the (English / Urdu) name of its food. */
data class MealEntryRow(@Embedded val entry: MealEntryEntity, val foodName: String, val foodNameUr: String?)

@Dao
interface MealEntryDao : BaseDao<MealEntryEntity> {
    @Query("SELECT * FROM meal_entry WHERE loggedAt BETWEEN :from AND :to ORDER BY loggedAt")
    fun observeBetween(from: Long, to: Long): Flow<List<MealEntryEntity>>

    // ---- Agent 4 ----
    @Query(
        "SELECT m.*, f.name AS foodName, f.nameUr AS foodNameUr FROM meal_entry m JOIN food_item f ON f.id = m.foodItemId " +
            "WHERE m.loggedAt BETWEEN :from AND :to ORDER BY m.loggedAt, m.id"
    )
    fun observeRowsBetween(from: Long, to: Long): Flow<List<MealEntryRow>>
    @Query("SELECT * FROM meal_entry WHERE id = :id") suspend fun getById(id: Long): MealEntryEntity?
    @Query("DELETE FROM meal_entry WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface NutritionTargetDao {
    @Query("SELECT * FROM nutrition_target WHERE id = 1") fun observe(): Flow<NutritionTargetEntity?>
    @Query("SELECT * FROM nutrition_target WHERE id = 1") suspend fun get(): NutritionTargetEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(item: NutritionTargetEntity)
}

@Dao
interface WaterEntryDao : BaseDao<WaterEntryEntity> {
    @Query("SELECT * FROM water_entry WHERE loggedAt BETWEEN :from AND :to ORDER BY loggedAt")
    fun observeBetween(from: Long, to: Long): Flow<List<WaterEntryEntity>>
    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entry WHERE loggedAt BETWEEN :from AND :to")
    fun observeTotalBetween(from: Long, to: Long): Flow<Int>

    // ---- Agent 4 ----
    @Query("DELETE FROM water_entry WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface BodyMeasurementDao : BaseDao<BodyMeasurementEntity> {
    @Query("SELECT * FROM body_measurement ORDER BY measuredAt DESC, id DESC") fun observeAll(): Flow<List<BodyMeasurementEntity>>
    @Query("SELECT * FROM body_measurement ORDER BY measuredAt DESC LIMIT 1") fun observeLatest(): Flow<BodyMeasurementEntity?>

    // ---- Agent 5 ----
    @Query("SELECT * FROM body_measurement WHERE id = :id") suspend fun getById(id: Long): BodyMeasurementEntity?
    @Query("DELETE FROM body_measurement WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM body_measurement ORDER BY measuredAt, id") suspend fun getAll(): List<BodyMeasurementEntity>
}

@Dao
interface WeightEntryDao : BaseDao<WeightEntryEntity> {
    @Query("SELECT * FROM weight_entry ORDER BY measuredAt DESC, id DESC") fun observeAll(): Flow<List<WeightEntryEntity>>
    @Query("SELECT * FROM weight_entry WHERE id = :id") suspend fun getById(id: Long): WeightEntryEntity?
    @Query("DELETE FROM weight_entry WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM weight_entry ORDER BY measuredAt DESC, id DESC LIMIT 1") suspend fun getLatest(): WeightEntryEntity?
    @Query("SELECT * FROM weight_entry ORDER BY measuredAt, id") suspend fun getAll(): List<WeightEntryEntity>
}

@Dao
interface ProgressPhotoDao : BaseDao<ProgressPhotoEntity> {
    @Query("SELECT * FROM progress_photo ORDER BY takenAt DESC, id DESC") fun observeAll(): Flow<List<ProgressPhotoEntity>>

    // ---- Agent 5 ----
    @Query("SELECT * FROM progress_photo WHERE id = :id") suspend fun getById(id: Long): ProgressPhotoEntity?
    @Query("SELECT * FROM progress_photo WHERE contentHash = :hash LIMIT 1") suspend fun getByHash(hash: String): ProgressPhotoEntity?
    @Query("DELETE FROM progress_photo WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM progress_photo ORDER BY takenAt, id") suspend fun getAll(): List<ProgressPhotoEntity>
}

@Dao
interface ProgressComparisonDao {
    @Query("SELECT * FROM progress_comparison WHERE beforePhotoId = :before AND afterPhotoId = :after LIMIT 1")
    fun observePair(before: Long, after: Long): Flow<ProgressComparisonEntity?>
    @Query("SELECT * FROM progress_comparison WHERE beforePhotoId = :before AND afterPhotoId = :after LIMIT 1")
    suspend fun getPair(before: Long, after: Long): ProgressComparisonEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(item: ProgressComparisonEntity): Long
    @Query("DELETE FROM progress_comparison WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM progress_comparison ORDER BY id") suspend fun getAll(): List<ProgressComparisonEntity>
}

@Dao
interface ProgressGoalDao : BaseDao<ProgressGoalEntity> {
    @Query("SELECT * FROM progress_goal ORDER BY isCompleted, createdAt DESC, id DESC") fun observeAll(): Flow<List<ProgressGoalEntity>>
    @Query("SELECT * FROM progress_goal WHERE id = :id") suspend fun getById(id: Long): ProgressGoalEntity?
    @Query("DELETE FROM progress_goal WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM progress_goal WHERE type = :type AND isCompleted = 0 ORDER BY id DESC LIMIT 1")
    suspend fun getActiveOfType(type: String): ProgressGoalEntity?
    @Query("SELECT * FROM progress_goal ORDER BY id") suspend fun getAll(): List<ProgressGoalEntity>
}

@Dao
interface ProgressMilestoneDao : BaseDao<ProgressMilestoneEntity> {
    @Query("SELECT * FROM progress_milestone ORDER BY achievedAt DESC, id DESC") fun observeAll(): Flow<List<ProgressMilestoneEntity>>
    @Query("SELECT * FROM progress_milestone") suspend fun getAll(): List<ProgressMilestoneEntity>
    @Query("DELETE FROM progress_milestone WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface SleepEntryDao : BaseDao<SleepEntryEntity> {
    @Query("SELECT * FROM sleep_entry ORDER BY sleepStart DESC") fun observeAll(): Flow<List<SleepEntryEntity>>

    // ---- Agent 6 ----
    @Query("SELECT * FROM sleep_entry WHERE id = :id") suspend fun getById(id: Long): SleepEntryEntity?
    @Query("SELECT COUNT(*) FROM sleep_entry WHERE id != :excludeId AND sleepStart < :end AND sleepEnd > :start")
    suspend fun overlapCount(start: Long, end: Long, excludeId: Long): Int
    @Query("DELETE FROM sleep_entry WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface ReminderDao : BaseDao<ReminderEntity> {
    @Query("SELECT * FROM reminder ORDER BY hour, minute") fun observeAll(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminder WHERE isEnabled = 1 ORDER BY hour, minute") fun observeEnabled(): Flow<List<ReminderEntity>>

    // ---- Agent 6 ----
    @Query("SELECT * FROM reminder WHERE id = :id") suspend fun getById(id: Long): ReminderEntity?
    @Query("SELECT * FROM reminder ORDER BY hour, minute") suspend fun getAll(): List<ReminderEntity>
    @Query("DELETE FROM reminder WHERE id = :id") suspend fun deleteById(id: Long)
}
