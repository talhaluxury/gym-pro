package com.gympro.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.gympro.app.data.backup.BackupManager
import com.gympro.app.data.local.dao.*
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.database.MIGRATION_1_2
import com.gympro.app.data.local.database.MIGRATION_2_3
import com.gympro.app.data.local.database.MIGRATION_3_4
import com.gympro.app.data.local.database.MIGRATION_4_5
import com.gympro.app.data.repository.ProgressRepositoryImpl
import com.gympro.app.domain.repository.ProgressRepository
import com.gympro.app.data.repository.NutritionRepositoryImpl
import com.gympro.app.domain.repository.NutritionRepository
import com.gympro.app.data.repository.WorkoutRepositoryImpl
import com.gympro.app.domain.repository.WorkoutRepository
import com.gympro.app.data.repository.FitnessPreferencesRepositoryImpl
import com.gympro.app.data.repository.SettingsRepositoryImpl
import com.gympro.app.data.repository.UserProfileRepositoryImpl
import com.gympro.app.domain.repository.FitnessPreferencesRepository
import com.gympro.app.domain.repository.SettingsRepository
import com.gympro.app.domain.repository.UserProfileRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext ctx: Context): GymProDatabase {
        // A restore chosen in Settings -> Backup is swapped in here, before Room opens the file.
        BackupManager.applyPendingRestore(ctx)
        return Room.databaseBuilder(ctx, GymProDatabase::class.java, GymProDatabase.NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5) // never fall back to destructive migration: user workouts live here
            .build()
    }

    @Provides fun userProfileDao(db: GymProDatabase): UserProfileDao = db.userProfileDao()
    @Provides fun fitnessGoalDao(db: GymProDatabase): FitnessGoalDao = db.fitnessGoalDao()
    @Provides fun exerciseDao(db: GymProDatabase): ExerciseDao = db.exerciseDao()
    @Provides fun workoutPlanDao(db: GymProDatabase): WorkoutPlanDao = db.workoutPlanDao()
    @Provides fun planExerciseDao(db: GymProDatabase): PlanExerciseDao = db.planExerciseDao()
    @Provides fun workoutSessionDao(db: GymProDatabase): WorkoutSessionDao = db.workoutSessionDao()
    @Provides fun workoutSetDao(db: GymProDatabase): WorkoutSetDao = db.workoutSetDao()
    @Provides fun foodItemDao(db: GymProDatabase): FoodItemDao = db.foodItemDao()
    @Provides fun mealEntryDao(db: GymProDatabase): MealEntryDao = db.mealEntryDao()
    @Provides fun waterEntryDao(db: GymProDatabase): WaterEntryDao = db.waterEntryDao()
    @Provides fun bodyMeasurementDao(db: GymProDatabase): BodyMeasurementDao = db.bodyMeasurementDao()
    @Provides fun progressPhotoDao(db: GymProDatabase): ProgressPhotoDao = db.progressPhotoDao()
    @Provides fun sleepEntryDao(db: GymProDatabase): SleepEntryDao = db.sleepEntryDao()
    @Provides fun reminderDao(db: GymProDatabase): ReminderDao = db.reminderDao()
    @Provides fun workoutDayDao(db: GymProDatabase): WorkoutDayDao = db.workoutDayDao()
    @Provides fun workoutHistoryDao(db: GymProDatabase): WorkoutHistoryDao = db.workoutHistoryDao()
    @Provides fun scheduledWorkoutDao(db: GymProDatabase): ScheduledWorkoutDao = db.scheduledWorkoutDao()
    @Provides fun nutritionTargetDao(db: GymProDatabase): NutritionTargetDao = db.nutritionTargetDao()
    @Provides fun weightEntryDao(db: GymProDatabase): WeightEntryDao = db.weightEntryDao()
    @Provides fun progressGoalDao(db: GymProDatabase): ProgressGoalDao = db.progressGoalDao()
    @Provides fun progressMilestoneDao(db: GymProDatabase): ProgressMilestoneDao = db.progressMilestoneDao()
    @Provides fun progressComparisonDao(db: GymProDatabase): ProgressComparisonDao = db.progressComparisonDao()
    @Provides fun exerciseMediaDao(db: GymProDatabase): ExerciseMediaDao = db.exerciseMediaDao()
    @Provides fun downloadedMediaDao(db: GymProDatabase): DownloadedMediaDao = db.downloadedMediaDao()
    @Provides fun favoriteMediaDao(db: GymProDatabase): FavoriteMediaDao = db.favoriteMediaDao()
    @Provides fun mediaWatchDao(db: GymProDatabase): MediaWatchDao = db.mediaWatchDao()
    @Provides fun restDayDao(db: GymProDatabase): RestDayDao = db.restDayDao()
    @Provides fun recoveryEntryDao(db: GymProDatabase): RecoveryEntryDao = db.recoveryEntryDao()
}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides @Singleton
    fun preferences(@ApplicationContext ctx: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { ctx.preferencesDataStoreFile("settings") }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun userProfileRepo(impl: UserProfileRepositoryImpl): UserProfileRepository
    @Binds abstract fun settingsRepo(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds abstract fun fitnessPrefsRepo(impl: FitnessPreferencesRepositoryImpl): FitnessPreferencesRepository
    @Binds abstract fun workoutRepo(impl: WorkoutRepositoryImpl): WorkoutRepository
    @Binds abstract fun nutritionRepo(impl: NutritionRepositoryImpl): NutritionRepository
    @Binds abstract fun progressRepo(impl: ProgressRepositoryImpl): ProgressRepository
    @Binds abstract fun mediaRepo(impl: com.gympro.app.data.repository.MediaRepositoryImpl): com.gympro.app.domain.repository.MediaRepository
    @Binds abstract fun reminderRepo(impl: com.gympro.app.data.repository.ReminderRepositoryImpl): com.gympro.app.domain.repository.ReminderRepository
    @Binds abstract fun recoveryRepo(impl: com.gympro.app.data.repository.RecoveryRepositoryImpl): com.gympro.app.domain.repository.RecoveryRepository
    @Binds abstract fun calendarRepo(impl: com.gympro.app.data.repository.CalendarRepositoryImpl): com.gympro.app.domain.repository.CalendarRepository
}
