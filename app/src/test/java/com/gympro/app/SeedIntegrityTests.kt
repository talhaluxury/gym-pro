package com.gympro.app

import com.gympro.app.data.seed.EXERCISE_SEED
import com.gympro.app.data.seed.PROGRAM_SEED
import com.gympro.app.presentation.screens.MuscleGroup
import org.junit.Assert.*
import org.junit.Test

class SeedIntegrityTest {
    @Test fun exerciseSlugsAreUnique() =
        assertEquals(EXERCISE_SEED.size, EXERCISE_SEED.map { it.slug }.toSet().size)

    @Test fun everyExerciseIsFullyDocumented() {
        EXERCISE_SEED.forEach {
            assertTrue("${it.slug} Urdu name", it.nameUr.isNotBlank())
            assertTrue("${it.slug} steps", it.steps.split("|").size >= 3)
            assertTrue("${it.slug} form", it.form.isNotBlank())
            assertTrue("${it.slug} mistakes", it.mistakes.isNotBlank())
            assertTrue("${it.slug} sets", it.sets >= 1)
            assertTrue("${it.slug} difficulty", it.difficulty in listOf("BEGINNER", "INTERMEDIATE", "ADVANCED"))
            assertTrue("${it.slug} tracking", it.tracking in listOf("WEIGHT_REPS", "BODYWEIGHT_REPS", "DURATION"))
        }
    }

    @Test fun allTenMuscleGroupsHaveExercises() {
        assertEquals(10, MuscleGroup.values().size)
        MuscleGroup.values().forEach { g ->
            assertTrue("${g.key} has no exercises", EXERCISE_SEED.any { it.group == g.key })
        }
        assertTrue(EXERCISE_SEED.all { e -> MuscleGroup.fromKey(e.group) != null })
    }

    @Test fun programsOnlyUseKnownExercises() {
        val slugs = EXERCISE_SEED.map { it.slug }.toSet()
        PROGRAM_SEED.forEach { p -> p.days.flatMap { it.items }.forEach { assertTrue("${p.slug}: ${it.slug}", it.slug in slugs) } }
    }

    @Test fun programsAreWellFormed() {
        assertEquals(PROGRAM_SEED.size, PROGRAM_SEED.map { it.slug }.toSet().size)
        PROGRAM_SEED.forEach { p ->
            assertTrue("${p.slug} day indexes", p.days.all { it.dayIndex in 0..6 })
            assertEquals("${p.slug} duplicate days", p.days.size, p.days.map { it.dayIndex }.toSet().size)
            assertTrue("${p.slug} needs rest days", p.days.size < 7) // nobody is told to train every day
            assertTrue("${p.slug} has no workouts", p.days.any { it.items.isNotEmpty() })
        }
    }

    @Test fun programsCoverAllGoalsAndLevels() {
        val goals = PROGRAM_SEED.map { it.goal }.toSet()
        assertTrue(goals.containsAll(listOf("MUSCLE_GAIN", "FAT_LOSS", "BODY_TRANSFORMATION", "STRENGTH", "GENERAL_FITNESS")))
        assertTrue(PROGRAM_SEED.map { it.difficulty }.toSet().containsAll(listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")))
        listOf("full-body-3-day", "push-pull-legs", "upper-lower-split", "bro-split", "beginner-fitness-plan", "strength-training-plan", "fat-loss-training-plan")
            .forEach { s -> assertTrue(s, PROGRAM_SEED.any { it.slug == s }) }
    }
}
