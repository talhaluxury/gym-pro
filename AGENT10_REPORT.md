# Gym Pro - Agent 10: Exercise Video, Muscle Anatomy & Visual Coach

**Not built or run.** This sandbox has no Android SDK, Gradle or network, so `testDebugUnitTest`, `lintDebug` and `assembleDebug` were NOT executed.
What was done: code review by reading, bracket-balance checks, string-resource parity check (EN/UR identical except `app_name`),
every `R.string.*` used by the new code exists, a Python cross-check of the seed against the muscle mapping, and the anatomy art was
rendered in Python from the same path strings to check it visually. Run the CI workflow before trusting any of it.

## 1. Files created
- `domain/logic/AnatomyArt.kt` - original vector body art (front/back), path mirroring and validation.
- `domain/logic/MuscleAnatomy.kt` - 16 muscles (English + Urdu names), exercise -> primary/secondary mapping, secondary-text parser.
- `domain/logic/MuscleExercises.kt` - exercises per muscle, grouped beginner/intermediate/advanced.
- `domain/logic/TechniqueGuide.kt` - breathing pattern and starting position.
- `domain/logic/VideoMatcher.kt` - exact, unambiguous exercise-name matching for video entries.
- `presentation/components/anatomy/AnatomyView.kt`, `MuscleAnatomyCard.kt`.
- `presentation/screens/workout/MuscleMapScreen.kt`, `MuscleMapViewModel.kt`, `TechniqueExtras.kt`.
- `test/.../VisualCoachTests.kt` (about 40 unit tests).

## 2. Files modified
- `ExerciseSeed.kt`: +60 exercises. `Routes.kt`, `GymProNavigation.kt`, `WorkoutScreen.kt`: new Muscle Map route and entry card.
- `ExerciseScreens.kt` (detail): anatomy card + starting position, breathing, safety.
- `CoachSessionScreen.kt`: anatomy card, technique extras, "Up next: ..." line.
- `ExerciseVideoSection.kt`: "Replace link" for user-attached videos.
- `VideoCatalog.kt`: catalog entries may use `exerciseName` (+ `muscleGroup`) instead of `exerciseSlug`.
- `MediaDaos.kt`, `Agent6Repositories.kt`, `MediaRepositoryImpl.kt`, `Agent6UseCases.kt`: "which exercises have a video" query.
- `assets/video_sources.json` (documentation only, still empty), `values/strings.xml`, `values-ur/strings.xml` (+37 strings each).
- **No Room schema change, no migration** (still version 5).

## 3. Exercise records added
51 -> **111** (+60), all written for this app with steps, form cues, common mistakes, Urdu name, sets/reps/rest. No duplicates (unit-tested by name and slug).
**The 500+ target is NOT reached.** Padding with invented records was refused. Reaching 500 needs a licensed open dataset imported and reviewed in batches.

## 4. Verified video links added
**0.** There is no network here, so no URL could be verified; none was invented. The catalog ships empty (an existing test enforces this).
The system is ready: add authorized HTTPS entries to `video_sources.json` (by slug or exact name), or users attach their own link (replaceable).
Without a video the app shows the unavailable state, the muscle diagram, the written steps, breathing and safety.

## 5. Anatomy illustrations
Original vector front and back figure (no third-party art, nothing to license) with 16 selectable muscle regions, drawn in Compose from path data.
Primary muscles orange, secondary purple, English + Urdu names, TalkBack descriptions. Not mirrored in RTL.
It is a stylised learning diagram, not a medical image.

## 6. Offline
Offline: all exercise data, instructions, anatomy, muscle map, technique/breathing/safety text, set tracking and rest timer, video metadata cache,
and videos downloaded earlier (existing Agent 6 feature). Streaming-only videos are labelled "online only"; no offline promise is made for them.

## 7. Tests
Written, not run: art validity (path format, mirroring, bounds, one shape per muscle), mapping for bench / curl / squat / lat pulldown / shoulder press,
every seed exercise has primary muscles, every secondary name understood, front/back side choice, muscle-to-exercise grouping, matcher (never guesses),
catalog by name, breathing patterns, library growth rules.
**Not tested:** Compose UI, tap hit-testing, ExoPlayer states (existing player unchanged), RTL layout, offline behaviour on device.

## 8. Remaining limitations
- Never compiled. Likely first-build issues: Compose `PathParser` API version and `Region.setPath` usage in `AnatomyView.kt`.
- 111 exercises, 0 videos, no exercise photos (the anatomy diagram is the visual).
- Exercise steps are English only; muscle names, breathing and safety text are bilingual.
- Muscle regions are simplified (no rhomboids, hip flexors, adductors; "Hip Flexors" is deliberately ignored).
- Coach already had sets, reps, current set, rest timer, pause, skip, replace; those were reused, not rebuilt.
- Nothing committed or pushed.
