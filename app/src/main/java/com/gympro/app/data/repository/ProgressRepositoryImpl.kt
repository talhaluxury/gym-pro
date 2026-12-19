package com.gympro.app.data.repository

import androidx.room.withTransaction
import com.gympro.app.data.local.dao.BodyMeasurementDao
import com.gympro.app.data.local.dao.ProgressComparisonDao
import com.gympro.app.data.local.dao.ProgressGoalDao
import com.gympro.app.data.local.dao.ProgressMilestoneDao
import com.gympro.app.data.local.dao.ProgressPhotoDao
import com.gympro.app.data.local.dao.UserProfileDao
import com.gympro.app.data.local.dao.WeightEntryDao
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.data.local.entity.BodyMeasurementEntity
import com.gympro.app.data.local.entity.ProgressComparisonEntity
import com.gympro.app.data.local.entity.ProgressGoalEntity
import com.gympro.app.data.local.entity.ProgressMilestoneEntity
import com.gympro.app.data.local.entity.ProgressPhotoEntity
import com.gympro.app.data.local.entity.WeightEntryEntity
import com.gympro.app.data.storage.ProgressPhotoStore
import com.gympro.app.domain.logic.BackupComparison
import com.gympro.app.domain.logic.BackupPhoto
import com.gympro.app.domain.logic.MilestoneEvaluator
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.logic.ProgressBackupManifest
import com.gympro.app.domain.logic.ProgressValidation
import com.gympro.app.domain.model.AddPhotoResult
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.CaptureTarget
import com.gympro.app.domain.model.GoalDraft
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementDraft
import com.gympro.app.domain.model.MilestoneDraft
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressMilestone
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.UnitPreferences
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.repository.ProgressRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProgressRepositoryImpl @Inject constructor(
    private val db: GymProDatabase,
    private val weights: WeightEntryDao,
    private val measurements: BodyMeasurementDao,
    private val photos: ProgressPhotoDao,
    private val comparisons: ProgressComparisonDao,
    private val goals: ProgressGoalDao,
    private val milestones: ProgressMilestoneDao,
    private val profiles: UserProfileDao,
    private val settings: SettingsDataStore,
    private val photoStore: ProgressPhotoStore
) : ProgressRepository {

    // ---- units ----
    override val units: Flow<UnitPreferences> =
        combine(settings.weightUnit, settings.lengthUnit) { w, l -> UnitPreferences(WeightUnit.from(w), LengthUnit.from(l)) }
            .distinctUntilChanged()

    override suspend fun setWeightUnit(unit: WeightUnit) = settings.setWeightUnit(unit.name)
    override suspend fun setLengthUnit(unit: LengthUnit) = settings.setLengthUnit(unit.name)

    // ---- weight ----
    override fun observeWeights(): Flow<List<WeightEntry>> = weights.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getWeight(id: Long): WeightEntry? = weights.getById(id)?.toDomain()

    override suspend fun saveWeight(id: Long, weightKg: Float, epochDay: Long, note: String?): Long {
        val today = NutritionDates.today()
        if (!ProgressValidation.isValidWeightKg(weightKg) || !ProgressValidation.isValidDay(epochDay, today) || !ProgressValidation.noteOk(note)) return 0L
        val clean = ProgressValidation.cleanNote(note)
        val now = System.currentTimeMillis()
        val savedId = db.withTransaction {
            if (id == 0L) {
                weights.insert(WeightEntryEntity(measuredAt = NutritionDates.momentFor(epochDay, now), weightKg = weightKg, note = clean, createdAt = now))
            } else {
                val existing = weights.getById(id) ?: return@withTransaction 0L
                // Keep the time of day when only the weight changed; move to a new day otherwise.
                val at = if (NutritionDates.epochDayOf(existing.measuredAt) == epochDay) existing.measuredAt else NutritionDates.momentFor(epochDay, now)
                weights.update(existing.copy(measuredAt = at, weightKg = weightKg, note = clean))
                id
            }
        }
        if (savedId != 0L) syncProfileWeight()
        return savedId
    }

    override suspend fun deleteWeight(id: Long) {
        weights.deleteById(id)
        syncProfileWeight()
    }

    /** The profile's weight (shown on Home / Profile and used by the nutrition calculator) follows the newest weigh-in. */
    private suspend fun syncProfileWeight() {
        val latest = weights.getLatest() ?: return
        val profile = profiles.observeProfile().first() ?: return
        if (profile.weightKg != latest.weightKg) profiles.update(profile.copy(weightKg = latest.weightKg))
    }

    override fun observeTargetWeight(): Flow<Float?> = settings.targetWeightKg

    override suspend fun setTargetWeight(kg: Float?): Boolean {
        if (kg != null && !ProgressValidation.isValidWeightKg(kg)) return false
        settings.setTargetWeightKg(kg)
        if (kg != null) {
            db.withTransaction {
                val active = goals.getActiveOfType(GoalType.TARGET_WEIGHT.name)
                if (active != null) {
                    goals.update(active.copy(targetValue = kg))
                } else {
                    val start = weights.getLatest()?.weightKg ?: profiles.observeProfile().first()?.weightKg
                    // Blank title = "use the localized default name for this goal type".
                    goals.insert(ProgressGoalEntity(type = GoalType.TARGET_WEIGHT.name, title = "", startValue = start, targetValue = kg))
                }
            }
        }
        return true
    }

    // ---- measurements ----
    override fun observeMeasurements(): Flow<List<BodyMeasurement>> = measurements.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getMeasurement(id: Long): BodyMeasurement? = measurements.getById(id)?.toDomain()

    override suspend fun saveMeasurement(draft: MeasurementDraft): Long {
        val today = NutritionDates.today()
        if (draft.values.isEmpty() || draft.values.values.any { !ProgressValidation.isValidMeasurementCm(it) }) return 0L
        if (!ProgressValidation.isValidDay(draft.epochDay, today) || !ProgressValidation.noteOk(draft.note)) return 0L
        val clean = ProgressValidation.cleanNote(draft.note)
        val now = System.currentTimeMillis()
        return db.withTransaction {
            if (draft.id == 0L) {
                measurements.insert(
                    BodyMeasurementEntity(measuredAt = 0).withValues(NutritionDates.momentFor(draft.epochDay, now), draft.values, clean)
                )
            } else {
                val existing = measurements.getById(draft.id) ?: return@withTransaction 0L
                val at = if (NutritionDates.epochDayOf(existing.measuredAt) == draft.epochDay) existing.measuredAt else NutritionDates.momentFor(draft.epochDay, now)
                measurements.update(existing.withValues(at, draft.values, clean))
                draft.id
            }
        }
    }

    override suspend fun deleteMeasurement(id: Long) = measurements.deleteById(id)

    // ---- photos ----
    private fun ProgressPhotoEntity.toDomain(): ProgressPhoto {
        val file = photoStore.absolute(uri)
        return ProgressPhoto(id, NutritionDates.epochDayOf(takenAt), takenAt, note, file.path, file.exists(), widthPx, heightPx)
    }

    override fun observePhotos(): Flow<List<ProgressPhoto>> =
        photos.observeAll().map { list -> list.map { it.toDomain() } }.flowOn(Dispatchers.IO)

    override suspend fun getPhoto(id: Long): ProgressPhoto? = photos.getById(id)?.toDomain()

    override suspend fun addPhotoFromUri(uri: String, epochDay: Long, note: String?): AddPhotoResult {
        if (!validPhotoInput(epochDay, note)) return AddPhotoResult.Failed
        val staged = photoStore.stageFromUri(android.net.Uri.parse(uri)) ?: return AddPhotoResult.Failed
        return saveStaged(staged, epochDay, note)
    }

    override fun createCaptureTarget(): CaptureTarget = photoStore.createCaptureTarget()

    override suspend fun addCapturedPhoto(captureId: String, epochDay: Long, note: String?): AddPhotoResult {
        if (!validPhotoInput(epochDay, note)) {
            photoStore.discardCapture(captureId)
            return AddPhotoResult.Failed
        }
        val staged = photoStore.stageFromCapture(captureId) ?: return AddPhotoResult.Failed
        return saveStaged(staged, epochDay, note)
    }

    override fun discardCapture(captureId: String) = photoStore.discardCapture(captureId)

    private fun validPhotoInput(epochDay: Long, note: String?) =
        ProgressValidation.isValidDay(epochDay, NutritionDates.today()) && ProgressValidation.noteOk(note)

    private suspend fun saveStaged(staged: ProgressPhotoStore.Staged, epochDay: Long, note: String?): AddPhotoResult {
        val duplicate = photos.getByHash(staged.hash)
        if (duplicate != null) {
            photoStore.discard(staged)
            return AddPhotoResult.Duplicate(duplicate.id)
        }
        val relative = photoStore.commit(staged) ?: run { photoStore.discard(staged); return AddPhotoResult.Failed }
        val now = System.currentTimeMillis()
        return try {
            val id = photos.insert(
                ProgressPhotoEntity(
                    uri = relative,
                    takenAt = NutritionDates.momentFor(epochDay, now),
                    note = ProgressValidation.cleanNote(note),
                    contentHash = staged.hash,
                    widthPx = staged.width,
                    heightPx = staged.height,
                    createdAt = now
                )
            )
            AddPhotoResult.Added(id)
        } catch (t: Throwable) {
            photoStore.delete(relative) // never leave an unreferenced private file behind
            AddPhotoResult.Failed
        }
    }

    override suspend fun updatePhoto(id: Long, epochDay: Long, note: String?): Boolean {
        if (!validPhotoInput(epochDay, note)) return false
        val existing = photos.getById(id) ?: return false
        val now = System.currentTimeMillis()
        val at = if (NutritionDates.epochDayOf(existing.takenAt) == epochDay) existing.takenAt else NutritionDates.momentFor(epochDay, now)
        photos.update(existing.copy(takenAt = at, note = ProgressValidation.cleanNote(note)))
        return true
    }

    override suspend fun deletePhoto(id: Long) {
        val existing = photos.getById(id) ?: return
        photos.deleteById(id) // comparison notes of this photo are removed by the foreign key (ON DELETE CASCADE)
        photoStore.delete(existing.uri)
    }

    // ---- before / after notes ----
    override fun observeComparisonNote(beforePhotoId: Long, afterPhotoId: Long): Flow<String?> =
        comparisons.observePair(beforePhotoId, afterPhotoId).map { it?.note }

    override suspend fun saveComparisonNote(beforePhotoId: Long, afterPhotoId: Long, note: String?) {
        if (!ProgressValidation.noteOk(note)) return
        val clean = ProgressValidation.cleanNote(note)
        val existing = comparisons.getPair(beforePhotoId, afterPhotoId)
        when {
            existing == null && clean == null -> Unit
            existing != null && clean == null -> comparisons.deleteById(existing.id)
            existing != null -> comparisons.upsert(existing.copy(note = clean, updatedAt = System.currentTimeMillis()))
            else -> {
                // Both photos must still exist (foreign keys).
                if (photos.getById(beforePhotoId) != null && photos.getById(afterPhotoId) != null) {
                    comparisons.upsert(ProgressComparisonEntity(beforePhotoId = beforePhotoId, afterPhotoId = afterPhotoId, note = clean))
                }
            }
        }
    }

    // ---- goals ----
    override fun observeGoals(): Flow<List<ProgressGoal>> = goals.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveGoal(draft: GoalDraft): Long {
        val title = draft.title.trim()
        if (title.length > ProgressValidation.MAX_TITLE_LENGTH || !ProgressValidation.noteOk(draft.note)) return 0L
        val target = draft.targetValue
        val valid = when (draft.type) {
            GoalType.TARGET_WEIGHT -> target != null && ProgressValidation.isValidWeightKg(target)
            GoalType.WAIST -> target != null && ProgressValidation.isValidMeasurementCm(target)
            GoalType.STRENGTH -> target != null && target > 0f && target <= ProgressValidation.MAX_STRENGTH_KG && draft.exerciseId != null
            GoalType.WORKOUT_CONSISTENCY -> target != null && target >= 1f && target <= ProgressValidation.MAX_SESSIONS_PER_WEEK
            GoalType.GENERAL -> title.isNotEmpty()
        }
        if (!valid) return 0L
        val start = draft.startValue
        if (start != null && (start.isNaN() || start.isInfinite() || start < 0f)) return 0L
        if (draft.targetEpochDay != null && draft.targetEpochDay < NutritionDates.today() - 1) return 0L

        val id = db.withTransaction {
            if (draft.id == 0L) {
                goals.insert(
                    ProgressGoalEntity(
                        type = draft.type.name, title = title, startValue = start, targetValue = target,
                        exerciseId = if (draft.type == GoalType.STRENGTH) draft.exerciseId else null,
                        targetEpochDay = draft.targetEpochDay, note = ProgressValidation.cleanNote(draft.note)
                    )
                )
            } else {
                val existing = goals.getById(draft.id) ?: return@withTransaction 0L
                goals.update(
                    existing.copy(
                        title = title, targetValue = target, startValue = start ?: existing.startValue,
                        exerciseId = if (existing.type == GoalType.STRENGTH.name) draft.exerciseId ?: existing.exerciseId else null,
                        targetEpochDay = draft.targetEpochDay, note = ProgressValidation.cleanNote(draft.note)
                    )
                )
                draft.id
            }
        }
        // The target weight lives in one place (settings); a weight goal keeps it in sync.
        if (id != 0L && draft.type == GoalType.TARGET_WEIGHT && target != null) settings.setTargetWeightKg(target)
        return id
    }

    override suspend fun setGoalCompleted(id: Long, completed: Boolean) {
        val existing = goals.getById(id) ?: return
        goals.update(existing.copy(isCompleted = completed, completedAt = if (completed) System.currentTimeMillis() else null))
    }

    override suspend fun deleteGoal(id: Long) = goals.deleteById(id)

    // ---- milestones ----
    override fun observeMilestones(): Flow<List<ProgressMilestone>> = milestones.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun replaceMilestones(desired: List<MilestoneDraft>) {
        db.withTransaction {
            val diff = MilestoneEvaluator.diff(milestones.getAll().map { it.toDomain() }, desired)
            if (diff.isEmpty) return@withTransaction
            diff.deleteIds.forEach { milestones.deleteById(it) }
            diff.update.forEach { (old, d) ->
                milestones.update(
                    ProgressMilestoneEntity(old.id, d.key, d.type.name, d.value, d.achievedAt, d.goalId)
                )
            }
            diff.insert.forEach { d ->
                milestones.insert(ProgressMilestoneEntity(milestoneKey = d.key, type = d.type.name, value = d.value, achievedAt = d.achievedAt, goalId = d.goalId))
            }
        }
    }

    // ---- backup preparation ----
    override suspend fun buildBackupManifest(): String {
        val photoRows = photos.getAll()
        val backupPhotos = photoRows.map {
            BackupPhoto(it.id, it.uri, it.contentHash, it.takenAt, it.createdAt, it.note, it.widthPx, it.heightPx, photoStore.exists(it.uri))
        }
        return ProgressBackupManifest.build(
            exportedAt = System.currentTimeMillis(),
            databaseVersion = DB_VERSION,
            targetWeightKg = settings.targetWeightKg.first(),
            weights = weights.getAll().map { it.toDomain() },
            measurements = measurements.getAll().map { it.toDomain() },
            photos = backupPhotos,
            comparisons = comparisons.getAll().map { BackupComparison(it.beforePhotoId, it.afterPhotoId, it.note) },
            goals = goals.getAll().map { it.toDomain() }
        )
    }

    private companion object { const val DB_VERSION = 4 }
}
