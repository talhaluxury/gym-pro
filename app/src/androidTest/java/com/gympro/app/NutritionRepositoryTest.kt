package com.gympro.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.datastore.SettingsDataStore
import com.gympro.app.data.repository.NutritionRepositoryImpl
import com.gympro.app.data.seed.FOOD_SEED
import com.gympro.app.data.seed.FoodSeeder
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.*
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Runs the real Room database + repository in memory: persistence, search, meals, custom foods, water, targets. */
@RunWith(AndroidJUnit4::class)
class NutritionRepositoryTest {
    private lateinit var db: GymProDatabase
    private lateinit var repo: NutritionRepositoryImpl
    private lateinit var storeFile: File

    @Before fun setUp() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, GymProDatabase::class.java).build()
        storeFile = File(ctx.cacheDir, "test_settings_${System.nanoTime()}.preferences_pb")
        val store = SettingsDataStore(PreferenceDataStoreFactory.create { storeFile })
        repo = NutritionRepositoryImpl(db, db.foodItemDao(), db.mealEntryDao(), db.nutritionTargetDao(), db.waterEntryDao(), store)
        FoodSeeder(db).seedIfNeeded()
    }

    @After fun tearDown() { db.close(); storeFile.delete() }

    private suspend fun foodBySlug(slug: String) = repo.observeFoods("", null).first().first { it.slug == slug }

    @Test fun seederIsIdempotent() = runBlocking {
        FoodSeeder(db).seedIfNeeded()
        FoodSeeder(db).seedIfNeeded()
        assertEquals(FOOD_SEED.size, repo.observeFoods("", null).first().size)
    }

    @Test fun searchWorksInEnglishAndUrdu() = runBlocking {
        assertTrue(repo.observeFoods("karahi", null).first().any { it.slug == "chicken-karahi" })
        assertTrue(repo.observeFoods("KARAHI", null).first().any { it.slug == "chicken-karahi" })
        assertTrue(repo.observeFoods("کڑاہی", null).first().any { it.slug == "chicken-karahi" })
        assertTrue(repo.observeFoods("zzzz", null).first().isEmpty())
        // wildcard characters are literal
        assertTrue(repo.observeFoods("%", null).first().isEmpty())
    }

    @Test fun categoryFilterNarrowsResults() = runBlocking {
        val fruits = repo.observeFoods("", FoodCategory.FRUITS.name).first()
        assertTrue(fruits.isNotEmpty() && fruits.all { it.category == "FRUITS" })
        assertTrue(fruits.any { it.slug == "banana" })
    }

    @Test fun mealEntryStoresSnapshotAndTotalsAreCorrect() = runBlocking {
        val roti = foodBySlug("roti")
        val day = NutritionDates.today()
        val id = repo.addMealEntry(roti.id, MealKeys.BREAKFAST, 2f, ServingUnit.PIECE, day)
        assertTrue(id > 0)
        val e = repo.observeMealEntries(day, day).first().single()
        assertEquals(240f, e.nutrients.kcal, 0.1f) // 2 x 40 g at 300 kcal / 100 g
        assertEquals(MealKeys.BREAKFAST, e.mealType)
        assertEquals(ServingUnit.PIECE, e.unit)
    }

    @Test fun editingAndDeletingEntries() = runBlocking {
        val rice = foodBySlug("rice-cooked")
        val day = NutritionDates.today()
        val id = repo.addMealEntry(rice.id, MealKeys.LUNCH, 1f, ServingUnit.CUP, day)
        assertTrue(repo.updateMealEntry(id, MealKeys.DINNER, 100f, ServingUnit.G))
        val e = repo.getMealEntry(id)!!
        assertEquals(MealKeys.DINNER, e.mealType)
        assertEquals(130f, e.nutrients.kcal, 0.1f)
        assertFalse(repo.updateMealEntry(id, MealKeys.DINNER, 0f, ServingUnit.G)) // invalid quantity rejected
        repo.deleteMealEntry(id)
        assertTrue(repo.observeMealEntries(day, day).first().isEmpty())
    }

    @Test fun invalidEntriesAreRejected() = runBlocking {
        val f = foodBySlug("apple")
        assertEquals(0L, repo.addMealEntry(f.id, "BRUNCH", 1f, ServingUnit.PIECE, NutritionDates.today()))
        assertEquals(0L, repo.addMealEntry(f.id, MealKeys.SNACK, -1f, ServingUnit.PIECE, NutritionDates.today()))
        assertEquals(0L, repo.addMealEntry(9_999_999L, MealKeys.SNACK, 1f, ServingUnit.PIECE, NutritionDates.today()))
    }

    @Test fun entriesStayOnTheirOwnDay() = runBlocking {
        val f = foodBySlug("banana")
        val today = NutritionDates.today()
        repo.addMealEntry(f.id, MealKeys.SNACK, 1f, ServingUnit.PIECE, today)
        repo.addMealEntry(f.id, MealKeys.SNACK, 1f, ServingUnit.PIECE, today - 1)
        assertEquals(1, repo.observeMealEntries(today, today).first().size)
        assertEquals(1, repo.observeMealEntries(today - 1, today - 1).first().size)
        assertEquals(2, repo.observeMealEntries(today - 1, today).first().size)
    }

    @Test fun customFoodLifecycle() = runBlocking {
        val id = repo.saveCustomFood(
            CustomFoodDraft(name = "My shake", nameUr = "میرا شیک", servingQuantity = 250f, servingUnit = ServingUnit.ML, calories = 300f, protein = 30f, carbs = 20f, fat = 8f, fiber = null)
        )
        assertTrue(id > 0)
        val food = repo.getFood(id)!!
        assertTrue(food.isCustom); assertEquals(FoodSource.USER, food.source)
        assertEquals(300f, food.defaultServing().kcal, 0.01f)
        assertEquals(120f, food.nutrientsFor(100f, ServingUnit.ML).kcal, 0.01f)
        assertNull(food.per100.fiber)
        assertTrue(repo.observeFoods("شیک", "CUSTOM").first().any { it.id == id })

        // edit
        assertEquals(id, repo.saveCustomFood(CustomFoodDraft(id = id, name = "My shake 2", servingQuantity = 250f, servingUnit = ServingUnit.ML, calories = 350f, protein = 30f, carbs = 20f, fat = 8f)))
        assertEquals(350f, repo.getFood(id)!!.defaultServing().kcal, 0.01f)

        // a logged entry survives deleting the food (archived, hidden from search)
        repo.addMealEntry(id, MealKeys.SNACK, 1f, ServingUnit.ML, NutritionDates.today())
        assertTrue(repo.deleteCustomFood(id))
        assertTrue(repo.observeFoods("shake", null).first().isEmpty())
        assertEquals(1, repo.observeMealEntries(NutritionDates.today(), NutritionDates.today()).first().size)
    }

    @Test fun unusedCustomFoodIsReallyDeletedAndBuiltInsAreProtected() = runBlocking {
        val id = repo.saveCustomFood(CustomFoodDraft(name = "Tmp", servingQuantity = 1f, servingUnit = ServingUnit.PIECE, calories = 50f, protein = 1f, carbs = 1f, fat = 1f))
        assertTrue(repo.deleteCustomFood(id))
        assertNull(repo.getFood(id))
        assertFalse(repo.deleteCustomFood(foodBySlug("roti").id))
        assertEquals(0L, repo.saveCustomFood(CustomFoodDraft(name = " ", servingQuantity = 1f, servingUnit = ServingUnit.G, calories = 1f, protein = 0f, carbs = 0f, fat = 0f)))
    }

    @Test fun waterIsTrackedPerDayAndCanBeRemoved() = runBlocking {
        val today = NutritionDates.today()
        assertTrue(repo.addWater(250, today)); assertTrue(repo.addWater(500, today)); assertTrue(repo.addWater(100, today - 1))
        assertFalse(repo.addWater(0, today)); assertFalse(repo.addWater(99_999, today))
        val todays = repo.observeWater(today, today).first()
        assertEquals(750, todays.sumOf { it.amountMl })
        repo.deleteWater(todays.first().id)
        assertEquals(500, repo.observeWater(today, today).first().sumOf { it.amountMl })
        assertEquals(100, repo.observeWater(today - 1, today - 1).first().sumOf { it.amountMl }) // yesterday untouched
    }

    @Test fun targetsAndWaterGoalPersist() = runBlocking {
        assertNull(repo.observeTarget().first()); assertNull(repo.observeWaterGoal().first())
        val t = NutritionTarget(NutritionGoal.MUSCLE_GAIN, ActivityLevel.MODERATE, "MALE", 28, 178f, 75f, 1750, 2700, 2900, 140, 380, 80, 35, true, 1L)
        repo.saveTarget(t); repo.setWaterGoal(3000)
        assertEquals(t, repo.observeTarget().first())
        assertEquals(3000, repo.observeWaterGoal().first())
        repo.setWaterGoal(50) // out of range: ignored
        assertEquals(3000, repo.observeWaterGoal().first())
        repo.saveTarget(t.copy(calories = 2800))
        assertEquals(2800, repo.observeTarget().first()!!.calories) // single row, updated in place
    }
}
