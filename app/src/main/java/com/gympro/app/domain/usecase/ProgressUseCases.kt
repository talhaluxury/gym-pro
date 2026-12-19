package com.gympro.app.domain.usecase

import com.gympro.app.domain.logic.BmiCalculator
import com.gympro.app.domain.logic.ChartBuilder
import com.gympro.app.domain.logic.GoalCalculator
import com.gympro.app.domain.logic.MilestoneEvaluator
import com.gympro.app.domain.logic.NearestRecord
import com.gympro.app.domain.logic.NumberInput
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.NutritionSummary
import com.gympro.app.domain.logic.PeriodWeightSummary
import com.gympro.app.domain.logic.ProgressValidation
import com.gympro.app.domain.logic.ReportMath
import com.gympro.app.domain.logic.TimelineBuilder
import com.gympro.app.domain.logic.TrainingStatsCalculator
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.logic.WeekStreak
import com.gympro.app.domain.logic.WeightStatsCalculator
import com.gympro.app.domain.logic.WorkoutSummary
import com.gympro.app.domain.model.BmiResult
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.DailyNutritionPoint
import com.gympro.app.domain.model.Exercise
import com.gympro.app.domain.model.FitnessPreferences
import com.gympro.app.domain.model.HistoryItem
import com.gympro.app.domain.model.UserProfile
import com.gympro.app.domain.model.GoalDraft
import com.gympro.app.domain.model.GoalProgress
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementDraft
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.ReportRequest
import com.gympro.app.domain.model.ReportSection
import com.gympro.app.domain.model.TimelineEvent
import com.gympro.app.domain.model.UnitPreferences
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightStats
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.repository.FitnessPreferencesRepository
import com.gympro.app.domain.repository.NutritionRepository
import com.gympro.app.domain.repository.ProgressRepository
import com.gympro.app.domain.repository.UserProfileRepository
import com.gympro.app.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.Calendar
import javax.inject.Inject

private fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

// =====================================================================================================================
// Dashboard
// =====================================================================================================================

data class LatestMeasurement(val field: MeasurementField, val valueCm: Float, val epochDay: Long)

data class ProgressOverview(
    val units: UnitPreferences,
    val heightCm: Float?,
    val weightStats: WeightStats,
    /** Latest weigh-in, or (only when there is none) the weight from the profile. */
    val currentWeightKg: Float?,
    val currentWeightFromProfile: Boolean,
    val targetWeightKg: Float?,
    val bmi: BmiResult,
    val latestMeasurements: List<LatestMeasurement>,
    val totalWorkouts: Int,
    val weekStreak: Int,
    val latestPhotos: List<ProgressPhoto>,
    val photoCount: Int,
    val activeGoalCount: Int
)

class ObserveProgressOverviewUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val profiles: UserProfileRepository,
    private val workouts: WorkoutRepository,
    private val preferences: FitnessPreferencesRepository
) {
    private data class Core(
        val units: UnitPreferences,
        val weights: List<WeightEntry>,
        val target: Float?,
        val measurements: List<BodyMeasurement>,
        val photos: List<ProgressPhoto>
    )

    private data class Other(
        val profile: UserProfile?,
        val history: List<HistoryItem>,
        val prefs: FitnessPreferences,
        val goals: List<ProgressGoal>
    )

    operator fun invoke(zone: ZoneId = ZoneId.systemDefault()): Flow<ProgressOverview> {
        val core = combine(
            progress.units, progress.observeWeights(), progress.observeTargetWeight(),
            progress.observeMeasurements(), progress.observePhotos()
        ) { u, w, t, m, p -> Core(u, w, t, m, p) }
        val others = combine(profiles.observeProfile(), workouts.observeHistory(), preferences.preferences, progress.observeGoals()) { p, h, f, g ->
            Other(p, h, f, g)
        }
        return combine(core, others) { c, o ->
            val profile = o.profile
            val history = o.history
            val prefs = o.prefs
            val goals = o.goals

            val stats = WeightStatsCalculator.compute(c.weights)
            val logged = stats.current?.weightKg
            val currentKg = logged ?: profile?.weightKg
            val age = profile?.birthYear?.let { currentYear() - it }
            val latest = MeasurementField.values().mapNotNull { f ->
                c.measurements.firstOrNull { it[f] != null }?.let { LatestMeasurement(f, it[f]!!, it.epochDay) }
            }
            ProgressOverview(
                units = c.units,
                heightCm = profile?.heightCm,
                weightStats = stats,
                currentWeightKg = currentKg,
                currentWeightFromProfile = logged == null && currentKg != null,
                targetWeightKg = c.target,
                bmi = BmiCalculator.compute(currentKg, profile?.heightCm, age),
                latestMeasurements = latest,
                totalWorkouts = history.size,
                weekStreak = WeekStreak.current(history.map { it.endedAt }, prefs.workoutDaysPerWeek, zone, System.currentTimeMillis()),
                latestPhotos = c.photos.take(6),
                photoCount = c.photos.size,
                activeGoalCount = goals.count { !it.isCompleted }
            )
        }.distinctUntilChanged()
    }
}

// =====================================================================================================================
// Milestones + timeline
// =====================================================================================================================

/** Keeps the milestone table equal to what the data says. Runs for as long as it is collected (viewModelScope). */
class SyncMilestonesUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val workouts: WorkoutRepository
) {
    suspend operator fun invoke() {
        combine(workouts.observeHistory(), progress.observeWeights(), progress.observeTargetWeight(), progress.observeGoals()) { h, w, t, g ->
            MilestoneEvaluator.evaluate(h.map { it.endedAt }, w, t, g)
        }
            .distinctUntilChanged()
            .collect { progress.replaceMilestones(it) }
    }
}

class ObserveTimelineUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val workouts: WorkoutRepository
) {
    operator fun invoke(): Flow<List<TimelineEvent>> {
        val a = combine(progress.observeWeights(), progress.observeMeasurements(), progress.observePhotos()) { w, m, p -> Triple(w, m, p) }
        val b = combine(progress.observeMilestones(), progress.observeGoals(), workouts.observePersonalRecords()) { ms, g, r -> Triple(ms, g, r) }
        return combine(a, b) { (w, m, p), (ms, g, r) ->
            val records = r.mapNotNull { e ->
                val max = e.records.maxWeight ?: return@mapNotNull null
                TimelineEvent.PersonalRecord(e.exercise.id, e.exercise.name, e.exercise.nameUr, max.weightKg, max.reps, max.achievedAt)
            }
            TimelineBuilder.build(w, m, p, ms, g, records)
        }
    }
}

// =====================================================================================================================
// Weight + measurements (parse -> validate -> save)
// =====================================================================================================================

class SaveWeightUseCase @Inject constructor(private val progress: ProgressRepository) {
    sealed interface Result {
        data class Saved(val id: Long) : Result
        object Empty : Result
        object NotANumber : Result
        object OutOfRange : Result
        object InvalidDate : Result
        object NoteTooLong : Result
        object Failed : Result
    }

    /** [text] is what the user typed, in [unit]. It is converted to kg once, here. */
    suspend operator fun invoke(id: Long, text: String, unit: WeightUnit, epochDay: Long, note: String?): Result {
        if (text.isBlank()) return Result.Empty
        val typed = NumberInput.parse(text) ?: return Result.NotANumber
        val kg = UnitConverter.displayToKg(typed, unit)
        if (!ProgressValidation.isValidWeightKg(kg)) return Result.OutOfRange
        if (!ProgressValidation.isValidDay(epochDay, NutritionDates.today())) return Result.InvalidDate
        if (!ProgressValidation.noteOk(note)) return Result.NoteTooLong
        val saved = progress.saveWeight(id, kg, epochDay, note)
        return if (saved > 0) Result.Saved(saved) else Result.Failed
    }
}

class SetTargetWeightUseCase @Inject constructor(private val progress: ProgressRepository) {
    sealed interface Result {
        object Saved : Result
        object Cleared : Result
        object NotANumber : Result
        object OutOfRange : Result
    }

    /** Blank clears the target. */
    suspend operator fun invoke(text: String, unit: WeightUnit): Result {
        if (text.isBlank()) { progress.setTargetWeight(null); return Result.Cleared }
        val typed = NumberInput.parse(text) ?: return Result.NotANumber
        val kg = UnitConverter.displayToKg(typed, unit)
        return if (progress.setTargetWeight(kg)) Result.Saved else Result.OutOfRange
    }
}

class SaveMeasurementUseCase @Inject constructor(private val progress: ProgressRepository) {
    sealed interface Result {
        data class Saved(val id: Long) : Result
        object NothingEntered : Result
        data class NotANumber(val field: MeasurementField) : Result
        data class OutOfRange(val field: MeasurementField) : Result
        object InvalidDate : Result
        object NoteTooLong : Result
        object Failed : Result
    }

    /** [inputs] are typed texts in [unit]; blank fields are simply not measured. */
    suspend operator fun invoke(id: Long, epochDay: Long, inputs: Map<MeasurementField, String>, unit: LengthUnit, note: String?): Result {
        val values = LinkedHashMap<MeasurementField, Float>()
        for (field in MeasurementField.values()) {
            val text = inputs[field] ?: continue
            if (text.isBlank()) continue
            val typed = NumberInput.parse(text) ?: return Result.NotANumber(field)
            val cm = UnitConverter.displayToCm(typed, unit)
            if (!ProgressValidation.isValidMeasurementCm(cm)) return Result.OutOfRange(field)
            values[field] = cm
        }
        if (values.isEmpty()) return Result.NothingEntered
        if (!ProgressValidation.isValidDay(epochDay, NutritionDates.today())) return Result.InvalidDate
        if (!ProgressValidation.noteOk(note)) return Result.NoteTooLong
        val saved = progress.saveMeasurement(MeasurementDraft(id, epochDay, values, note))
        return if (saved > 0) Result.Saved(saved) else Result.Failed
    }
}

// =====================================================================================================================
// Goals
// =====================================================================================================================

data class GoalItem(val goal: ProgressGoal, val progress: GoalProgress, val exercise: Exercise?)

data class StrengthChoice(val exercise: Exercise, val bestWeightKg: Float?)

data class GoalsData(
    val units: UnitPreferences,
    val active: List<GoalItem>,
    val completed: List<GoalItem>,
    /** Exercises the user has actually trained: only those can have a strength goal with real progress. */
    val strengthChoices: List<StrengthChoice>,
    val currentWeightKg: Float?,
    val latestWaistCm: Float?
)

class ObserveGoalsUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val workouts: WorkoutRepository
) {
    private data class Inputs(
        val units: UnitPreferences,
        val goals: List<ProgressGoal>,
        val weights: List<WeightEntry>,
        val measurements: List<BodyMeasurement>
    )

    operator fun invoke(zone: ZoneId = ZoneId.systemDefault()): Flow<GoalsData> {
        val a = combine(progress.units, progress.observeGoals(), progress.observeWeights(), progress.observeMeasurements()) { u, g, w, m ->
            Inputs(u, g, w, m)
        }
        val b = combine(workouts.observePersonalRecords(), workouts.observeHistory()) { r, h -> r to h }
        return combine(a, b) { x, (records, history) ->
            val goals = x.goals
            val weights = x.weights
            val measurements = x.measurements
            val currentKg = WeightStatsCalculator.compute(weights).current?.weightKg
            val waist = measurements.firstOrNull { it[MeasurementField.WAIST] != null }?.get(MeasurementField.WAIST)
            val bestByExercise = records.associate { it.exercise.id to it.records.maxWeight?.weightKg }
            val byId = records.associate { it.exercise.id to it.exercise }
            val sessionsThisWeek = TrainingStatsCalculator.compute(history.map { it.startedAt }, null, zone, System.currentTimeMillis(), 1).sessionsThisWeek
            val items = goals.map { g ->
                GoalItem(g, GoalCalculator.progress(g, currentKg, waist, g.exerciseId?.let { bestByExercise[it] }, sessionsThisWeek), g.exerciseId?.let { byId[it] })
            }
            GoalsData(
                units = x.units,
                active = items.filter { !it.goal.isCompleted },
                completed = items.filter { it.goal.isCompleted }.sortedByDescending { it.goal.completedAt },
                strengthChoices = records.filter { it.records.maxWeight != null }.map { StrengthChoice(it.exercise, it.records.maxWeight?.weightKg) },
                currentWeightKg = currentKg,
                latestWaistCm = waist
            )
        }
    }
}

class SaveGoalUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val workouts: WorkoutRepository
) {
    sealed interface Result {
        data class Saved(val id: Long) : Result
        object Invalid : Result
    }

    /**
     * [draft].startValue is ignored for a NEW goal: the baseline is taken from the user's real data right now (current
     * weight, latest waist, best weight lifted), so progress is always measured from where they actually started.
     */
    suspend operator fun invoke(draft: GoalDraft): Result {
        val start = if (draft.id != 0L) draft.startValue else when (draft.type) {
            GoalType.TARGET_WEIGHT -> WeightStatsCalculator.compute(progress.observeWeights().first()).current?.weightKg
            GoalType.WAIST -> progress.observeMeasurements().first().firstOrNull { it[MeasurementField.WAIST] != null }?.get(MeasurementField.WAIST)
            GoalType.STRENGTH -> workouts.observePersonalRecords().first().firstOrNull { it.exercise.id == draft.exerciseId }?.records?.maxWeight?.weightKg ?: 0f
            else -> null
        }
        val id = progress.saveGoal(draft.copy(startValue = start))
        return if (id > 0) Result.Saved(id) else Result.Invalid
    }
}

// =====================================================================================================================
// Before / after photo comparison
// =====================================================================================================================

data class PhotoSnapshot(
    val photo: ProgressPhoto,
    /** Closest weigh-in within 14 days of the photo, with its own date. */
    val weight: WeightEntry?
)

data class ComparisonRow(val field: MeasurementField, val before: Pair<Long, Float>?, val after: Pair<Long, Float>?) {
    val deltaCm: Float? get() = if (before != null && after != null) after.second - before.second else null
}

data class PhotoComparison(
    val earlier: PhotoSnapshot,
    val later: PhotoSnapshot,
    val weightChangeKg: Float?,
    val rows: List<ComparisonRow>,
    val daysBetween: Long
)

class ObservePhotoComparisonUseCase @Inject constructor(private val progress: ProgressRepository) {
    /** Returns null when a photo no longer exists. The two photos are ordered by date, whatever order they were picked in. */
    operator fun invoke(firstId: Long, secondId: Long): Flow<PhotoComparison?> =
        combine(progress.observePhotos(), progress.observeWeights(), progress.observeMeasurements()) { photos, weights, measurements ->
            val a = photos.firstOrNull { it.id == firstId }
            val b = photos.firstOrNull { it.id == secondId }
            if (a == null || b == null) return@combine null
            val (earlier, later) = if (compareValuesBy(a, b, { it.takenAt }, { it.id }) <= 0) a to b else b to a
            val e = PhotoSnapshot(earlier, NearestRecord.weight(weights, earlier.epochDay))
            val l = PhotoSnapshot(later, NearestRecord.weight(weights, later.epochDay))
            val rows = MeasurementField.values().mapNotNull { f ->
                val x = NearestRecord.measurement(measurements, f, earlier.epochDay)
                val y = NearestRecord.measurement(measurements, f, later.epochDay)
                if (x == null && y == null) null else ComparisonRow(f, x, y)
            }
            PhotoComparison(
                e, l,
                if (e.weight != null && l.weight != null && e.weight.id != l.weight.id) l.weight.weightKg - e.weight.weightKg else null,
                rows,
                later.epochDay - earlier.epochDay
            )
        }

    fun observeNote(earlierId: Long, laterId: Long): Flow<String?> = progress.observeComparisonNote(earlierId, laterId)
}

// =====================================================================================================================
// PDF report data
// =====================================================================================================================

data class ReportProfile(val name: String?, val gender: String?, val ageYears: Int?, val heightCm: Float?)

data class ReportData(
    val generatedAt: Long,
    val request: ReportRequest,
    /** Resolved period (for "all time" the first day that has data). */
    val fromEpochDay: Long,
    val toEpochDay: Long,
    val units: UnitPreferences,
    val profile: ReportProfile?,
    val targetWeightKg: Float?,
    val allTimeStartWeight: WeightEntry?,
    val weights: List<WeightEntry>,
    val weightSummary: PeriodWeightSummary,
    val measurements: List<BodyMeasurement>,
    val workoutSummary: WorkoutSummary,
    val weeklySessions: List<Int>,
    val nutritionDays: List<DailyNutritionPoint>,
    val nutritionSummary: NutritionSummary,
    val calorieTarget: Int?,
    val proteinTarget: Int?,
    /** ONLY the photos the user explicitly ticked, and only when the photo section is on. */
    val photos: List<ProgressPhoto>
)

class BuildReportDataUseCase @Inject constructor(
    private val progress: ProgressRepository,
    private val profiles: UserProfileRepository,
    private val workouts: WorkoutRepository,
    private val nutrition: NutritionRepository
) {
    suspend operator fun invoke(request: ReportRequest, zone: ZoneId = ZoneId.systemDefault()): ReportData {
        val allWeights = progress.observeWeights().first()
        val allMeasurements = progress.observeMeasurements().first()
        val history = workouts.observeHistory().first()
        val photos = progress.observePhotos().first()
        val profile = profiles.observeProfile().first()
        val sections = request.sections
        val to = request.toEpochDay

        // "All time" starts at the first day that has any data.
        val firstDataDay = listOfNotNull(
            allWeights.minOfOrNull { it.epochDay },
            allMeasurements.minOfOrNull { it.epochDay },
            history.minOfOrNull { NutritionDates.epochDayOf(it.endedAt, zone) }
        ).minOrNull()
        val from = request.fromEpochDay ?: firstDataDay ?: to

        val weights = allWeights.filter { ReportMath.inPeriod(it.epochDay, from, to) }.sortedWith(compareBy({ it.measuredAt }, { it.id }))
        val measurements = allMeasurements.filter { ReportMath.inPeriod(it.epochDay, from, to) }.sortedWith(compareBy({ it.measuredAt }, { it.id }))

        // Nutrition: at most the last 90 days of the period keeps the query and the report small.
        val nutritionFrom = maxOf(from, to - 89)
        val mealEntries = if (ReportSection.NUTRITION in sections) nutrition.observeMealEntries(nutritionFrom, to).first() else emptyList()
        val nutritionDays = if (ReportSection.NUTRITION in sections) ChartBuilder.nutritionDaily(mealEntries, nutritionFrom, to, zone) else emptyList()
        val target = if (ReportSection.NUTRITION in sections) nutrition.observeTarget().first() else null

        val weeks = ((to - from + 1) / 7).toInt().coerceIn(1, 26)
        val weekly = TrainingStatsCalculator.compute(
            history.filter { ReportMath.inPeriod(NutritionDates.epochDayOf(it.endedAt, zone), from, to) }.map { it.endedAt },
            null, zone, NutritionDates.endMillis(to, zone), weeks
        ).weeks.map { it.sessions }

        val chosenPhotos = if (ReportSection.PHOTOS in sections) photos.filter { it.id in request.photoIds && it.fileExists } else emptyList()

        return ReportData(
            generatedAt = System.currentTimeMillis(),
            request = request,
            fromEpochDay = from,
            toEpochDay = to,
            units = progress.units.first(),
            profile = if (ReportSection.PROFILE in sections && profile != null) {
                ReportProfile(profile.name.takeIf { it.isNotBlank() }, profile.gender, profile.birthYear?.let { currentYear() - it }, profile.heightCm)
            } else null,
            targetWeightKg = progress.observeTargetWeight().first(),
            allTimeStartWeight = WeightStatsCalculator.compute(allWeights).start,
            weights = weights,
            weightSummary = ReportMath.weightSummary(allWeights, from, to),
            measurements = measurements,
            workoutSummary = ReportMath.workoutSummary(history, from, to, zone),
            weeklySessions = weekly,
            nutritionDays = nutritionDays,
            nutritionSummary = ReportMath.nutritionSummary(nutritionDays),
            calorieTarget = target?.calories,
            proteinTarget = target?.proteinG,
            photos = chosenPhotos
        )
    }
}
