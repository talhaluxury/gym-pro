package com.gympro.app.data.repository

import com.gympro.app.data.local.entity.BodyMeasurementEntity
import com.gympro.app.data.local.entity.ProgressGoalEntity
import com.gympro.app.data.local.entity.ProgressMilestoneEntity
import com.gympro.app.data.local.entity.WeightEntryEntity
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.MilestoneType
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.ProgressMilestone
import com.gympro.app.domain.model.WeightEntry

fun WeightEntryEntity.toDomain() = WeightEntry(id, NutritionDates.epochDayOf(measuredAt), measuredAt, weightKg, note)

/** Legacy single-arm / single-thigh values (Agent 1 columns) are shown for a side that has no value of its own. */
fun BodyMeasurementEntity.toDomain(): BodyMeasurement {
    val map = LinkedHashMap<MeasurementField, Float>()
    fun put(field: MeasurementField, value: Float?) { if (value != null) map[field] = value }
    put(MeasurementField.CHEST, chestCm)
    put(MeasurementField.WAIST, waistCm)
    put(MeasurementField.HIPS, hipsCm)
    put(MeasurementField.LEFT_ARM, leftArmCm ?: armCm)
    put(MeasurementField.RIGHT_ARM, rightArmCm ?: armCm)
    put(MeasurementField.LEFT_THIGH, leftThighCm ?: thighCm)
    put(MeasurementField.RIGHT_THIGH, rightThighCm ?: thighCm)
    put(MeasurementField.LEFT_CALF, leftCalfCm)
    put(MeasurementField.RIGHT_CALF, rightCalfCm)
    put(MeasurementField.NECK, neckCm)
    put(MeasurementField.SHOULDERS, shouldersCm)
    return BodyMeasurement(id, NutritionDates.epochDayOf(measuredAt), measuredAt, map, note)
}

/**
 * Writes every field from [values]. The legacy arm / thigh columns are cleared because their value now lives in the side
 * columns; Agent 1's body-fat column is preserved untouched.
 */
fun BodyMeasurementEntity.withValues(measuredAt: Long, values: Map<MeasurementField, Float>, note: String?) = copy(
    measuredAt = measuredAt,
    weightKg = null,
    chestCm = values[MeasurementField.CHEST],
    waistCm = values[MeasurementField.WAIST],
    hipsCm = values[MeasurementField.HIPS],
    armCm = null,
    thighCm = null,
    leftArmCm = values[MeasurementField.LEFT_ARM],
    rightArmCm = values[MeasurementField.RIGHT_ARM],
    leftThighCm = values[MeasurementField.LEFT_THIGH],
    rightThighCm = values[MeasurementField.RIGHT_THIGH],
    leftCalfCm = values[MeasurementField.LEFT_CALF],
    rightCalfCm = values[MeasurementField.RIGHT_CALF],
    neckCm = values[MeasurementField.NECK],
    shouldersCm = values[MeasurementField.SHOULDERS],
    note = note
)

fun ProgressGoalEntity.toDomain() = ProgressGoal(
    id, GoalType.from(type), title, startValue, targetValue, exerciseId, targetEpochDay, note, isCompleted, completedAt, createdAt
)

fun ProgressMilestoneEntity.toDomain() = ProgressMilestone(id, milestoneKey, MilestoneType.from(type), value, achievedAt, goalId)
