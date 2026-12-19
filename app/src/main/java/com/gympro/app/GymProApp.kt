package com.gympro.app

import android.app.Application
import android.util.Log
import com.gympro.app.data.media.MediaBootstrapper
import com.gympro.app.data.reminder.NotificationHelper
import com.gympro.app.data.seed.FoodSeeder
import com.gympro.app.data.seed.WorkoutSeeder
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class GymProApp : Application() {
    @Inject lateinit var workoutSeeder: WorkoutSeeder
    @Inject lateinit var foodSeeder: FoodSeeder
    @Inject lateinit var mediaBootstrapper: MediaBootstrapper

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        // Offline exercise library + programs. Idempotent, so it is safe on every launch.
        appScope.launch {
            try {
                workoutSeeder.seedIfNeeded()
            } catch (e: Exception) {
                Log.e("GymProApp", "Seeding the exercise library failed", e)
            }
            // Agent 6: video catalog (needs the exercises), download reconcile, reminder rescheduling.
            mediaBootstrapper.run()
        }
        // Offline food database (English + Urdu names). Idempotent, keyed by slug.
        appScope.launch {
            try {
                foodSeeder.seedIfNeeded()
            } catch (e: Exception) {
                Log.e("GymProApp", "Seeding the food database failed", e)
            }
        }
    }
}
