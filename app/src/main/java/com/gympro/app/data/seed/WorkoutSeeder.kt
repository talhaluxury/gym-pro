package com.gympro.app.data.seed

import androidx.room.withTransaction
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.ExerciseEntity
import com.gympro.app.data.local.entity.PlanExerciseEntity
import com.gympro.app.data.local.entity.WorkoutDayEntity
import com.gympro.app.data.local.entity.WorkoutPlanEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads the built-in exercise library and programs into Room on first launch (and after the v1 -> v2 migration).
 * Idempotent: rows are keyed by slug, so it can run on every start without creating duplicates and never touches
 * anything the user created or edited.
 */
@Singleton
class WorkoutSeeder @Inject constructor(private val db: GymProDatabase) {
    private val mutex = Mutex()

    suspend fun seedIfNeeded() = mutex.withLock {
        db.withTransaction {
            val exerciseDao = db.exerciseDao()
            val planDao = db.workoutPlanDao()

            val knownExercises = exerciseDao.getAll().mapNotNull { e -> e.slug?.let { it to e.id } }.toMap().toMutableMap()
            val missing = EXERCISE_SEED.filter { it.slug !in knownExercises }
            if (missing.isNotEmpty()) {
                exerciseDao.insertAll(missing.map { it.toEntity() })
                exerciseDao.getAll().forEach { e -> e.slug?.let { knownExercises[it] = e.id } }
            }

            val knownPlans = planDao.allSlugs().toSet()
            for (program in PROGRAM_SEED) {
                if (program.slug in knownPlans) continue
                val planId = planDao.insert(
                    WorkoutPlanEntity(
                        name = program.name, description = program.description, difficulty = program.difficulty,
                        isCustom = false, slug = program.slug, goal = program.goal
                    )
                )
                val byIndex = program.days.associateBy { it.dayIndex }
                db.workoutDayDao().insertAll(
                    (0..6).map { index ->
                        val d = byIndex[index]
                        if (d == null || d.items.isEmpty()) WorkoutDayEntity(planId = planId, dayIndex = index, name = "Rest", isRest = true)
                        else WorkoutDayEntity(planId = planId, dayIndex = index, name = d.name, isRest = false)
                    }
                )
                db.planExerciseDao().insertAll(
                    program.days.flatMap { d ->
                        d.items.mapIndexedNotNull { order, item ->
                            val exerciseId = knownExercises[item.slug] ?: return@mapIndexedNotNull null
                            PlanExerciseEntity(
                                planId = planId, exerciseId = exerciseId, dayIndex = d.dayIndex, orderIndex = order,
                                targetSets = item.sets, targetReps = item.reps, restSeconds = item.rest
                            )
                        }
                    }
                )
            }
        }
    }
}

internal fun SeedExercise.toEntity() = ExerciseEntity(
    name = name, muscleGroup = group, equipment = equipment, difficulty = difficulty,
    instructions = steps.replace("|", "\n"), isCustom = false,
    slug = slug, nameUr = nameUr, secondaryMuscles = secondary.ifBlank { null },
    formGuidance = form.replace("|", "\n"), commonMistakes = mistakes.replace("|", "\n"),
    recommendedSets = sets, recommendedReps = reps, restSeconds = rest, trackingType = tracking
)
