package com.gympro.app.domain.repository

import com.gympro.app.domain.model.AddPhotoResult
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.CaptureTarget
import com.gympro.app.domain.model.GoalDraft
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementDraft
import com.gympro.app.domain.model.MilestoneDraft
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressMilestone
import com.gympro.app.domain.model.ProgressPhoto
import com.gympro.app.domain.model.UnitPreferences
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightUnit
import kotlinx.coroutines.flow.Flow

/**
 * Everything about body progress. Local only (Room + app-private files + DataStore): nothing here uploads anything.
 * A "day" is a calendar day (LocalDate.toEpochDay) in the device time zone.
 */
interface ProgressRepository {
    // ---- display units (stored values are always kg / cm) ----
    val units: Flow<UnitPreferences>
    suspend fun setWeightUnit(unit: WeightUnit)
    suspend fun setLengthUnit(unit: LengthUnit)

    // ---- weight ----
    /** Newest first. */
    fun observeWeights(): Flow<List<WeightEntry>>
    suspend fun getWeight(id: Long): WeightEntry?
    /** Creates (id == 0) or updates a weigh-in. Returns the id, or 0 when the weight/date/note is invalid. */
    suspend fun saveWeight(id: Long, weightKg: Float, epochDay: Long, note: String?): Long
    suspend fun deleteWeight(id: Long)
    fun observeTargetWeight(): Flow<Float?>
    /** Sets (or with null clears) the target weight everywhere it is used. Returns false for an invalid value. */
    suspend fun setTargetWeight(kg: Float?): Boolean

    // ---- measurements ----
    /** Newest first. */
    fun observeMeasurements(): Flow<List<BodyMeasurement>>
    suspend fun getMeasurement(id: Long): BodyMeasurement?
    /** Returns the id, or 0 when nothing was measured or a value is out of range. */
    suspend fun saveMeasurement(draft: MeasurementDraft): Long
    suspend fun deleteMeasurement(id: Long)

    // ---- photos (private, app storage only) ----
    /** Newest first. */
    fun observePhotos(): Flow<List<ProgressPhoto>>
    suspend fun getPhoto(id: Long): ProgressPhoto?
    /** Copies a picked image (photo picker / gallery URI) into private storage once. */
    suspend fun addPhotoFromUri(uri: String, epochDay: Long, note: String?): AddPhotoResult
    fun createCaptureTarget(): CaptureTarget
    suspend fun addCapturedPhoto(captureId: String, epochDay: Long, note: String?): AddPhotoResult
    fun discardCapture(captureId: String)
    suspend fun updatePhoto(id: Long, epochDay: Long, note: String?): Boolean
    suspend fun deletePhoto(id: Long)

    // ---- before / after notes ----
    fun observeComparisonNote(beforePhotoId: Long, afterPhotoId: Long): Flow<String?>
    suspend fun saveComparisonNote(beforePhotoId: Long, afterPhotoId: Long, note: String?)

    // ---- goals ----
    fun observeGoals(): Flow<List<ProgressGoal>>
    /** Returns the id, or 0 when the draft is invalid. */
    suspend fun saveGoal(draft: GoalDraft): Long
    suspend fun setGoalCompleted(id: Long, completed: Boolean)
    suspend fun deleteGoal(id: Long)

    // ---- milestones ----
    fun observeMilestones(): Flow<List<ProgressMilestone>>
    /** Makes the milestone table equal to [desired] (insert / update / delete only what differs). */
    suspend fun replaceMilestones(desired: List<MilestoneDraft>)

    // ---- backup preparation ----
    /**
     * A JSON description of all progress data and its photo files (relative paths + SHA-256). It is only built when
     * asked for, kept on the device, and never uploaded. See ProgressBackupManifest.
     */
    suspend fun buildBackupManifest(): String
}
