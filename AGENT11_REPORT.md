# Gym Pro - Agent 11: Premium UI redesign (partial)

**Not built or run.** No Android SDK / Gradle / network in the sandbox. Only bracket balance and EN/UR string parity were checked. Run CI before trusting it.

## Redesigned to match the reference image
Home (hero ring + Start workout + 2x2 feature tiles), Workout hub (coach hero with dumbbell art, 3-column muscle-group cards with
anatomy art), Muscle Map (figure + legend + selected-muscle card + exercise rows with muscle thumbnails), Exercise Detail
(figure header, video section, Instructions / Muscles / Tips tabs), Coach session (set hero "1/3 - Set 1 of 3", rest ring with
Pause/Resume and orange Skip rest), Workout Complete (trophy art, gradient View details), Beginner Coach (robot art, speech bubble,
check-mark tips), Diet (orange-glow calorie ring, protein/carb/fat ring tiles, Pakistani food library card, glowing meal cards),
Progress (weight hero with progress-to-target ring, 3-column tiles incl. Before/After and Personal Records), Profile (language, reminders,
backup/export rows next to settings, glowing header), bottom bar (gradient hairline, bold selected label).

## Files
New: components/Premium.kt (GradientButton, DumbbellArt, FeatureTile, TrophyArt, CoachRobotArt, CheckTipRow),
components/anatomy/MuscleGroupCard.kt. Modified: DietScreen.kt, ProgressScreen.kt, ProfileScreen.kt, Theme.kt (muscle red/orange), Cards.kt (borderColor), AnatomyView.kt (colour params),
MuscleAnatomyCard.kt, HomeScreen.kt, WorkoutScreen.kt, MuscleMapScreen.kt, ExerciseScreens.kt, CoachSessionScreen.kt,
CoachSummaryScreen.kt, BeginnerCoachScreen.kt, GymProNavigation.kt, strings.xml (EN+UR).
No Room change, no route change, no new dependency.

## Not done / limitations
- No photos (bodybuilder, exercise photos, robot render): none are licensed or available. Original vector art is used instead.
- No "Images" button or exercise photos, no "Start exercise" for a single exercise (no single-exercise session in the engine).
- No microphone / AI chat in Beginner Coach: there is no AI backend; guidance is structured offline text.
- No calories on Workout Complete: the app does not estimate calories, so none is shown.
- Profile: Units and Privacy are not separate rows; they stay wherever SettingsScreen already has them (not re-checked).
- Diet: the "Pakistani food library" card opens the existing food search (50 seeded foods); no separate library screen was added.
- Urdu RTL, small screens, contrast and unit tests were not checked on a device.
