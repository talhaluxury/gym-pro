package com.gympro.app.presentation.navigation

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val WORKOUT = "workout"
    const val EXERCISE_LIBRARY = "exercise_library"
    const val DIET = "diet"
    const val PROGRESS = "progress"
    const val CALENDAR = "calendar"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"

    // Agent 2 additions
    const val EDIT_PROFILE = "edit_profile"
    const val ABOUT = "about"
    /** Entry points that other agents implement. */
    const val ADD_FOOD = "add_food"
    const val ADD_WATER = "add_water"
    const val ADD_MEASUREMENT = "add_measurement"
    const val ADD_PHOTO = "add_photo"
    const val REMINDERS = "reminders"
    const val BACKUP = "backup"

    // Agent 3 (workout system)
    const val EXERCISE_DETAIL = "exercise_detail"
    const val PLAN_DETAIL = "plan_detail"
    const val WORKOUT_BUILDER = "workout_builder"
    const val ACTIVE_WORKOUT = "active_workout"
    const val HISTORY = "history"
    const val SESSION_DETAIL = "session_detail"
    const val RECORDS = "records"

    const val ARG_EXERCISE_ID = "exerciseId"
    const val ARG_PLAN_ID = "planId"
    const val ARG_DAY = "day"
    const val ARG_SESSION_ID = "sessionId"
    const val EXERCISE_DETAIL_PATTERN = "$EXERCISE_DETAIL/{$ARG_EXERCISE_ID}"
    const val PLAN_DETAIL_PATTERN = "$PLAN_DETAIL/{$ARG_PLAN_ID}"
    const val WORKOUT_BUILDER_PATTERN = "$WORKOUT_BUILDER?$ARG_PLAN_ID={$ARG_PLAN_ID}&$ARG_DAY={$ARG_DAY}"
    const val SESSION_DETAIL_PATTERN = "$SESSION_DETAIL/{$ARG_SESSION_ID}"

    fun exerciseDetail(id: Long) = "$EXERCISE_DETAIL/$id"
    fun planDetail(id: Long) = "$PLAN_DETAIL/$id"
    fun workoutBuilder(planId: Long = 0L, day: Int = 0) = "$WORKOUT_BUILDER?$ARG_PLAN_ID=$planId&$ARG_DAY=$day"
    fun sessionDetail(id: Long) = "$SESSION_DETAIL/$id"

    const val ARG_MUSCLE = "muscle"
    const val ARG_MEAL = "meal"

    // Agent 4 (nutrition system)
    const val FOOD_DETAIL = "food_detail"
    const val CUSTOM_FOOD = "custom_food"
    const val NUTRITION_HISTORY = "nutrition_history"
    const val NUTRITION_TARGETS = "nutrition_targets"
    const val NUTRITION_DAY = "nutrition_day"

    const val ARG_FOOD_ID = "foodId"
    const val ARG_ENTRY_ID = "entryId"
    const val ARG_DATE = "date"
    /** Value of [ARG_DATE] meaning "today" (follows the calendar). Otherwise an epoch day. */
    const val NO_DATE = -1L

    const val FOOD_DETAIL_PATTERN = "$FOOD_DETAIL/{$ARG_FOOD_ID}?$ARG_MEAL={$ARG_MEAL}&$ARG_DATE={$ARG_DATE}&$ARG_ENTRY_ID={$ARG_ENTRY_ID}"
    const val CUSTOM_FOOD_PATTERN = "$CUSTOM_FOOD?$ARG_FOOD_ID={$ARG_FOOD_ID}"
    const val NUTRITION_DAY_PATTERN = "$NUTRITION_DAY/{$ARG_DATE}"

    fun foodDetail(foodId: Long, mealKey: String?, epochDay: Long = NO_DATE, entryId: Long = 0L) =
        "$FOOD_DETAIL/$foodId?$ARG_MEAL=${mealKey ?: ""}&$ARG_DATE=$epochDay&$ARG_ENTRY_ID=$entryId"
    fun customFood(foodId: Long = 0L) = "$CUSTOM_FOOD?$ARG_FOOD_ID=$foodId"
    fun nutritionDay(epochDay: Long) = "$NUTRITION_DAY/$epochDay"

    const val EXERCISE_LIBRARY_PATTERN = "$EXERCISE_LIBRARY?$ARG_MUSCLE={$ARG_MUSCLE}"
    const val ADD_FOOD_PATTERN = "$ADD_FOOD?$ARG_MEAL={$ARG_MEAL}&$ARG_DATE={$ARG_DATE}"

    fun exerciseLibrary(muscleKey: String?) =
        if (muscleKey == null) EXERCISE_LIBRARY else "$EXERCISE_LIBRARY?$ARG_MUSCLE=$muscleKey"

    fun addFood(mealKey: String?, epochDay: Long = NO_DATE) =
        "$ADD_FOOD?$ARG_MEAL=${mealKey ?: ""}&$ARG_DATE=$epochDay"

    // Agent 5 (progress system)
    const val WEIGHT_TRACKER = "weight_tracker"
    const val BODY_MEASUREMENTS = "body_measurements"
    const val MEASUREMENT_EDIT = "measurement_edit"
    const val PROGRESS_PHOTOS = "progress_photos"
    const val PHOTO_VIEWER = "photo_viewer"
    const val PHOTO_COMPARE = "photo_compare"
    const val PROGRESS_CHARTS = "progress_charts"
    const val PROGRESS_TIMELINE = "progress_timeline"
    const val PROGRESS_GOALS = "progress_goals"
    const val PROGRESS_REPORT = "progress_report"

    const val ARG_MEASUREMENT_ID = "measurementId"
    const val ARG_PHOTO_ID = "photoId"
    const val ARG_BEFORE_ID = "beforeId"
    const val ARG_AFTER_ID = "afterId"
    const val MEASUREMENT_EDIT_PATTERN = "$MEASUREMENT_EDIT?$ARG_MEASUREMENT_ID={$ARG_MEASUREMENT_ID}"
    const val PHOTO_VIEWER_PATTERN = "$PHOTO_VIEWER/{$ARG_PHOTO_ID}"
    const val PHOTO_COMPARE_PATTERN = "$PHOTO_COMPARE?$ARG_BEFORE_ID={$ARG_BEFORE_ID}&$ARG_AFTER_ID={$ARG_AFTER_ID}"

    fun measurementEdit(id: Long = 0L) = "$MEASUREMENT_EDIT?$ARG_MEASUREMENT_ID=$id"
    fun photoViewer(id: Long) = "$PHOTO_VIEWER/$id"
    fun photoCompare(beforeId: Long = 0L, afterId: Long = 0L) = "$PHOTO_COMPARE?$ARG_BEFORE_ID=$beforeId&$ARG_AFTER_ID=$afterId"

    // Agent 6 (media, calendar extras, reminders, sleep, recovery). CALENDAR / REMINDERS / ADD_WATER etc. already existed.
    const val VIDEO_LIBRARY = "video_library"
    const val VIDEO_FAVORITES = "video_favorites"
    const val VIDEO_DOWNLOADS = "video_downloads"
    const val VIDEO_PLAYER = "video_player"
    const val SLEEP = "sleep_tracker"
    const val RECOVERY = "recovery"
    const val ARG_MEDIA_ID = "mediaId"
    const val VIDEO_PLAYER_PATTERN = "$VIDEO_PLAYER/{$ARG_MEDIA_ID}"
    fun videoPlayer(mediaId: Long) = "$VIDEO_PLAYER/$mediaId"

    // Agent 9 (personal gym coach)
    const val COACH = "coach"
    const val COACH_SESSION = "coach_session"
    const val COACH_SUMMARY = "coach_summary"
    const val COACH_BEGINNER = "coach_beginner"
    // Agent 10 (visual exercise learning)
    const val MUSCLE_MAP = "muscle_map"
    const val COACH_SUMMARY_PATTERN = "$COACH_SUMMARY/{$ARG_SESSION_ID}"
    fun coachSummary(sessionId: Long) = "$COACH_SUMMARY/$sessionId"

    /**
     * Screens a reminder notification may open. MainActivity is exported, so the route extra of an incoming intent is
     * untrusted input: anything that is not one of these screens (or carries an odd shape) is ignored.
     */
    private val notificationTargets = setOf(
        HOME, CALENDAR, ADD_WATER, ADD_FOOD, WEIGHT_TRACKER, ADD_MEASUREMENT, ADD_PHOTO, RECOVERY, SLEEP, PLAN_DETAIL
    )

    fun isNotificationTarget(route: String?): Boolean {
        if (route.isNullOrEmpty() || route.length > 200) return false
        if (!route.all { it.isLetterOrDigit() || it in "_-/?&=" }) return false
        val base = route.substringBefore('?').substringBefore('/')
        return base in notificationTargets
    }

    val bottomTabs = listOf(HOME, WORKOUT, DIET, PROGRESS, PROFILE)
    val all = listOf(
        SPLASH, ONBOARDING, HOME, WORKOUT, EXERCISE_LIBRARY, DIET, PROGRESS, CALENDAR, PROFILE, SETTINGS,
        EDIT_PROFILE, ABOUT, ADD_FOOD, ADD_WATER, ADD_MEASUREMENT, ADD_PHOTO, REMINDERS, BACKUP,
        EXERCISE_DETAIL, PLAN_DETAIL, WORKOUT_BUILDER, ACTIVE_WORKOUT, HISTORY, SESSION_DETAIL, RECORDS,
        FOOD_DETAIL, CUSTOM_FOOD, NUTRITION_HISTORY, NUTRITION_TARGETS, NUTRITION_DAY,
        WEIGHT_TRACKER, BODY_MEASUREMENTS, MEASUREMENT_EDIT, PROGRESS_PHOTOS, PHOTO_VIEWER, PHOTO_COMPARE,
        PROGRESS_CHARTS, PROGRESS_TIMELINE, PROGRESS_GOALS, PROGRESS_REPORT,
        VIDEO_LIBRARY, VIDEO_FAVORITES, VIDEO_DOWNLOADS, VIDEO_PLAYER, SLEEP, RECOVERY,
        COACH, COACH_SESSION, COACH_SUMMARY, COACH_BEGINNER, MUSCLE_MAP
    )
}
