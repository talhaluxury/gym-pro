package com.gympro.app

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Persistence of the Agent 6 tables (in-memory Room): favorites, downloads, watch history, rest days, recovery, sleep, reminders. */
@RunWith(AndroidJUnit4::class)
class MediaRecoveryDatabaseTest {
    private lateinit var db: GymProDatabase
    private var exerciseId = 0L
    private var mediaId = 0L

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), GymProDatabase::class.java).build()
        exerciseId = db.exerciseDao().insert(
            ExerciseEntity(slug = "bench-press", name = "Bench Press", muscleGroup = "CHEST", difficulty = "BEGINNER", trackingType = "WEIGHT_REPS")
        )
        mediaId = db.exerciseMediaDao().insert(
            ExerciseMediaEntity(mediaKey = "user:$exerciseId", exerciseId = exerciseId, videoUrl = "https://videos.example.org/a.mp4", sourceType = "USER")
        )
    }

    @After fun tearDown() = db.close()

    @Test fun libraryRowJoinsExerciseDownloadFavoriteAndWatch() = runBlocking {
        db.favoriteMediaDao().add(FavoriteMediaEntity(mediaId))
        db.downloadedMediaDao().upsert(DownloadedMediaEntity(mediaId, "COMPLETED", 1000, 1000, 100f, 720))
        db.mediaWatchDao().upsert(MediaWatchEntity(mediaId, 5L, 12_000))
        val row = db.exerciseMediaDao().observeLibrary().first().single()
        assertEquals("Bench Press", row.exerciseName)
        assertTrue(row.isFavorite)
        assertEquals("COMPLETED", row.dlState)
        assertEquals(720, row.dlQuality)
        assertEquals(5L, row.lastWatchedAt)
    }

    @Test fun favoritesAreIdempotentAndRemovable() = runBlocking {
        db.favoriteMediaDao().add(FavoriteMediaEntity(mediaId))
        db.favoriteMediaDao().add(FavoriteMediaEntity(mediaId)) // no duplicate row, no crash
        assertTrue(db.exerciseMediaDao().observeRow(mediaId).first()!!.isFavorite)
        db.favoriteMediaDao().remove(mediaId)
        assertFalse(db.exerciseMediaDao().observeRow(mediaId).first()!!.isFavorite)
    }

    @Test fun deletingTheVideoRemovesItsDownloadFavoriteAndHistory() = runBlocking {
        db.favoriteMediaDao().add(FavoriteMediaEntity(mediaId))
        db.downloadedMediaDao().upsert(DownloadedMediaEntity(mediaId, "DOWNLOADING", 1, -1, 1f))
        db.mediaWatchDao().upsert(MediaWatchEntity(mediaId, 1, 1))
        db.exerciseMediaDao().deleteById(mediaId)
        assertTrue(db.downloadedMediaDao().getAll().isEmpty())
        assertNull(db.mediaWatchDao().get(mediaId))
    }

    @Test fun mediaKeyIsUnique() = runBlocking {
        try {
            db.exerciseMediaDao().insert(ExerciseMediaEntity(mediaKey = "user:$exerciseId", exerciseId = exerciseId, videoUrl = "https://x.example.org/b.mp4", sourceType = "USER"))
            fail("duplicate media key must be rejected")
        } catch (_: SQLiteConstraintException) { }
    }

    @Test fun downloadRowUpsertReplacesInsteadOfDuplicating() = runBlocking {
        db.downloadedMediaDao().upsert(DownloadedMediaEntity(mediaId, "QUEUED", 0, -1, 0f))
        db.downloadedMediaDao().upsert(DownloadedMediaEntity(mediaId, "DOWNLOADING", 50, 100, 50f))
        val all = db.downloadedMediaDao().getAll()
        assertEquals(1, all.size)
        assertEquals("DOWNLOADING", all.single().state)
    }

    @Test fun oneRecoveryCheckInPerDay() = runBlocking {
        db.recoveryEntryDao().insert(RecoveryEntryEntity(epochDay = 100, soreness = 2, energy = 4, recovery = 4))
        try {
            db.recoveryEntryDao().insert(RecoveryEntryEntity(epochDay = 100, soreness = 3, energy = 3, recovery = 3))
            fail("second check-in for the same day must be rejected")
        } catch (_: SQLiteConstraintException) { }
        assertEquals(2, db.recoveryEntryDao().getByDay(100)!!.soreness)
    }

    @Test fun restDaysAndSleepAndRemindersPersist() = runBlocking {
        db.restDayDao().upsert(RestDayEntity(200))
        db.restDayDao().upsert(RestDayEntity(200)) // same day twice stays one row
        assertEquals(listOf(200L), db.restDayDao().observeBetween(190, 210).first().map { it.epochDay })
        db.restDayDao().deleteDay(200)
        assertEquals(0, db.restDayDao().countOn(200))

        db.sleepEntryDao().insert(SleepEntryEntity(sleepStart = 1_000, sleepEnd = 1_000 + 8 * 3_600_000L, quality = 4, note = "ok"))
        assertEquals(1, db.sleepEntryDao().overlapCount(2_000, 3_000, 0))
        assertEquals(0, db.sleepEntryDao().overlapCount(1_000 + 9 * 3_600_000L, 1_000 + 10 * 3_600_000L, 0))
        assertEquals("ok", db.sleepEntryDao().observeAll().first().single().note)

        val id = db.reminderDao().insert(ReminderEntity(title = "", type = "WATER", hour = 9, minute = 0, intervalHours = 2, endHour = 21))
        val r = db.reminderDao().getById(id)!!
        assertEquals(2, r.intervalHours)
        db.reminderDao().deleteById(id)
        assertNull(db.reminderDao().getById(id))
    }
}
