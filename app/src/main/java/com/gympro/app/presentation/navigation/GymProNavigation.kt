package com.gympro.app.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gympro.app.R
import com.gympro.app.presentation.screens.coach.*
import com.gympro.app.presentation.screens.nutrition.*
import com.gympro.app.presentation.screens.AboutScreen
import com.gympro.app.presentation.screens.BackupScreen
import com.gympro.app.presentation.screens.DietScreen
import com.gympro.app.presentation.screens.EditProfileScreen
import com.gympro.app.presentation.screens.HomeActions
import com.gympro.app.presentation.screens.HomeScreen
import com.gympro.app.presentation.screens.MealType
import com.gympro.app.presentation.screens.MuscleGroup
import com.gympro.app.presentation.screens.OnboardingScreen
import com.gympro.app.presentation.screens.ProfileScreen
import com.gympro.app.presentation.screens.ProgressActions
import com.gympro.app.presentation.screens.ProgressScreen
import com.gympro.app.presentation.screens.progress.*
import com.gympro.app.presentation.screens.SettingsScreen
import com.gympro.app.presentation.screens.SplashScreen
import com.gympro.app.presentation.screens.WorkoutScreen
import com.gympro.app.presentation.screens.workout.*
import com.gympro.app.presentation.screens.video.*
import com.gympro.app.presentation.screens.recovery.*
import com.gympro.app.presentation.screens.reminder.ReminderSettingsScreen
import com.gympro.app.presentation.theme.GymColors
import com.gympro.app.presentation.theme.gymBackground

private data class BottomTab(val route: String, val labelRes: Int, val selected: ImageVector, val unselected: ImageVector)

private val tabs = listOf(
    BottomTab(Routes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    BottomTab(Routes.WORKOUT, R.string.nav_workout, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
    BottomTab(Routes.DIET, R.string.nav_diet, Icons.Filled.Restaurant, Icons.Outlined.Restaurant),
    BottomTab(Routes.PROGRESS, R.string.nav_progress, Icons.AutoMirrored.Outlined.TrendingUp, Icons.AutoMirrored.Outlined.TrendingUp),
    BottomTab(Routes.PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person)
)

fun NavController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private typealias EnterSpec = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?
private typealias ExitSpec = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?

// Slide directions are RTL-aware: Start/End flip automatically in Urdu.
private val detailEnter: EnterSpec = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300)) + fadeIn(tween(300)) }
private val detailExit: ExitSpec = { fadeOut(tween(200)) }
private val detailPopEnter: EnterSpec = { fadeIn(tween(250)) }
private val detailPopExit: ExitSpec = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300)) + fadeOut(tween(300)) }

@Composable
fun GymProNavigation(launchRoute: String? = null, onLaunchRouteHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    // A tapped reminder notification asks for a screen; wait until the splash / onboarding is over, then open it.
    LaunchedEffect(launchRoute, current) {
        if (launchRoute != null && current != null && current != Routes.SPLASH && current != Routes.ONBOARDING) {
            try { nav.navigate(launchRoute) { launchSingleTop = true } } catch (_: IllegalArgumentException) { /* unknown route: ignore */ }
            onLaunchRouteHandled()
        }
    }
    val back: () -> Unit = { nav.popBackStack() }
    val showBar = current in Routes.bottomTabs

    Box(Modifier.fillMaxSize().gymBackground()) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { if (showBar) GymBottomBar(current, nav) }
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = Routes.SPLASH,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                enterTransition = { fadeIn(tween(250)) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(250)) },
                popExitTransition = { fadeOut(tween(200)) }
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen { done ->
                        nav.navigate(if (done) Routes.HOME else Routes.ONBOARDING) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                }
                composable(Routes.ONBOARDING) {
                    OnboardingScreen {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    }
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        HomeActions(
                            onOpenProfile = { nav.navigateTopLevel(Routes.PROFILE) },
                            onOpenReminders = { nav.navigate(Routes.REMINDERS) },
                            onOpenWorkout = { nav.navigateTopLevel(Routes.WORKOUT) },
                            onOpenDiet = { nav.navigateTopLevel(Routes.DIET) },
                            onOpenProgress = { nav.navigateTopLevel(Routes.PROGRESS) },
                            onAddFood = { nav.navigate(Routes.addFood(null)) },
                            onAddWater = { nav.navigate(Routes.ADD_WATER) },
                            onAddMeasurement = { nav.navigate(Routes.ADD_MEASUREMENT) },
                            onOpenLibrary = { nav.navigate(Routes.exerciseLibrary(null)) },
                            onOpenMuscleMap = { nav.navigate(Routes.MUSCLE_MAP) },
                            onOpenCoach = { nav.navigate(Routes.COACH) }
                        )
                    )
                }
                composable(Routes.WORKOUT) {
                    WorkoutScreen(
                        onOpenLibrary = { nav.navigate(Routes.exerciseLibrary(it)) },
                        onOpenPlan = { nav.navigate(Routes.planDetail(it)) },
                        onCreateWorkout = { nav.navigate(Routes.workoutBuilder()) },
                        onOpenActiveWorkout = { nav.navigate(Routes.ACTIVE_WORKOUT) },
                        onOpenHistory = { nav.navigate(Routes.HISTORY) },
                        onOpenRecords = { nav.navigate(Routes.RECORDS) },
                        onOpenCalendar = { nav.navigate(Routes.CALENDAR) },
                        onOpenVideos = { nav.navigate(Routes.VIDEO_LIBRARY) },
                        onOpenRecovery = { nav.navigate(Routes.RECOVERY) },
                        onOpenCoach = { nav.navigate(Routes.COACH) },
                        onOpenMuscleMap = { nav.navigate(Routes.MUSCLE_MAP) }
                    )
                }
                composable(Routes.DIET) {
                    DietScreen(
                        onAddFood = { meal, day -> nav.navigate(Routes.addFood(meal, day)) },
                        onEditEntry = { entry, day -> nav.navigate(Routes.foodDetail(entry.foodId, entry.mealType, day, entry.id)) },
                        onOpenWater = { nav.navigate(Routes.ADD_WATER) },
                        onOpenHistory = { nav.navigate(Routes.NUTRITION_HISTORY) },
                        onOpenTargets = { nav.navigate(Routes.NUTRITION_TARGETS) }
                    )
                }
                composable(Routes.PROGRESS) {
                    ProgressScreen(
                        ProgressActions(
                            onOpenWeight = { nav.navigate(Routes.WEIGHT_TRACKER) },
                            onOpenMeasurements = { nav.navigate(Routes.BODY_MEASUREMENTS) },
                            onOpenPhotos = { nav.navigate(Routes.PROGRESS_PHOTOS) },
                            onOpenCharts = { nav.navigate(Routes.PROGRESS_CHARTS) },
                            onOpenTimeline = { nav.navigate(Routes.PROGRESS_TIMELINE) },
                            onOpenGoals = { nav.navigate(Routes.PROGRESS_GOALS) },
                            onOpenReport = { nav.navigate(Routes.PROGRESS_REPORT) },
                            onAddMeasurement = { nav.navigate(Routes.ADD_MEASUREMENT) },
                            onAddPhoto = { nav.navigate(Routes.ADD_PHOTO) },
                            onOpenPhoto = { id -> nav.navigate(Routes.photoViewer(id)) },
                            onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                            onOpenCompare = { nav.navigate(Routes.photoCompare()) },
                            onOpenRecords = { nav.navigate(Routes.RECORDS) }
                        )
                    )
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onOpenAbout = { nav.navigate(Routes.ABOUT) },
                        onOpenReminders = { nav.navigate(Routes.REMINDERS) },
                        onOpenBackup = { nav.navigate(Routes.BACKUP) }
                    )
                }

                composable(Routes.EDIT_PROFILE, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    EditProfileScreen(onBack = back)
                }
                composable(Routes.SETTINGS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    SettingsScreen(
                        onBack = back,
                        onOpenReminders = { nav.navigate(Routes.REMINDERS) },
                        onOpenBackup = { nav.navigate(Routes.BACKUP) },
                        onOpenAbout = { nav.navigate(Routes.ABOUT) }
                    )
                }
                composable(Routes.ABOUT, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    AboutScreen(onBack = back)
                }

                // Entry points for other agents: replace the body, keep the route.
                composable(
                    Routes.EXERCISE_LIBRARY_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_MUSCLE) { type = NavType.StringType; nullable = true; defaultValue = null }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    ExerciseLibraryScreen(onBack = back, onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) })
                }
                composable(
                    Routes.EXERCISE_DETAIL_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_EXERCISE_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) { ExerciseDetailScreen(onBack = back, onOpenVideo = { nav.navigate(Routes.videoPlayer(it)) }) }
                composable(
                    Routes.PLAN_DETAIL_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_PLAN_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    PlanDetailScreen(
                        onBack = back,
                        onOpenActive = { nav.navigate(Routes.ACTIVE_WORKOUT) },
                        onOpenBuilder = { id, day -> nav.navigate(Routes.workoutBuilder(id, day)) },
                        onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) }
                    )
                }
                composable(
                    Routes.WORKOUT_BUILDER_PATTERN,
                    arguments = listOf(
                        navArgument(Routes.ARG_PLAN_ID) { type = NavType.LongType; defaultValue = 0L },
                        navArgument(Routes.ARG_DAY) { type = NavType.IntType; defaultValue = 0 }
                    ),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) { WorkoutBuilderScreen(onBack = back) }
                composable(
                    Routes.ACTIVE_WORKOUT,
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    ActiveWorkoutScreen(
                        onExit = back,
                        onFinished = { id ->
                            nav.navigate(Routes.sessionDetail(id)) { popUpTo(Routes.ACTIVE_WORKOUT) { inclusive = true } }
                        }
                    )
                }
                composable(Routes.HISTORY, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    HistoryScreen(onBack = back, onOpenSession = { nav.navigate(Routes.sessionDetail(it)) })
                }
                composable(
                    Routes.SESSION_DETAIL_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_SESSION_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) { SessionDetailScreen(onBack = back, onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) }) }
                composable(Routes.RECORDS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    RecordsScreen(onBack = back, onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) })
                }
                composable(Routes.CALENDAR, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    CalendarScreen(
                        onBack = back,
                        onOpenActive = { nav.navigate(Routes.ACTIVE_WORKOUT) },
                        onOpenSession = { nav.navigate(Routes.sessionDetail(it)) },
                        onOpenPlan = { nav.navigate(Routes.planDetail(it)) },
                        onOpenReminders = { nav.navigate(Routes.REMINDERS) }
                    )
                }
                composable(
                    Routes.ADD_FOOD_PATTERN,
                    arguments = listOf(
                        navArgument(Routes.ARG_MEAL) { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument(Routes.ARG_DATE) { type = NavType.LongType; defaultValue = Routes.NO_DATE }
                    ),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    FoodSearchScreen(
                        onBack = back,
                        onOpenFood = { id, meal, day -> nav.navigate(Routes.foodDetail(id, meal, day)) },
                        onCreateCustom = { nav.navigate(Routes.customFood()) },
                        onEditCustom = { nav.navigate(Routes.customFood(it)) }
                    )
                }
                composable(
                    Routes.FOOD_DETAIL_PATTERN,
                    arguments = listOf(
                        navArgument(Routes.ARG_FOOD_ID) { type = NavType.LongType },
                        navArgument(Routes.ARG_MEAL) { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument(Routes.ARG_DATE) { type = NavType.LongType; defaultValue = Routes.NO_DATE },
                        navArgument(Routes.ARG_ENTRY_ID) { type = NavType.LongType; defaultValue = 0L }
                    ),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    // After saving, leave the search screen too (when it is in the stack) and land on the dashboard.
                    FoodDetailScreen(
                        onBack = back,
                        onDone = { if (!nav.popBackStack(Routes.ADD_FOOD_PATTERN, inclusive = true)) nav.popBackStack() }
                    )
                }
                composable(
                    Routes.CUSTOM_FOOD_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_FOOD_ID) { type = NavType.LongType; defaultValue = 0L }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) { CustomFoodScreen(onBack = back) }
                composable(Routes.ADD_WATER, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    WaterScreen(onBack = back)
                }
                composable(Routes.NUTRITION_HISTORY, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    NutritionHistoryScreen(onBack = back, onOpenDay = { nav.navigate(Routes.nutritionDay(it)) })
                }
                composable(Routes.NUTRITION_TARGETS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    TargetSettingsScreen(onBack = back)
                }
                composable(
                    Routes.NUTRITION_DAY_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_DATE) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    DietScreen(
                        onAddFood = { meal, day -> nav.navigate(Routes.addFood(meal, day)) },
                        onEditEntry = { entry, day -> nav.navigate(Routes.foodDetail(entry.foodId, entry.mealType, day, entry.id)) },
                        onOpenWater = { nav.navigate(Routes.ADD_WATER) },
                        onOpenHistory = { nav.navigate(Routes.NUTRITION_HISTORY) },
                        onOpenTargets = { nav.navigate(Routes.NUTRITION_TARGETS) },
                        onBack = back
                    )
                }
                composable(Routes.WEIGHT_TRACKER, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    WeightTrackerScreen(onBack = back)
                }
                composable(Routes.BODY_MEASUREMENTS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    BodyMeasurementsScreen(
                        onBack = back,
                        onAdd = { nav.navigate(Routes.measurementEdit(0L)) },
                        onEdit = { id -> nav.navigate(Routes.measurementEdit(id)) }
                    )
                }
                composable(Routes.ADD_MEASUREMENT, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    MeasurementEditorScreen(onBack = back, onSaved = back)
                }
                composable(
                    Routes.MEASUREMENT_EDIT_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_MEASUREMENT_ID) { type = NavType.LongType; defaultValue = 0L }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    MeasurementEditorScreen(onBack = back, onSaved = back)
                }
                composable(Routes.PROGRESS_PHOTOS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    ProgressPhotosScreen(
                        onBack = back,
                        onAdd = { nav.navigate(Routes.ADD_PHOTO) },
                        onOpenPhoto = { id -> nav.navigate(Routes.photoViewer(id)) },
                        onCompare = { a, b -> nav.navigate(Routes.photoCompare(a, b)) }
                    )
                }
                composable(Routes.ADD_PHOTO, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    AddPhotoScreen(onBack = back, onDone = back)
                }
                composable(
                    Routes.PHOTO_VIEWER_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_PHOTO_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    PhotoViewerScreen(onBack = back, onCompare = { id -> nav.navigate(Routes.photoCompare(id, 0L)) })
                }
                composable(
                    Routes.PHOTO_COMPARE_PATTERN,
                    arguments = listOf(
                        navArgument(Routes.ARG_BEFORE_ID) { type = NavType.LongType; defaultValue = 0L },
                        navArgument(Routes.ARG_AFTER_ID) { type = NavType.LongType; defaultValue = 0L }
                    ),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    PhotoCompareScreen(onBack = back)
                }
                composable(Routes.PROGRESS_CHARTS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) { ProgressChartsScreen(onBack = back) }
                composable(Routes.PROGRESS_TIMELINE, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) { ProgressTimelineScreen(onBack = back) }
                composable(Routes.PROGRESS_GOALS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) { GoalsScreen(onBack = back) }
                composable(Routes.PROGRESS_REPORT, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) { ReportGeneratorScreen(onBack = back) }
                composable(Routes.REMINDERS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    ReminderSettingsScreen(onBack = back)
                }
                composable(Routes.VIDEO_LIBRARY, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    VideoLibraryScreen(
                        onBack = back, favoritesOnly = false,
                        onOpenVideo = { nav.navigate(Routes.videoPlayer(it)) },
                        onOpenDownloads = { nav.navigate(Routes.VIDEO_DOWNLOADS) },
                        onOpenFavorites = { nav.navigate(Routes.VIDEO_FAVORITES) }
                    )
                }
                composable(Routes.VIDEO_FAVORITES, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    VideoLibraryScreen(
                        onBack = back, favoritesOnly = true,
                        onOpenVideo = { nav.navigate(Routes.videoPlayer(it)) },
                        onOpenDownloads = { nav.navigate(Routes.VIDEO_DOWNLOADS) },
                        onOpenFavorites = {}
                    )
                }
                composable(Routes.VIDEO_DOWNLOADS, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    DownloadManagerScreen(onBack = back, onOpenVideo = { nav.navigate(Routes.videoPlayer(it)) })
                }
                composable(
                    Routes.VIDEO_PLAYER_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_MEDIA_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    VideoPlayerScreen(onBack = back, onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) })
                }
                composable(Routes.SLEEP, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    SleepScreen(onBack = back)
                }
                composable(Routes.RECOVERY, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    RecoveryScreen(onBack = back, onOpenSleep = { nav.navigate(Routes.SLEEP) }, onOpenCalendar = { nav.navigate(Routes.CALENDAR) }, onOpenReminders = { nav.navigate(Routes.REMINDERS) })
                }
                // Agent 9: personal gym coach
                composable(Routes.COACH, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    CoachDashboardScreen(
                        onBack = back,
                        onOpenSession = { nav.navigate(Routes.COACH_SESSION) { launchSingleTop = true } },
                        onOpenCalendar = { nav.navigate(Routes.CALENDAR) },
                        onOpenBeginnerGuide = { nav.navigate(Routes.COACH_BEGINNER) }
                    )
                }
                composable(Routes.COACH_SESSION, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    CoachSessionScreen(
                        onExit = back,
                        onFinished = { id -> nav.navigate(Routes.coachSummary(id)) { popUpTo(Routes.COACH_SESSION) { inclusive = true } } },
                        onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) },
                        onOpenVideo = { nav.navigate(Routes.videoPlayer(it)) },
                        onOpenGuide = { nav.navigate(Routes.COACH_BEGINNER) }
                    )
                }
                composable(
                    Routes.COACH_SUMMARY_PATTERN,
                    arguments = listOf(navArgument(Routes.ARG_SESSION_ID) { type = NavType.LongType }),
                    enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit
                ) {
                    CoachSummaryScreen(onDone = back, onOpenDetail = { nav.navigate(Routes.sessionDetail(it)) })
                }
                composable(Routes.COACH_BEGINNER, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    BeginnerCoachScreen(onBack = back)
                }
                composable(Routes.MUSCLE_MAP, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    MuscleMapScreen(onBack = back, onOpenExercise = { nav.navigate(Routes.exerciseDetail(it)) })
                }
                composable(Routes.BACKUP, enterTransition = detailEnter, exitTransition = detailExit, popEnterTransition = detailPopEnter, popExitTransition = detailPopExit) {
                    BackupScreen(onBack = back)
                }
            }
        }
    }
}

@Composable
private fun GymBottomBar(current: String?, nav: NavController) {
    NavigationBar(
        containerColor = GymColors.Card,
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .drawBehind {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, GymColors.Purple.copy(alpha = 0.7f), Color.Transparent)),
                    start = Offset(0f, 0f), end = Offset(size.width, 0f), strokeWidth = 2.dp.toPx()
                )
            }
    ) {
        tabs.forEach { tab ->
            val selected = current == tab.route
            val scale by animateFloatAsState(if (selected) 1.15f else 1f, tween(200), label = "tabScale")
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) nav.navigateTopLevel(tab.route) },
                icon = {
                    Icon(
                        if (selected) tab.selected else tab.unselected,
                        contentDescription = null,
                        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                    )
                },
                label = { Text(stringResource(tab.labelRes), maxLines = 1, fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = GymColors.TextPrimary,
                    selectedTextColor = GymColors.TextPrimary,
                    indicatorColor = GymColors.Purple,
                    unselectedIconColor = GymColors.TextSecondary,
                    unselectedTextColor = GymColors.TextSecondary
                )
            )
        }
    }
}
