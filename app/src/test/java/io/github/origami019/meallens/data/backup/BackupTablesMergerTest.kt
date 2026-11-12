package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.WeightLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTablesMergerTest {
    @Test
    fun `local weight wins and remote-only weight is added`() {
        val local = BackupTables(
            weightLogs = listOf(
                WeightLogEntity(id = 1, date = "2026-11-01", weightKg = 70.0, createdAt = 1),
            ),
        )
        val remote = BackupTables(
            weightLogs = listOf(
                WeightLogEntity(id = 9, date = "2026-11-01", weightKg = 69.0, createdAt = 2),
                WeightLogEntity(id = 10, date = "2026-11-02", weightKg = 69.2, createdAt = 3),
            ),
        )

        val merged = BackupTablesMerger.merge(local, remote).tables

        assertEquals(2, merged.weightLogs.size)
        assertEquals(70.0, merged.weightLogs.first { it.date == "2026-11-01" }.weightKg, 0.0)
        assertEquals(0L, merged.weightLogs.first { it.date == "2026-11-02" }.id)
    }

    @Test
    fun `newer remote meal wins and its food items follow`() {
        val localEntry = entry(id = "entry-a", title = "本地", updatedAt = 100)
        val remoteEntry = entry(id = "entry-a", title = "云端更新", updatedAt = 200)
        val localOnly = entry(id = "entry-b", title = "本地独有", updatedAt = 150)
        val local = BackupTables(
            mealEntries = listOf(localEntry, localOnly),
            foodItems = listOf(food("entry-a", "本地食材"), food("entry-b", "保留食材")),
        )
        val remote = BackupTables(
            mealEntries = listOf(remoteEntry),
            foodItems = listOf(food("entry-a", "云端食材")),
        )

        val result = BackupTablesMerger.merge(local, remote)

        assertEquals("云端更新", result.tables.mealEntries.first { it.id == "entry-a" }.title)
        assertEquals(2, result.tables.mealEntries.size)
        assertTrue("entry-a" in result.remotePreferredEntryIds)
        assertEquals(
            listOf("云端食材"),
            result.tables.foodItems.filter { it.entryId == "entry-a" }.map { it.name },
        )
        assertEquals(
            listOf("保留食材"),
            result.tables.foodItems.filter { it.entryId == "entry-b" }.map { it.name },
        )
    }

    @Test
    fun `remote-only plan gets a zero id`() {
        val remote = BackupTables(
            mealPlans = listOf(
                io.github.origami019.meallens.data.local.MealPlanEntity(
                    id = 77,
                    date = "2026-11-01",
                    mealType = MealType.LUNCH,
                    optionIndex = 0,
                    title = "云端午餐",
                    kcal = 600,
                    proteinG = 30.0,
                    fatG = 20.0,
                    carbG = 60.0,
                    prepMin = 20,
                    ingredientsJson = "[]",
                    stepsJson = "[]",
                    why = "测试",
                    source = io.github.origami019.meallens.data.local.PlanSource.OFFLINE,
                    createdAt = 1,
                ),
            ),
        )

        val merged = BackupTablesMerger.merge(BackupTables(), remote).tables

        assertEquals(1, merged.mealPlans.size)
        assertEquals(0L, merged.mealPlans.single().id)
        assertNotNull(merged.mealPlans.single().title)
    }

    private fun entry(id: String, title: String, updatedAt: Long) = MealEntryEntity(
        id = id,
        eatenAt = 1,
        localDate = "2026-11-01",
        mealType = MealType.LUNCH,
        source = EntrySource.PHOTO,
        status = EntryStatus.CONFIRMED,
        title = title,
        kcal = 600,
        kcalLow = 550,
        kcalHigh = 650,
        proteinG = 30.0,
        fatG = 20.0,
        carbG = 60.0,
        createdAt = 1,
        updatedAt = updatedAt,
    )

    private fun food(entryId: String, name: String) = FoodItemEntity(
        entryId = entryId,
        name = name,
        grams = 100.0,
        kcal = 200.0,
        proteinG = 10.0,
        fatG = 5.0,
        carbG = 20.0,
        source = "AI",
    )
}
