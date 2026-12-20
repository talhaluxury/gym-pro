package com.gympro.app.domain.logic

import com.gympro.app.domain.model.Exercise

data class MuscleExerciseHit(val exercise: Exercise, val isPrimary: Boolean)

/** Finds the library exercises that train a muscle, grouped beginner -> intermediate -> advanced. */
object MuscleExercises {
    fun forMuscle(muscle: BodyMuscle, exercises: List<Exercise>): Map<String, List<MuscleExerciseHit>> {
        val hits = exercises.mapNotNull { ex ->
            val inv = MuscleAnatomy.involvement(ex.slug, ex.muscleGroup, ex.secondaryMuscles)
            when {
                muscle in inv.primary -> MuscleExerciseHit(ex, true)
                muscle in inv.secondary -> MuscleExerciseHit(ex, false)
                else -> null
            }
        }
        val order = compareByDescending<MuscleExerciseHit> { it.isPrimary }.thenBy { it.exercise.name.lowercase() }
        return DIFFICULTY_ORDER
            .associateWith { level -> hits.filter { it.exercise.difficulty == level }.sortedWith(order) }
            .filterValues { it.isNotEmpty() }
    }
}
