package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.BodyMeasurementEntity
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.DishCacheEntity
import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.local.WeightLogEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupSnapshotTest {
    private val tables = BackupTables(
        userProfile = UserProfileEntity(
            sex = Sex.FEMALE,
            birthYear = 1998,
            heightCm = 175.0,
            currentWeightKg = 70.0,
            targetWeightKg = 65.0,
            bodyFatPct = 25.0,
            activityLevel = ActivityLevel.LIGHT,
            pace = Pace.STANDARD,
            allergiesJson = "[\"花生\"]",
            dislikesJson = "[]",
            maxPrepMin = 30,
            cookingSkill = "BEGINNER",
            diningMode = DiningMode.OUTSIDE,
            createdAt = 1L,
            updatedAt = 2L,
        ),
        weightLogs = listOf(WeightLogEntity(id = 1, date = "2026-11-01", weightKg = 69.5, createdAt = 1)),
        dailyTargets = listOf(
            DailyTargetEntity(
                date = "2026-11-01",
                bmr = 1500.0,
                tdee = 2050.0,
                deficitKcal = 450.0,
                kcalTarget = 1650,
                proteinG = 126,
                fatG = 46,
                carbG = 183,
                fiberG = 25,
                splitJson = "[30,40,30]",
                rateKgWeek = 0.4,
                formulaVersion = "1.0.0",
                source = "FORMULA",
                createdAt = 1,
            ),
        ),
        mealEntries = listOf(
            MealEntryEntity(
                id = "entry-1",
                eatenAt = 100,
                localDate = "2026-11-01",
                mealType = MealType.LUNCH,
                source = EntrySource.PHOTO,
                status = EntryStatus.CONFIRMED,
                title = "鸡肉饭",
                kcal = 600,
                kcalLow = 550,
                kcalHigh = 650,
                proteinG = 45.0,
                fatG = 20.0,
                carbG = 55.0,
                confidence = 0.8,
                aiCallId = 9,
                createdAt = 1,
                updatedAt = 2,
            ),
        ),
        foodItems = listOf(
            FoodItemEntity(
                id = 1,
                entryId = "entry-1",
                name = "鸡腿",
                grams = 150.0,
                kcal = 300.0,
                proteinG = 30.0,
                fatG = 15.0,
                carbG = 0.0,
                confidence = 0.8,
                source = "AI",
                sortOrder = 0,
            ),
        ),
        mealPlans = listOf(
            MealPlanEntity(
                id = 1,
                date = "2026-11-01",
                mealType = MealType.DINNER,
                optionIndex = 0,
                title = "番茄鸡蛋面",
                kcal = 500,
                proteinG = 25.0,
                fatG = 15.0,
                carbG = 65.0,
                prepMin = 20,
                ingredientsJson = "[]",
                stepsJson = "[]",
                why = "简单",
                source = PlanSource.AI,
                model = "qwen3.8-flash",
                promptVersion = "plan-v1",
                createdAt = 1,
            ),
        ),
        dishCache = listOf(
            DishCacheEntity(
                id = 1,
                normalizedName = "鸡肉饭",
                displayName = "鸡肉饭",
                per100gJson = "{}",
                defaultGrams = 300.0,
                useCount = 2,
                lastUsedAt = 10,
            ),
        ),
        bodyMeasurements = listOf(
            BodyMeasurementEntity(
                id = 1,
                date = "2026-11-01",
                waistCm = 80.0,
                bodyFatPct = 25.0,
                createdAt = 1,
            ),
        ),
    )

    @Test
    fun snapshotIncludesRequiredTablesAndSchemaVersion4() {
        val snapshot = BackupJson.createSnapshot(
            tables = tables,
            createdAt = "2026-11-01T08:00:00+08:00",
            deviceId = "device-1234",
            includesPhotos = true,
            photoCount = 2,
        )
        val data = JSONObject(snapshot.dataJson)
        val dataTables = data.getJSONObject("tables")

        assertEquals(4, snapshot.schemaVersion)
        assertEquals(4, data.getInt("schemaVersion"))
        assertEquals(8, dataTables.length())
        assertTrue(dataTables.has(BackupTables.TABLE_BODY_MEASUREMENT))
        assertEquals(1, dataTables.getJSONArray(BackupTables.TABLE_BODY_MEASUREMENT).length())
        assertEquals(1, snapshot.counts[BackupTables.TABLE_MEAL_ENTRY])
        assertEquals(1, snapshot.counts[BackupTables.TABLE_BODY_MEASUREMENT])
        assertEquals(snapshot.dataSha256, BackupCrypto.sha256Hex(snapshot.dataJson.toByteArray()))
        assertFalse(snapshot.dataJson.contains("api_key", ignoreCase = true))
        assertFalse(snapshot.dataJson.contains("backup_config", ignoreCase = true))
        assertFalse(snapshot.dataJson.contains("app_meta", ignoreCase = true))
        assertFalse(snapshot.dataJson.contains("ai_call"))
        assertTrue(snapshot.manifestJson.contains("\"format\":\"CLB1\""))
        assertTrue(snapshot.manifestJson.contains("\"schemaVersion\":4"))
        assertTrue(snapshot.manifestJson.contains("\"deviceShort\":\"1234\""))
    }

    @Test
    fun checksumRejectsChangedData() {
        val snapshot = BackupJson.createSnapshot(
            tables = tables,
            createdAt = "2026-11-01T08:00:00+08:00",
            deviceId = "device-1234",
        )
        assertFails {
            BackupJson.verifyDataJson(snapshot.dataJson + " ", snapshot.dataSha256)
        }
        BackupJson.verifyDataJson(snapshot.dataJson, snapshot.dataSha256)
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            fail("expected BackupFormatException")
        } catch (expected: BackupFormatException) {
            // expected
        }
    }
}
