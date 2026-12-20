# Gym Pro - Agent 9: Personal Gym Coach Mode

**Not built or run.** This sandbox has no Android SDK, Gradle cache or network, so `testDebugUnitTest`, `lintDebug` and `assembleDebug` were NOT executed.
The code was reviewed by reading it (brace balance, signatures, string resources in EN + UR). Run the CI workflow before trusting it.

## Files created
- `domain/logic/CoachLogic.kt` - progress, duration estimate, equipment classifier, replacement engine, safety advisor, big-weight-jump check, personal-record detector, completion message.
- `domain/logic/BeginnerGuide.kt` - offline EN/UR beginner content (glossary, warm-up, cool-down, starting weight, form and breathing, recovery, when to stop, per-muscle cues).
- `data/repository/CoachPreferences.kt` - beginner-mode and coach-language settings.
- `presentation/screens/coach/CoachViewModels.kt`, `CoachDashboardScreen.kt`, `CoachSessionScreen.kt`, `CoachSummaryScreen.kt`, `BeginnerCoachScreen.kt`.
- `test/.../CoachTests.kt` - 20 unit tests.

## Files modified
- `WorkoutRepository` / `WorkoutRepositoryImpl` / `WorkoutSetDao` (`replaceSessionExercise`, `deleteIncompleteForOrder`), `WorkoutUseCases.kt` (`ReplaceSessionExerciseUseCase`).
- `SettingsDataStore` (2 coach keys), `Routes.kt` (4 routes), `GymProNavigation.kt` (4 destinations), `WorkoutScreen.kt` (Personal Coach card), `ActiveWorkoutScreen.kt` (`SetRow` made `internal` for reuse).
- `values/strings.xml`, `values-ur/strings.xml` (109 `coach_*` strings each).

## Database
No schema change, no migration (still version 5). Replacing an exercise rewrites the not-yet-performed `workout_set` rows of that slot.
The live session, rest timer and pause state already persist in Room, so Coach Mode resumes after the app is closed; Resume works from the dashboard.

## Limitations
- Videos: `assets/video_sources.json` still ships empty (no invented URLs). Without a video the coach shows an "unavailable" state and lets the user attach their own link. Playback uses the existing Media3 player screen.
- Exercise images: shown from `Exercise.mediaUri`; the seed has none, so a placeholder is shown.
- "Today's workout" comes from the calendar/program schedule; nothing scheduled shows an empty state.
- Per-exercise Urdu is generic cues per muscle group; exercise steps themselves are English only (the seed has no Urdu steps).
- Personal records: weight and bodyweight-reps only (timed exercises are not compared); the first time an exercise is logged is not a record.
- A replaced exercise must have no completed sets; exercises already in the workout are not offered.
- Symptom reports are not stored (health data); the app only advises stopping and never diagnoses.
