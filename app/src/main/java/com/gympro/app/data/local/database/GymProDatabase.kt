package com.gympro.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.gympro.app.data.local.dao.*
import com.gympro.app.data.local.entity.*

@Database(
    entities = [
        UserProfileEntity::class, FitnessGoalEntity::class, ExerciseEntity::class,
        WorkoutPlanEntity::class, PlanExerciseEntity::class, WorkoutSessionEntity::class,
        WorkoutSetEntity::class, FoodItemEntity::class, MealEntryEntity::class,
        WaterEntryEntity::class, BodyMeasurementEntity::class, ProgressPhotoEntity::class,
        SleepEntryEntity::class, ReminderEntity::class,
        // Agent 3 (DB v2)
        WorkoutDayEntity::class, WorkoutHistoryEntity::class, ScheduledWorkoutEntity::class,
        // Agent 4 (DB v3)
        NutritionTargetEntity::class,
        // Agent 5 (DB v4)
        WeightEntryEntity::class, ProgressGoalEntity::class, ProgressMilestoneEntity::class, ProgressComparisonEntity::class,
        // Agent 6 (DB v5)
        ExerciseMediaEntity::class, DownloadedMediaEntity::class, FavoriteMediaEntity::class, MediaWatchEntity::class,
        RestDayEntity::class, RecoveryEntryEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class GymProDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun fitnessGoalDao(): FitnessGoalDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutPlanDao(): WorkoutPlanDao
    abstract fun planExerciseDao(): PlanExerciseDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun workoutSetDao(): WorkoutSetDao
    abstract fun foodItemDao(): FoodItemDao
    abstract fun mealEntryDao(): MealEntryDao
    abstract fun waterEntryDao(): WaterEntryDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao
    abstract fun progressPhotoDao(): ProgressPhotoDao
    abstract fun sleepEntryDao(): SleepEntryDao
    abstract fun reminderDao(): ReminderDao
    abstract fun workoutDayDao(): WorkoutDayDao
    abstract fun workoutHistoryDao(): WorkoutHistoryDao
    abstract fun scheduledWorkoutDao(): ScheduledWorkoutDao
    abstract fun nutritionTargetDao(): NutritionTargetDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun progressGoalDao(): ProgressGoalDao
    abstract fun progressMilestoneDao(): ProgressMilestoneDao
    abstract fun progressComparisonDao(): ProgressComparisonDao
    abstract fun exerciseMediaDao(): ExerciseMediaDao
    abstract fun downloadedMediaDao(): DownloadedMediaDao
    abstract fun favoriteMediaDao(): FavoriteMediaDao
    abstract fun mediaWatchDao(): MediaWatchDao
    abstract fun restDayDao(): RestDayDao
    abstract fun recoveryEntryDao(): RecoveryEntryDao

    companion object { const val NAME = "gympro.db" }
}
