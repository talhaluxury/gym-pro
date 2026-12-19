package com.gympro.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.repository.WorkoutRepositoryImpl
import com.gympro.app.data.seed.EXERCISE_SEED
import com.gympro.app.data.seed.PROGRAM_SEED
import com.gympro.app.data.seed.WorkoutSeeder
import com.gympro.app.domain.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutRepositoryTest {
    private lateinit var db: GymProDatabase
    private lateinit var repo: WorkoutRepositoryImpl

    private fun newRepo() = WorkoutRepositoryImpl(
        db, db.exerciseDao(), db.workoutPlanDao(), db.planExerciseDao(), db.workoutDayDao(),
        db.workoutSessionDao(), db.workoutSetDao(), db.workoutHistoryDao(), db.scheduledWorkoutDao()
    )

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), GymProDatabase::class.java).build()
        repo = newRepo()
        runBlocking { WorkoutSeeder(db).seedIfNeeded() }
    }

    @After fun tearDown() = db.close()

    private suspend fun exerciseId(slug: String) = db.exerciseDao().getAll().first { it.slug == slug }.id

    /** A custom one-day workout: 2 x bench press and 1 x plank. */
    private suspend fun customWorkout(): Long = repo.savePlan(
        PlanDraft(
            name = "My Push", description = null, difficulty = "BEGINNER", goal = null,
            days = listOf(
                DayDraft(
                    0, "My Push", false,
                    listOf(
                        ExerciseDraft(exerciseId("bench-press"), 2, 8, 60f, 90),
                        ExerciseDraft(exerciseId("plank"), 1, 45, null, 60)
                    )
                )
            )
        )
    )

    @Test fun seedingIsIdempotentAndComplete() = runBlocking {
        val seeder = WorkoutSeeder(db)
        seeder.seedIfNeeded(); seeder.seedIfNeeded()
        assertEquals(EXERCISE_SEED.size, db.exerciseDao().getAll().size)
        assertEquals(PROGRAM_SEED.size, repo.observePlans().first().count { !it.isCustom })
        // every built-in program has the full week (rest days included) and real exercises
        val plan = repo.getPlan(repo.observePlans().first().first { !it.isCustom }.id)!!
        assertEquals(7, plan.days.size)
        assertTrue(plan.trainingDays.isNotEmpty())
        assertTrue(plan.days.any { it.isRest })
    }

    @Test fun customWorkoutCanBeSavedEditedDuplicatedAndDeleted() = runBlocking {
        val id = customWorkout()
        val saved = repo.getPlan(id)!!
        assertTrue(saved.isCustom)
        assertEquals(listOf("Bench Press", "Plank"), saved.days.single().exercises.map { it.exercise.name })
        assertEquals(60f, saved.days.single().exercises[0].targetWeightKg)

        // edit: reorder, drop an exercise, rename
        val edited = repo.savePlan(
            PlanDraft(
                id = id, name = "Renamed", description = null, difficulty = "BEGINNER", goal = null,
                days = listOf(DayDraft(0, "Renamed", false, listOf(ExerciseDraft(exerciseId("plank"), 3, 30, null, 45))))
            )
        )
        assertEquals(id, edited)
        val after = repo.getPlan(id)!!
        assertEquals("Renamed", after.name)
        assertEquals(1, after.days.single().exercises.size)

        val copyId = repo.duplicatePlan(id, "Renamed (copy)")
        assertNotEquals(id, copyId)
        assertEquals(after.days.single().exercises.map { it.exercise.id }, repo.getPlan(copyId)!!.days.single().exercises.map { it.exercise.id })

        assertTrue(repo.deletePlan(id))
        assertNull(repo.getPlan(id))
        assertNotNull(repo.getPlan(copyId)) // the copy is independent
    }

    @Test fun builtInProgramsCannotBeDeleted() = runBlocking {
        val builtIn = repo.observePlans().first().first { !it.isCustom }
        assertFalse(repo.deletePlan(builtIn.id))
        assertNotNull(repo.getPlan(builtIn.id))
    }

    @Test fun fullSessionProducesHistoryAndRecords() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        var active = repo.observeActiveSession().first()!!
        assertEquals(3, active.exercises.sumOf { it.sets.size })
        val bench = active.exercises[0].sets
        // invalid set (no reps) is rejected, valid ones are saved
        assertFalse(repo.completeSet(bench[0].id, 0, 60f, null, 1_000))
        assertTrue(repo.completeSet(bench[0].id, 8, 60f, null, 2_000))
        assertTrue(repo.completeSet(bench[1].id, 6, 62.5f, null, 3_000))
        assertTrue(repo.completeSet(active.exercises[1].sets[0].id, null, null, 50, 4_000))

        val result = repo.finishSession(sid, System.currentTimeMillis() + 60_000)
        assertTrue(result is FinishResult.Finished)
        assertNull(repo.observeActiveSession().first())

        val history = repo.observeHistory().first().single()
        assertEquals(3, history.totalSets)
        assertEquals(14, history.totalReps) // timed set adds no reps
        assertEquals(60f * 8 + 62.5f * 6, history.totalVolumeKg, 0.01f)
        assertEquals(2, history.exercisesCompleted)

        val detail = repo.observeSessionDetail(sid).first()!!
        assertEquals(2, detail.exercises.size)

        val records = repo.observePersonalRecords().first()
        val benchRec = records.first { it.exercise.slug == "bench-press" }.records
        assertEquals(62.5f, benchRec.maxWeight!!.weightKg, 0.001f)
        assertEquals(50, records.first { it.exercise.slug == "plank" }.records.longestDuration!!.seconds)
    }

    @Test fun cancelledAndEmptyWorkoutsAreNeverCounted() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        val s = repo.observeActiveSession().first()!!
        repo.completeSet(s.exercises[0].sets[0].id, 8, 100f, null, 1)
        repo.cancelSession(sid, 10)
        assertNull(repo.observeActiveSession().first())
        assertTrue(repo.observeHistory().first().isEmpty())
        assertTrue(repo.observePersonalRecords().first().isEmpty()) // the cancelled 100 kg set is not a record

        val sid2 = repo.startSession(plan, 0, null)
        assertEquals(FinishResult.NothingLogged, repo.finishSession(sid2, 20)) // nothing logged -> nothing saved
        assertTrue(repo.observeHistory().first().isEmpty())
        assertNotNull(repo.observeActiveSession().first()) // still running, nothing was lost
    }

    @Test fun onlyOneSessionCanBeActive() = runBlocking {
        val plan = customWorkout()
        val a = repo.startSession(plan, 0, null)
        val b = repo.startSession(plan, 0, null)
        assertEquals(a, b)
    }

    @Test fun sessionSurvivesProcessRecreation() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        val s = repo.observeActiveSession().first()!!
        repo.completeSet(s.exercises[0].sets[0].id, 8, 60f, null, 5)
        repo.startRest(sid, 90, 1_000)
        repo.saveSetDraft(s.exercises[0].sets[1].id, 7, 60f, null)

        // a brand new repository on the same database == app restarted
        val restored = newRepo().observeActiveSession().first()!!
        assertEquals(sid, restored.id)
        assertEquals(1, restored.completedSetCount)
        assertEquals(7, restored.exercises[0].sets[1].reps) // typed-but-not-completed draft kept
        assertTrue(restored.rest.isRunning)
        assertEquals(1_000L + 90_000L, restored.rest.endsAt)
    }

    @Test fun pauseFreezesClockAndRestTimer() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        val started = repo.observeActiveSession().first()!!.startedAt
        repo.startRest(sid, 60, started)
        repo.pauseSession(sid, started + 10_000)
        var s = repo.observeActiveSession().first()!!
        assertEquals(SessionStatus.PAUSED, s.status)
        assertTrue(s.rest.isPaused)
        assertEquals(50_000L, s.rest.remainingMs(started + 999_999))
        assertEquals(10_000L, s.elapsedMs(started + 999_999)) // clock frozen while paused

        repo.resumeSession(sid, started + 40_000)
        s = repo.observeActiveSession().first()!!
        assertEquals(SessionStatus.IN_PROGRESS, s.status)
        assertEquals(30_000L, s.pausedTotalMs)
        assertEquals(20_000L, s.elapsedMs(started + 50_000))
    }

    @Test fun restTimerPauseResumeReset() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        repo.setRestDuration(sid, 120)
        assertEquals(120, repo.observeActiveSession().first()!!.rest.durationSec)
        repo.startRest(sid, 120, 0)
        repo.pauseRest(sid, 30_000)
        assertEquals(90_000L, repo.observeActiveSession().first()!!.rest.pausedRemainingMs)
        repo.resumeRest(sid, 100_000)
        assertEquals(190_000L, repo.observeActiveSession().first()!!.rest.endsAt)
        repo.resetRest(sid)
        val r = repo.observeActiveSession().first()!!.rest
        assertFalse(r.isRunning); assertFalse(r.isPaused)
        assertEquals(120, r.durationSec)
    }

    @Test fun skipAddAndRemoveSets() = runBlocking {
        val plan = customWorkout()
        val sid = repo.startSession(plan, 0, null)
        var s = repo.observeActiveSession().first()!!
        repo.skipExercise(sid, 1, true)
        assertTrue(repo.observeActiveSession().first()!!.exercises[1].isSkipped)
        repo.addSet(sid, 0)
        s = repo.observeActiveSession().first()!!
        assertEquals(3, s.exercises[0].sets.size)
        repo.removeSet(s.exercises[0].sets[2].id)
        assertEquals(2, repo.observeActiveSession().first()!!.exercises[0].sets.size)
        // the last remaining set of an exercise cannot be removed
        val only = repo.observeActiveSession().first()!!.exercises[1].sets.single()
        repo.removeSet(only.id)
        assertEquals(1, repo.observeActiveSession().first()!!.exercises[1].sets.size)
    }

    @Test fun previousWeightsPrefillNextSessionWithoutAutoIncrease() = runBlocking {
        val plan = repo.savePlan(
            PlanDraft(
                name = "No target weight", description = null, difficulty = "BEGINNER", goal = null,
                days = listOf(DayDraft(0, "x", false, listOf(ExerciseDraft(exerciseId("squat"), 1, 5, null, 60))))
            )
        )
        val s1 = repo.startSession(plan, 0, null)
        val set = repo.observeActiveSession().first()!!.exercises[0].sets[0]
        repo.completeSet(set.id, 5, 100f, null, 1)
        repo.finishSession(s1, 2)
        repo.startSession(plan, 0, null)
        val next = repo.observeActiveSession().first()!!.exercises[0].sets[0]
        assertEquals(100f, next.targetWeightKg) // same weight, never silently increased
    }

    @Test fun schedulingFollowingAndMovingWorkouts() = runBlocking {
        val program = repo.observePlans().first().first { it.name == "Full Body 3-Day" }
        val start = java.time.LocalDate.of(2026, 12, 14).toEpochDay() // Monday
        repo.followProgram(program.id, start, 2)
        val entries = repo.observeScheduled(start, start + 13).first()
        assertEquals(6, entries.size) // Mon/Wed/Fri for two weeks, rest days left empty
        assertTrue(entries.all { it.source == ScheduleSource.PROGRAM })

        val first = entries.first()
        repo.moveScheduled(first.id, start + 1)
        assertEquals(start + 1, repo.observeScheduled(start, start + 13).first().first { it.id == first.id }.epochDay)

        repo.followProgram(program.id, start, 2) // following again replaces, never duplicates
        assertEquals(6, repo.observeScheduled(start, start + 13).first().size)
    }

    @Test fun completingAScheduledWorkoutMarksIt() = runBlocking {
        val plan = customWorkout()
        val day = java.time.LocalDate.now().toEpochDay()
        val schedId = repo.scheduleWorkout(plan, 0, day)
        val sid = repo.startSession(plan, 0, schedId)
        val s = repo.observeActiveSession().first()!!
        repo.completeSet(s.exercises[0].sets[0].id, 8, 60f, null, 1)
        repo.finishSession(sid, 5)
        val entry = repo.observeScheduled(day, day).first().single()
        assertTrue(entry.isCompleted)
        repo.moveScheduled(entry.id, day + 3) // completed workouts do not move
        assertEquals(day, repo.observeScheduled(day, day).first().single().epochDay)
    }
}
