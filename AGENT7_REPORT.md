# Gym Pro — Agent 7 Integration Audit Report

**Scope of this run: static code audit plus three small fixes. Nothing was built, run or tested.**
The sandbox has no Gradle, no Android SDK, no network and no emulator, so none of these were possible:
`./gradlew testDebugUnitTest lintDebug assembleDebug`, instrumentation tests, install/launch, offline/online or Urdu/RTL runtime testing.
Every "OK" below means "the code and wiring look correct when read", not "verified by running". Run the CI workflow (or the Gradle command) before trusting any of it.

Repo reviewed: `gym-pro-foundation` (165 files, ~24k lines Kotlin; AGP 8.5.2, Kotlin 1.9.24, Room 2.6.1, Hilt 2.51.1, Media3 1.3.1, WorkManager 2.9.0).

## 1. Audit findings
| Area | Result (static) |
|---|---|
| Room | 28 entities, all registered in `@Database`; 28 DAOs all exposed and provided in `DatabaseModule`; no duplicate table names; version 5; migrations 1→2, 2→3, 3→4, 4→5 all registered; no `fallbackToDestructiveMigration`. |
| DI | Single `@Singleton` database, all 10 repositories bound. No duplicate bindings found. |
| Navigation | Every route in `Routes.all` has a matching destination in the nav graph (checked by script; Backup is the placeholder); bottom bar = Home/Workout/Diet/Progress/Profile with `saveState/restoreState/launchSingleTop`. |
| Strings | 980 EN / 979 UR; the only difference is `app_name` (non-translatable). Every `R.string.*` used in code is defined. No hardcoded `Text("...")` literals. |
| Privacy | Progress photos in `filesDir/progress_photos`, excluded from both backup rule files; FileProvider shares only `cache/camera` and `cache/reports`; no photo upload code; only 4 `Log.e` calls, none log user data. |
| Video | `video_sources.json` ships empty (`allowedHosts: []`, `videos: []`), HTTPS-only policy with host allow-list. No fake URLs. Exercise detail has an empty state. |
| Reminders | WorkManager (survives reboot), no exact-alarm permission, runtime POST_NOTIFICATIONS flow in Reminder settings. Water → water tracker, meals → add-food for that meal, weight/measurements/photo → matching screens, workout reminder → that plan's detail. |
| Home | Uses repository flows (profile, history, scheduled, nutrition, water); empty states return `null`, not fake numbers. Weigh-ins update the profile weight, so Home follows Agent 5 data. |

## 2. Bugs / risks found
1. **Exported `MainActivity` trusted any route string** from an intent extra and navigated to it (any app could open any internal screen, e.g. a private photo viewer). **Fixed.**
2. **`exportSchema = false`**: migrations cannot be verified with `MigrationTestHelper`. **Fixed going forward** (see below).
3. **Backup & restore was a placeholder** (Settings → Backup opened a "Not available yet" screen). **Implemented** (see section 3). Not compiled or run.
4. Lint rule `UnsafeOptInUsageError` is disabled in `app/build.gradle.kts` (Agent 6, documented reason). Left as is; please decide whether to keep it.
5. Release build has `isMinifyEnabled = false`, no signing config. Not release-ready.
6. Sleep tracker is reachable only via Recovery; Video library/Downloads only via Workout. Acceptable, not dead ends.
7. CI runs unit tests, lint and assemble only; instrumentation tests (4 files) are never run.
8. 19 `contentDescription = null` usages were reviewed: almost all are decorative icons next to text. The progress photo viewer/compare images (`PhotoScreens.kt`) have no description for screen readers; not changed.
9. `PlaceholderScreen` in `Components.kt` is unused (dead code).

## 3. Changes made
Modified:
- `presentation/navigation/Routes.kt`: added `isNotificationTarget()` allow-list (Home, Calendar, Water, Add food, Weight, Measurement, Photo, Recovery, Sleep, Plan detail) with character and length validation.
- `MainActivity.kt`: both `onCreate` and `onNewIntent` now filter the route extra through it.
- `data/local/database/GymProDatabase.kt`: `exportSchema = true`.
- `app/build.gradle.kts`: `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.

Backup & restore (new, **uncompiled and untested**):
- `data/backup/BackupManager.kt`: export = checkpoint the WAL, then write `gympro.db` + `backup.txt` into a ZIP at a user-chosen location. Restore = read the ZIP, size-cap it, check the SQLite header, schema version (older is upgraded by the normal migrations, newer is refused), `workout_plan` table and `PRAGMA quick_check`, then stage it as `databases/gympro.restore`. The running database is never touched.
- `di/AppModules.kt`: `DatabaseModule.database()` calls `BackupManager.applyPendingRestore()` before Room opens the file; the old database is kept as `gympro.before_restore.db`.
- `presentation/screens/BackupScreen.kt` (screen + ViewModel): create backup, restore with a confirmation dialog, error messages, and a "Close app" button (the process must end for the restore to apply).
- `GymProNavigation.kt`: the Backup route now opens `BackupScreen`; the unused `pending()` helper was removed.
- `values/strings.xml` and `values-ur/strings.xml`: 15 new strings each (English and Urdu).
- Not in a backup: progress photo files, downloaded videos, DataStore settings (language, units, water goal, target weight). The ZIP is not encrypted. The screen says so.

Created:
- `app/src/test/java/com/gympro/app/RouteSafetyTests.kt` (accepts every reminder target, rejects other screens and malformed input).

Dependencies changed: none. Unused: none removed.

**After your first CI build:** commit the generated `app/schemas/.../5.json`. Schemas for versions 1–4 don't exist, so migration tests for older versions would need schemas rebuilt from old commits.

## 4. Results you should NOT assume
- Unit tests: **not run** (7 existing test files + 1 new).
- Lint: **not run**.
- Debug APK: **not built**.
- Instrumentation / Room migration tests: **not run**.
- Offline, online, Urdu/RTL, accessibility, performance: **not tested**. Static notes only: 19 `contentDescription = null` usages exist and need a manual check that they are decorative; no `Locale`-aware number formatting was audited.

## 5. Feature checklist
Legend: **Wired** = code and navigation present and consistent when read; **Partial**; **Missing**. None is "Verified working".

| Feature | Status |
|---|---|
| Bottom navigation, back stack | Wired |
| Exercise library / detail / builder / active workout / history / records | Wired |
| Calendar + rest days + scheduling | Wired |
| Food search, custom food, meals, targets, water, nutrition history | Wired |
| Weight, measurements, photos, compare, charts, goals, timeline | Wired |
| PDF progress report | Wired (needs device test) |
| Video library / player / downloads / favorites | Wired; catalog empty until you add authorized videos |
| Reminders and notification deep links | Wired; now allow-listed |
| Sleep tracker, recovery | Wired |
| Home dashboard on real data | Wired |
| Profile, settings, language, About | Wired |
| Backup & restore | Wired (new, never compiled or run; DB only, no photos or settings) |
| Release signing/minify | Missing |

## 6. Recommended next steps
1. Push and let `android.yml` run; send me the failing output if any and I'll fix it.
2. Test Backup & restore on a device: create a backup, add data, restore, close and reopen the app, and check the data returned. Consider adding photos and settings to the backup later.
3. Run on a device/emulator: fresh install, upgrade from an old APK (migrations), airplane mode, Urdu locale, rotation during an active workout.

## 7. First CI run (GitHub Actions) and fixes

The first real build failed in `compileDebugKotlin` with three errors that the static review had missed (the code of Agents 5-6 had never been compiled). Fixed:
1. `PhotoScreens.kt`: `rememberPagerState` / `HorizontalPager` need `@OptIn(ExperimentalFoundationApi::class)` in this Compose version. Added to `PhotoViewerScreen`.
2. `ReminderSettingsScreen.kt` (`daysSummary`): a `@Composable` call inside the non-inline `joinToString` lambda. Now the names are built with the inline `map` first.
3. `VideoPlayerScreen.kt`: missing import `androidx.compose.runtime.saveable.rememberSaveable`.

Status after these fixes: not yet re-built. Unit tests, lint and assembleDebug still have to pass in CI.

Second CI run: `compileDebugKotlin` failed again with "Platform declaration clash" (`setFiber`, `setWater`, `setCustomText`, ...). Properties declared `var x by mutableStateOf(...)` with `private set` still get a JVM setter `setX(String)`, which collided with the ViewModels' own `fun setX(v: String)`. Fixed by giving those 23 functions a different JVM name (`@JvmName("updateX")`); Kotlin call sites are unchanged. Files: `CustomFoodScreen.kt`, `TargetSettingsScreen.kt`, `FoodDetailScreen.kt`, `WaterScreen.kt`. Not yet re-built.

Third CI run: the main app now compiles (`compileDebugKotlin` passed). `compileDebugUnitTestKotlin` failed because the `food()` helper in `NutritionTests.kt` called `Food(...)` without the `name` argument (Agent 4 added `name` to the model later). Fixed. Unit tests have not run yet, so test failures (if any) are still unknown.

Fourth CI run: `compileDebugKotlin` and `compileDebugUnitTestKotlin` pass; 167 unit tests ran and 1 failed: `RoutesTest.allDestinationsAreListed` asserted exactly 40 routes (a count from Agent 2; the app has grown since). Not an app bug. The test now checks that the key screen of each module is listed instead of a fixed number. Lint and assembleDebug had not run yet (they come after the unit tests).

## Fixes on top of the media/photo update (CI never compiled this version before)
1. `ProfileScreen.kt`: missing imports for `Language`, `Notifications`, `Backup` icons (CI errors at 102:74, 103:74, 104:74). Imports added.
2. `MediaReminderRecoveryTests.kt`: the test `shippedCatalogIsEmptyUntilAuthorizedVideosAreAdded` would fail now that the catalog ships 45 CC0 videos. Replaced by a test that every shipped entry passes the source policy and has attribution.
Static scans found no other missing icon imports, unresolved project imports, undefined strings, English/Urdu string mismatches, bad `%` format strings or property/setter JVM clashes. Not built or run here: the CI run decides.
