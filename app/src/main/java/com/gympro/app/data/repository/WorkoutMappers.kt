package com.gympro.app.data.repository

import com.gympro.app.data.local.entity.*
import com.gympro.app.domain.model.*

private fun String?.lines(): List<String> = this?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

fun ExerciseEntity.toDomain() = Exercise(
    id = id, slug = slug, name = name, nameUr = nameUr, muscleGroup = muscleGroup,
    secondaryMuscles = secondaryMuscles?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList(),
    equipment = equipment, difficulty = difficulty,
    instructions = instructions.lines(), formGuidance = formGuidance.lines(), commonMistakes = commonMistakes.lines(),
    recommendedSets = recommendedSets, recommendedReps = recommendedReps, restSeconds = restSeconds,
    trackingType = TrackingType.from(trackingType), mediaUri = mediaUri, isCustom = isCustom
)

fun WorkoutSetEntity.toDomain() = SessionSet(
    id = id, exerciseId = exerciseId, exerciseOrder = exerciseOrder, setNumber = setNumber,
    targetReps = targetReps, targetWeightKg = targetWeightKg, reps = reps, weightKg = weightKg,
    durationSec = durationSec, isCompleted = isCompleted, isSkipped = isSkipped, restSeconds = restSeconds
)

fun WorkoutHistoryEntity.toDomain() = HistoryItem(
    sessionId = sessionId, name = name, startedAt = startedAt, endedAt = endedAt, durationSec = durationSec,
    exercisesCompleted = exercisesCompleted, totalSets = totalSets, totalReps = totalReps, totalVolumeKg = totalVolumeKg
)

fun ScheduledWorkoutEntity.toDomain() = ScheduledWorkout(
    id = id, epochDay = epochDay, planId = planId, dayIndex = dayIndex, title = title,
    source = if (source == ScheduleSource.PROGRAM.name) ScheduleSource.PROGRAM else ScheduleSource.MANUAL,
    sessionId = sessionId, reminderMinutes = reminderMinutes, note = note
)
