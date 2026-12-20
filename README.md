# Gym Pro — Foundation

Free, offline-first fitness app. Kotlin, Compose, Material 3, MVVM, Room, DataStore, Hilt. Package `com.gympro.app`, minSdk 26.

## Layout
- `data/local/{entity,dao,database,datastore}` — Room (14 tables) + DataStore
- `data/repository` — repository impls + mappers
- `domain/{model,repository,usecase}` — pure Kotlin contracts
- `presentation/{navigation,screens,components,theme}`
- `di/` Hilt modules, `utils/` LanguageManager

## Extending
1. Add entity in `Entities.kt` (bump DB version + add a Migration; do not use destructive fallback).
2. Add DAO in `Daos.kt`, expose it in `GymProDatabase` + `DatabaseModule`.
3. Add domain model, repository interface, `@Binds` in `RepositoryModule`.
4. Replace a `PlaceholderScreen` in `GymProNavigation.kt` with a real screen.
5. Add strings to BOTH `values/strings.xml` and `values-ur/strings.xml`.

## Build
No Gradle wrapper is included. Either run `gradle wrapper --gradle-version 8.7` once, or just push — `.github/workflows/android.yml` builds with Gradle 8.7 and uploads the debug APK.


## Agent 3 — Workout system

Everything is offline (Room); no accounts or paid APIs.

- **Library**: 51 exercises across Chest, Back, Shoulders, Biceps, Triceps, Forearms, Legs, Abs, Cardio, Full Body (English + Urdu names, secondary muscles, equipment, difficulty, instructions, form cues, common mistakes, sets/reps/rest). Seeded idempotently by `data/seed/WorkoutSeeder` on app start (keyed by `slug`).
- **Programs**: 9 built-in weekly programs (`data/seed/ProgramSeed.kt`) covering all goals and levels. Built-in programs are read-only; Edit makes your own copy. Rest days are explicit.
- **Custom workouts**: `WorkoutBuilderScreen` (name, add/remove/reorder exercises, sets, reps, weight, rest; edit; duplicate; delete).
- **Active session**: `ActiveWorkoutViewModel/Screen`. All state (sets, drafts, pause, rest timer) lives in Room, so it survives app restarts. Only `COMPLETED` sessions count in history, records and calendar.
- **Rest timer**: 30/60/90/120/custom, start/pause/resume/reset, auto-start option, vibration + beep while the screen is open (screen stays awake during a workout).
- **Records / overload**: `domain/logic/WorkoutLogic.kt` (pure, unit tested). Suggestions need two consecutive sessions hitting every target at the same weight and are never applied automatically.
- **Calendar**: month grid with scheduled / completed / missed / rest days, rescheduling, weekly consistency. Home shows real weekly numbers.
- **Database v2**: `MIGRATION_1_2` in `data/local/database/Migrations.kt` (no destructive fallback). Keep its SQL identical to the entities.

Tests: `app/src/test` (logic + seed integrity), `app/src/androidTest/.../WorkoutRepositoryTest.kt` (in-memory Room: sessions, restart, timer, history, records, scheduling).

## Agent 4 — Diet & nutrition system

Everything is offline (Room + DataStore); no accounts, paid APIs or AI.

- **Food database**: 50 built-in foods with English + Urdu names (`data/seed/FoodSeed.kt`), seeded idempotently by `FoodSeeder` (keyed by `slug`). All values are rounded APPROXIMATIONS per 100 g / 100 ml and are marked "≈ Approx." in the UI; nothing is laboratory verified. Each food has calories, protein, carbs, fat, fibre (nullable = no data), a household serving (piece, cup, bowl, ...) and its size in g/ml.
- **Search**: English or Urdu, case-insensitive, LIKE wildcards escaped, category filter, "My foods" filter.
- **Quantity maths**: `Food.nutrientsFor(quantity, unit)` (per-100 scaled by base amount; household units use the food's own size).
- **Meals**: Breakfast / Lunch / Dinner / Snack. Entries store a nutrition snapshot, so editing a custom food never rewrites history. Edit, delete, per-meal and daily totals, previous/next day.
- **Custom foods**: same `food_item` table (`isCustom = true`, `source = USER`); deleting a food used by logged meals archives it instead.
- **Targets**: `domain/logic/NutritionCalculator.kt` — Mifflin-St Jeor BMR × activity factor; fat loss −15% (max −500 kcal), muscle gain +10% (max +300 kcal); safe floor 1,200 / 1,500 kcal (women / men), warnings for low or extreme targets; macros are goal-based starting suggestions that add up to the calorie target; everything is editable and always labelled an estimate.
- **Water**: quick add 100/250/500 ml, custom amount, remove entries, goal (DataStore), 7-day history. A new calendar day starts at 0 automatically (day ranges, no deletion).
- **Reports**: 7- and 30-day calorie/protein charts with target line, averages over logged days, daily totals.
- **Workout integration**: the dashboard lists today's completed/planned workouts (Agent 3 data). Exercise calories are never estimated or added to the food budget.
- **Database v3**: `MIGRATION_2_3` (extends `food_item`, `meal_entry`; new `nutrition_target`). The SQL was checked against a v2-shaped SQLite database; keep it identical to the entities.

Tests: `app/src/test/.../NutritionTests.kt` (seed integrity, quantity maths, calorie/macro calculators, reports, dates, input parsing) and `app/src/androidTest/.../NutritionRepositoryTest.kt` (in-memory Room).

## Progress & body transformation (Agent 5)

- Weight, body measurements, private progress photos, before/after comparison, charts, timeline, BMI, goals and a PDF report.
- Everything is stored locally (Room, DB version 4, `MIGRATION_3_4`). Weight is stored in kg and lengths in cm; kg/lb and cm/in are display-only.
- Photos live in `filesDir/progress_photos`, are never uploaded and are excluded from Android Auto Backup (`backup_rules.xml`, `data_extraction_rules.xml`).
- PDF reports are generated with the framework `PdfDocument`; photos are included only when the user ticks them.
- `ProgressBackupManifest` prepares a versioned JSON description of the data for a future backup/restore feature. No cloud backup exists.

## Agent 6 — Media, video, calendar, reminders, sleep & recovery

* **Videos** (`data/media`, `presentation/screens/video`): Media3 ExoPlayer streaming + user-started offline downloads (Media3 `DownloadManager`,
  files in app-specific `filesDir/video_downloads`, excluded from backups). Video metadata lives in `exercise_media` and links to the Agent 3 exercise
  library; nothing is duplicated.
* **Authorized sources**: `app/src/main/assets/video_sources.json` ships **empty**. Add only videos you own or are licensed to stream/download:
  HTTPS URL, host listed in `allowedHosts`, `exerciseSlug` of a built-in exercise (MP4, HLS or DASH). Users can also attach their own HTTPS link to an exercise
  (they confirm they may use it). Quality options appear only for HLS/DASH sources that really offer 360/480/720/1080.
* **Calendar** (`CalendarScreen`, `ScheduleWorkoutDialog`): Agent 3's `scheduled_workout` table is reused (new columns `reminderMinutes`, `note`);
  manual rest days are in `rest_day`.
* **Reminders** (`data/reminder`): WorkManager one-time jobs that re-schedule themselves; not exact (no exact-alarm permission). Tapping a notification opens the
  matching screen via `MainActivity` / `GymProNavigation(launchRoute)`.
* **Database**: version 5 (`MIGRATION_4_5`) — new tables `exercise_media`, `downloaded_media`, `favorite_media`, `media_watch`, `rest_day`, `recovery_entry`;
  new columns on `sleep_entry`, `reminder`, `scheduled_workout`.

## Agent 7 — Integration notes

- Reminder notification routes are allow-listed (`Routes.isNotificationTarget`) because `MainActivity` is exported.
- Room schemas are exported to `app/schemas` (commit them after the first build; use `MigrationTestHelper` from now on).
- Backup & restore (Settings → Backup): ZIP of `gympro.db`, restored on the next process start by `BackupManager.applyPendingRestore` in `DatabaseModule`. Photos, downloaded videos and DataStore settings are not included.

## Exercise illustrations and video discovery (Agent 12 media integration)

Gym Pro can load matching free-tier exercise still illustrations from the RepDB public exercise dataset at `https://exercise-dataset.com/exercises.json`. The catalog is downloaded on demand and cached in the app's private files directory; Coil caches successfully loaded image assets. The free RepDB set contains still illustrations, not live-action photographs or exercise videos. A visible in-app credit links to `https://repdb.co/`, as required by the RepDB free-tier license. Review the license before distributing changes: https://github.com/RepDB/exercise-dataset/blob/main/LICENSE-DATA.md.

When an exercise has no attached authorized video, Gym Pro offers a YouTube search for that exercise. This opens search results externally; it is not a verified video catalog and does not download or embed YouTube videos. Users can still attach a video URL they have permission to use through the existing Add Video Link flow. Offline video playback is available only for media the source permits downloading.
