package com.gympro.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.FitnessGoalEntity
import com.gympro.app.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GymProDatabaseTest {
    private lateinit var db: GymProDatabase

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, GymProDatabase::class.java).build()
    }
    @After fun tearDown() = db.close()

    @Test fun insertAndReadProfile() = runBlocking {
        db.userProfileDao().insert(UserProfileEntity(name = "Ali"))
        assertEquals("Ali", db.userProfileDao().observeProfile().first()?.name)
    }

    @Test fun deletingProfileCascadesToGoals() = runBlocking {
        val id = db.userProfileDao().insert(UserProfileEntity(name = "Ali"))
        db.fitnessGoalDao().insert(FitnessGoalEntity(userId = id, type = "BUILD_MUSCLE"))
        db.userProfileDao().delete(db.userProfileDao().getById(id)!!)
        assertEquals(0, db.fitnessGoalDao().observeForUser(id).first().size)
    }
}
