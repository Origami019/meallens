package io.github.origami019.meallens.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealDaoIntegrationTest {

    private lateinit var db: MealLensDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            MealLensDatabase::class.java,
        ).build()
    }

    @After
    @Throws(IOException::class)
    fun tearDown() {
        db.close()
    }

    @Test
    fun mealEntryAndFoodItemsRoundTripAndSoftDelete() = runBlocking {
        val entry = mealEntry(id = "meal-1")
        db.mealEntryDao().upsert(entry)
        db.foodItemDao().insertAll(
            listOf(
                foodItem(entryId = "meal-1", name = "米饭", grams = 150.0, kcal = 174.0),
                foodItem(entryId = "meal-1", name = "鸡蛋", grams = 50.0, kcal = 72.0),
            ),
        )

        assertEquals(listOf("meal-1"), db.mealEntryDao().observeByDate(DATE).first().map { it.id })
        assertEquals(2, db.foodItemDao().observeByEntry("meal-1").first().size)

        db.mealEntryDao().softDelete("meal-1", at = 1_000L)
        assertTrue(db.mealEntryDao().observeByDate(DATE).first().isEmpty())
        assertEquals("meal-1", db.mealEntryDao().getAll().single().id)

        db.mealEntryDao().restore("meal-1", at = 2_000L)
        assertEquals(1, db.mealEntryDao().observeByDate(DATE).first().size)
        assertNull(db.mealEntryDao().get("meal-1")?.deletedAt)
    }

    @Test
    fun adoptedPlanIsClearedForItsMealOnly() = runBlocking {
        db.mealPlanDao().insertAll(
            listOf(
                plan(id = 0, mealType = MealType.BREAKFAST, optionIndex = 0),
                plan(id = 0, mealType = MealType.LUNCH, optionIndex = 0),
            ),
        )
        val plans = db.mealPlanDao().getByDate(DATE)
        val breakfast = plans.first { it.mealType == MealType.BREAKFAST }
        val lunch = plans.first { it.mealType == MealType.LUNCH }

        db.mealPlanDao().markAdopted(breakfast.id, "entry-breakfast")
        assertEquals(
            "entry-breakfast",
            db.mealPlanDao().getByDate(DATE).first { it.id == breakfast.id }.adoptedEntryId,
        )

        db.mealPlanDao().clearAdoptedForMeal(DATE, MealType.BREAKFAST)
        assertNull(db.mealPlanDao().getByDate(DATE).first { it.id == breakfast.id }.adoptedEntryId)
        assertNull(db.mealPlanDao().getByDate(DATE).first { it.id == lunch.id }.adoptedEntryId)
    }

    @Test
    fun weightUpsertKeepsOneRowPerDate() = runBlocking {
        val dao = db.weightLogDao()
        dao.upsert(WeightLogEntity(date = DATE, weightKg = 70.0, createdAt = 1L))
        val stored = requireNotNull(dao.getByDate(DATE))
        dao.upsert(stored.copy(weightKg = 69.5, createdAt = 2L))

        assertEquals(1, dao.getAll().size)
        assertEquals(69.5, dao.getByDate(DATE)?.weightKg ?: 0.0, 0.001)
    }

    private fun mealEntry(id: String) = MealEntryEntity(
        id = id,
        eatenAt = 1L,
        localDate = DATE,
        mealType = MealType.LUNCH,
        source = EntrySource.MANUAL,
        status = EntryStatus.CONFIRMED,
        title = "测试餐",
        kcal = 246,
        kcalLow = 220,
        kcalHigh = 270,
        proteinG = 10.0,
        fatG = 8.0,
        carbG = 30.0,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun foodItem(entryId: String, name: String, grams: Double, kcal: Double) =
        FoodItemEntity(
            entryId = entryId,
            name = name,
            grams = grams,
            kcal = kcal,
            proteinG = 1.0,
            fatG = 1.0,
            carbG = 1.0,
            source = "MANUAL",
        )

    private fun plan(id: Long, mealType: MealType, optionIndex: Int) = MealPlanEntity(
        id = id,
        date = DATE,
        mealType = mealType,
        optionIndex = optionIndex,
        title = "测试方案",
        kcal = 500,
        proteinG = 25.0,
        fatG = 15.0,
        carbG = 60.0,
        prepMin = 20,
        ingredientsJson = "[]",
        stepsJson = "[]",
        why = "测试",
        source = PlanSource.OFFLINE,
        createdAt = 1L,
    )

    private companion object {
        const val DATE = "2026-11-15"
    }
}
