package com.gympro.app.data.seed

import androidx.room.withTransaction
import com.gympro.app.data.local.database.GymProDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads the built-in food database into Room. Idempotent: rows are keyed by slug (unique index), so it can run on
 * every start without duplicates and never touches foods the user created.
 */
@Singleton
class FoodSeeder @Inject constructor(private val db: GymProDatabase) {
    private val mutex = Mutex()

    suspend fun seedIfNeeded() = mutex.withLock {
        db.withTransaction {
            val dao = db.foodItemDao()
            val known = dao.allSlugs().toSet()
            val missing = FOOD_SEED.filter { it.slug !in known }
            if (missing.isNotEmpty()) dao.insertAll(missing.map { it.toEntity() })
        }
    }
}
