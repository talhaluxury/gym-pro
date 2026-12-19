package com.gympro.app.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 -> v2 (Agent 3, workout system).
 *
 * Existing tables are extended with ALTER TABLE ... ADD COLUMN; the SQL below must stay identical to what Room
 * generates from the entities (column types, NOT NULL, DEFAULT literals, index names), otherwise Room's schema
 * validation fails on open. Existing user data is never dropped.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // exercise
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `slug` TEXT")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `nameUr` TEXT")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `secondaryMuscles` TEXT")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `formGuidance` TEXT")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `commonMistakes` TEXT")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `recommendedSets` INTEGER NOT NULL DEFAULT 3")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `recommendedReps` TEXT NOT NULL DEFAULT '8-12'")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `restSeconds` INTEGER NOT NULL DEFAULT 90")
        db.execSQL("ALTER TABLE `exercise` ADD COLUMN `trackingType` TEXT NOT NULL DEFAULT 'WEIGHT_REPS'")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exercise_slug` ON `exercise` (`slug`)")

        // workout_plan
        db.execSQL("ALTER TABLE `workout_plan` ADD COLUMN `slug` TEXT")
        db.execSQL("ALTER TABLE `workout_plan` ADD COLUMN `goal` TEXT")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_plan_slug` ON `workout_plan` (`slug`)")

        // plan_exercise
        db.execSQL("ALTER TABLE `plan_exercise` ADD COLUMN `targetWeightKg` REAL")
        db.execSQL("ALTER TABLE `plan_exercise` ADD COLUMN `restSeconds` INTEGER NOT NULL DEFAULT 90")

        // workout_session
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `name` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'COMPLETED'")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `dayIndex` INTEGER")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `scheduledId` INTEGER")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `currentExerciseOrder` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `pausedAt` INTEGER")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `pausedTotalMs` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `restDurationSec` INTEGER NOT NULL DEFAULT 90")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `restEndsAt` INTEGER")
        db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `restRemainingMs` INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_session_status` ON `workout_session` (`status`)")

        // workout_set
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `exerciseOrder` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `targetReps` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `targetWeightKg` REAL")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `isCompleted` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `isSkipped` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `restSeconds` INTEGER NOT NULL DEFAULT 90")
        db.execSQL("ALTER TABLE `workout_set` ADD COLUMN `completedAt` INTEGER")

        // new tables
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_day` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`planId` INTEGER NOT NULL, `dayIndex` INTEGER NOT NULL, `name` TEXT NOT NULL, `isRest` INTEGER NOT NULL, " +
                "FOREIGN KEY(`planId`) REFERENCES `workout_plan`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_day_planId_dayIndex` ON `workout_day` (`planId`, `dayIndex`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sessionId` INTEGER NOT NULL, `name` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, " +
                "`durationSec` INTEGER NOT NULL, `exercisesCompleted` INTEGER NOT NULL, `totalSets` INTEGER NOT NULL, " +
                "`totalReps` INTEGER NOT NULL, `totalVolumeKg` REAL NOT NULL, " +
                "FOREIGN KEY(`sessionId`) REFERENCES `workout_session`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_history_sessionId` ON `workout_history` (`sessionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_history_startedAt` ON `workout_history` (`startedAt`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `scheduled_workout` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`epochDay` INTEGER NOT NULL, `planId` INTEGER NOT NULL, `dayIndex` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                "`source` TEXT NOT NULL, `sessionId` INTEGER, " +
                "FOREIGN KEY(`planId`) REFERENCES `workout_plan`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_workout_epochDay` ON `scheduled_workout` (`epochDay`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_workout_planId` ON `scheduled_workout` (`planId`)")
    }
}

/**
 * v2 -> v3 (Agent 4, nutrition system).
 *
 * food_item and meal_entry are extended with ALTER TABLE ... ADD COLUMN (the Agent 1 tables are reused, never
 * recreated, so any existing rows survive) and one new table is added. As in MIGRATION_1_2, the SQL must stay
 * identical to what Room generates from the entities (types, NOT NULL, DEFAULT literals, index names).
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // food_item
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `slug` TEXT")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `nameUr` TEXT")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'OTHER'")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `fiberPer100g` REAL")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `baseUnit` TEXT NOT NULL DEFAULT 'G'")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `servingUnit` TEXT NOT NULL DEFAULT 'G'")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `servingSize` REAL NOT NULL DEFAULT 100")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `unitBaseAmount` REAL NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'ESTIMATE'")
        db.execSQL("ALTER TABLE `food_item` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
        // Foods that already existed were typed in by the user (there was no seed before v3).
        db.execSQL("UPDATE `food_item` SET `source` = 'USER', `category` = 'CUSTOM' WHERE `isCustom` = 1")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_food_item_slug` ON `food_item` (`slug`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_item_category` ON `food_item` (`category`)")

        // meal_entry
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `quantity` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `unit` TEXT NOT NULL DEFAULT 'G'")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `caloriesKcal` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `proteinG` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `carbsG` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `fatG` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `meal_entry` ADD COLUMN `fiberG` REAL")
        // Back-fill entries written by Agent 1 code: amount stays in the old column, nutrition is derived from the food.
        db.execSQL("UPDATE `meal_entry` SET `quantity` = `quantityGrams`")
        db.execSQL(
            "UPDATE `meal_entry` SET " +
                "`caloriesKcal` = (SELECT f.`caloriesPer100g` FROM `food_item` f WHERE f.`id` = `meal_entry`.`foodItemId`) * `quantityGrams` / 100.0, " +
                "`proteinG` = (SELECT f.`proteinPer100g` FROM `food_item` f WHERE f.`id` = `meal_entry`.`foodItemId`) * `quantityGrams` / 100.0, " +
                "`carbsG` = (SELECT f.`carbsPer100g` FROM `food_item` f WHERE f.`id` = `meal_entry`.`foodItemId`) * `quantityGrams` / 100.0, " +
                "`fatG` = (SELECT f.`fatPer100g` FROM `food_item` f WHERE f.`id` = `meal_entry`.`foodItemId`) * `quantityGrams` / 100.0"
        )

        // new table
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `nutrition_target` (`id` INTEGER NOT NULL, `goal` TEXT NOT NULL, " +
                "`activityLevel` TEXT NOT NULL, `gender` TEXT, `ageYears` INTEGER NOT NULL, `heightCm` REAL NOT NULL, " +
                "`weightKg` REAL NOT NULL, `bmrKcal` INTEGER NOT NULL, `maintenanceKcal` INTEGER NOT NULL, " +
                "`caloriesTarget` INTEGER NOT NULL, `proteinG` INTEGER NOT NULL, `carbsG` INTEGER NOT NULL, " +
                "`fatG` INTEGER NOT NULL, `fiberG` INTEGER NOT NULL, `caloriesCustom` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/**
 * v3 -> v4 (Agent 5, progress system).
 *
 * body_measurement and progress_photo (Agent 1 tables) are extended with ADD COLUMN, never recreated, so existing rows
 * survive. Weights that Agent 1's body_measurement.weightKg held are moved into the new weight_entry table (single source of
 * truth). As in the earlier migrations the SQL must stay identical to what Room generates from the entities.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // body_measurement
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `leftArmCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `rightArmCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `leftThighCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `rightThighCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `leftCalfCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `rightCalfCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `neckCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `shouldersCm` REAL")
        db.execSQL("ALTER TABLE `body_measurement` ADD COLUMN `note` TEXT")

        // progress_photo
        db.execSQL("ALTER TABLE `progress_photo` ADD COLUMN `contentHash` TEXT")
        db.execSQL("ALTER TABLE `progress_photo` ADD COLUMN `widthPx` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `progress_photo` ADD COLUMN `heightPx` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `progress_photo` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE `progress_photo` SET `createdAt` = `takenAt`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_photo_contentHash` ON `progress_photo` (`contentHash`)")

        // weight_entry (new) + move legacy weights into it
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `weight_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measuredAt` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_weight_entry_measuredAt` ON `weight_entry` (`measuredAt`)")
        db.execSQL(
            "INSERT INTO `weight_entry` (`measuredAt`, `weightKg`, `note`, `createdAt`) " +
                "SELECT `measuredAt`, `weightKg`, NULL, `measuredAt` FROM `body_measurement` WHERE `weightKg` IS NOT NULL AND `weightKg` > 0"
        )
        db.execSQL("UPDATE `body_measurement` SET `weightKg` = NULL")

        // progress_goal (new)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `progress_goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, `title` TEXT NOT NULL, `startValue` REAL, `targetValue` REAL, `exerciseId` INTEGER, " +
                "`targetEpochDay` INTEGER, `note` TEXT, `isCompleted` INTEGER NOT NULL DEFAULT 0, `completedAt` INTEGER, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercise`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_goal_exerciseId` ON `progress_goal` (`exerciseId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_goal_isCompleted` ON `progress_goal` (`isCompleted`)")

        // progress_milestone (new)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `progress_milestone` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`milestoneKey` TEXT NOT NULL, `type` TEXT NOT NULL, `value` REAL, `achievedAt` INTEGER NOT NULL, `goalId` INTEGER, " +
                "FOREIGN KEY(`goalId`) REFERENCES `progress_goal`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_progress_milestone_milestoneKey` ON `progress_milestone` (`milestoneKey`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_milestone_goalId` ON `progress_milestone` (`goalId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_milestone_achievedAt` ON `progress_milestone` (`achievedAt`)")

        // progress_comparison (new)
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `progress_comparison` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`beforePhotoId` INTEGER NOT NULL, `afterPhotoId` INTEGER NOT NULL, `note` TEXT, `updatedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`beforePhotoId`) REFERENCES `progress_photo`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`afterPhotoId`) REFERENCES `progress_photo`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_progress_comparison_beforePhotoId_afterPhotoId` " +
                "ON `progress_comparison` (`beforePhotoId`, `afterPhotoId`)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_comparison_afterPhotoId` ON `progress_comparison` (`afterPhotoId`)")
    }
}

/**
 * v4 -> v5 (Agent 6, media / calendar / reminders / sleep / recovery).
 *
 * sleep_entry (note), reminder (interval, end hour) and scheduled_workout (reminder time, note) are the Agent 1 / 3 tables and are
 * extended with ADD COLUMN, never recreated. Six new tables are added. The SQL must stay identical to what Room generates from the
 * entities (types, NOT NULL, DEFAULT literals, index names, foreign keys).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sleep_entry` ADD COLUMN `note` TEXT")
        db.execSQL("ALTER TABLE `reminder` ADD COLUMN `intervalHours` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `reminder` ADD COLUMN `endHour` INTEGER NOT NULL DEFAULT 21")
        db.execSQL("ALTER TABLE `scheduled_workout` ADD COLUMN `reminderMinutes` INTEGER")
        db.execSQL("ALTER TABLE `scheduled_workout` ADD COLUMN `note` TEXT")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_media` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`mediaKey` TEXT NOT NULL, `exerciseId` INTEGER NOT NULL, `title` TEXT, `videoUrl` TEXT NOT NULL, " +
                "`thumbnailUrl` TEXT, `durationMs` INTEGER, `sourceType` TEXT NOT NULL, `attribution` TEXT, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercise`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_media_exerciseId` ON `exercise_media` (`exerciseId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exercise_media_mediaKey` ON `exercise_media` (`mediaKey`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `downloaded_media` (`mediaId` INTEGER NOT NULL, `state` TEXT NOT NULL, " +
                "`bytesDownloaded` INTEGER NOT NULL, `totalBytes` INTEGER NOT NULL, `percent` REAL NOT NULL, " +
                "`qualityHeight` INTEGER, `failureReason` TEXT, `updatedAt` INTEGER NOT NULL, `completedAt` INTEGER, " +
                "PRIMARY KEY(`mediaId`), " +
                "FOREIGN KEY(`mediaId`) REFERENCES `exercise_media`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `favorite_media` (`mediaId` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`mediaId`), " +
                "FOREIGN KEY(`mediaId`) REFERENCES `exercise_media`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `media_watch` (`mediaId` INTEGER NOT NULL, `lastWatchedAt` INTEGER NOT NULL, " +
                "`positionMs` INTEGER NOT NULL, PRIMARY KEY(`mediaId`), " +
                "FOREIGN KEY(`mediaId`) REFERENCES `exercise_media`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `rest_day` (`epochDay` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`epochDay`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recovery_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`soreness` INTEGER NOT NULL, `energy` INTEGER NOT NULL, `recovery` INTEGER NOT NULL, `note` TEXT, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_recovery_entry_epochDay` ON `recovery_entry` (`epochDay`)")
    }
}
