package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.data.local.BodyMeasurementEntity
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.DishCacheEntity
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.local.WeightLogEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupTables(
    val userProfile: UserProfileEntity? = null,
    val weightLogs: List<WeightLogEntity> = emptyList(),
    val dailyTargets: List<DailyTargetEntity> = emptyList(),
    val mealEntries: List<MealEntryEntity> = emptyList(),
    val foodItems: List<FoodItemEntity> = emptyList(),
    val mealPlans: List<MealPlanEntity> = emptyList(),
    val dishCache: List<DishCacheEntity> = emptyList(),
    val bodyMeasurements: List<BodyMeasurementEntity> = emptyList(),
) {
    fun counts(): Map<String, Int> = linkedMapOf(
        TABLE_USER_PROFILE to if (userProfile == null) 0 else 1,
        TABLE_WEIGHT_LOG to weightLogs.size,
        TABLE_DAILY_TARGET to dailyTargets.size,
        TABLE_MEAL_ENTRY to mealEntries.size,
        TABLE_FOOD_ITEM to foodItems.size,
        TABLE_MEAL_PLAN to mealPlans.size,
        TABLE_DISH_CACHE to dishCache.size,
        TABLE_BODY_MEASUREMENT to bodyMeasurements.size,
    )

    companion object {
        const val TABLE_USER_PROFILE = "user_profile"
        const val TABLE_WEIGHT_LOG = "weight_log"
        const val TABLE_DAILY_TARGET = "daily_target"
        const val TABLE_MEAL_ENTRY = "meal_entry"
        const val TABLE_FOOD_ITEM = "food_item"
        const val TABLE_MEAL_PLAN = "meal_plan"
        const val TABLE_DISH_CACHE = "dish_cache"
        const val TABLE_BODY_MEASUREMENT = "body_measurement"

        val TABLE_NAMES = listOf(
            TABLE_USER_PROFILE,
            TABLE_WEIGHT_LOG,
            TABLE_DAILY_TARGET,
            TABLE_MEAL_ENTRY,
            TABLE_FOOD_ITEM,
            TABLE_MEAL_PLAN,
            TABLE_DISH_CACHE,
            TABLE_BODY_MEASUREMENT,
        )
    }
}

data class BackupSnapshot(
    val schemaVersion: Int,
    val appVersion: String,
    val deviceId: String,
    val createdAt: String,
    val manifestJson: String,
    val dataJson: String,
    val counts: Map<String, Int>,
    val dataSha256: String,
)

data class BackupContents(
    val manifestJson: String,
    val dataJson: String,
    val photos: Map<String, ByteArray>,
    val thumbs: Map<String, ByteArray>,
)

object BackupJson {
    const val FORMAT_NAME = "CLB1"
    /** Manifest/container format version; independent of the Room schema. */
    const val FORMAT_VERSION = 1
    /** Current MealLens Room schema version. */
    const val SCHEMA_VERSION = 4
    const val DEFAULT_APP_VERSION = "0.1.0"

    fun createSnapshot(
        tables: BackupTables,
        createdAt: String,
        appVersion: String = DEFAULT_APP_VERSION,
        deviceId: String,
        includesPhotos: Boolean = false,
        photoCount: Int = 0,
    ): BackupSnapshot {
        val dataJson = buildData(createdAt, tables)
        val sha = BackupCrypto.sha256Hex(dataJson.toByteArray(Charsets.UTF_8))
        val manifestJson = buildManifest(
            createdAt = createdAt,
            appVersion = appVersion,
            deviceId = deviceId,
            counts = tables.counts(),
            includesPhotos = includesPhotos,
            photoCount = photoCount,
            dataSha256 = sha,
        )
        return BackupSnapshot(
            schemaVersion = SCHEMA_VERSION,
            appVersion = appVersion,
            deviceId = deviceId,
            createdAt = createdAt,
            manifestJson = manifestJson,
            dataJson = dataJson,
            counts = tables.counts(),
            dataSha256 = sha,
        )
    }

    fun buildData(exportedAt: String, tables: BackupTables): String {
        val tablesJson = JSONObject()
        tablesJson.put(BackupTables.TABLE_USER_PROFILE, tables.userProfile.toJsonArray())
        tablesJson.put(BackupTables.TABLE_WEIGHT_LOG, tables.weightLogs.weightLogsJson())
        tablesJson.put(BackupTables.TABLE_DAILY_TARGET, tables.dailyTargets.dailyTargetsJson())
        tablesJson.put(BackupTables.TABLE_MEAL_ENTRY, tables.mealEntries.mealEntriesJson())
        tablesJson.put(BackupTables.TABLE_FOOD_ITEM, tables.foodItems.foodItemsJson())
        tablesJson.put(BackupTables.TABLE_MEAL_PLAN, tables.mealPlans.mealPlansJson())
        tablesJson.put(BackupTables.TABLE_DISH_CACHE, tables.dishCache.dishCacheJson())
        tablesJson.put(BackupTables.TABLE_BODY_MEASUREMENT, tables.bodyMeasurements.bodyMeasurementsJson())
        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAt", exportedAt)
            .put("tables", tablesJson)
            .toString()
    }

    fun buildManifest(
        createdAt: String,
        appVersion: String,
        deviceId: String,
        counts: Map<String, Int>,
        includesPhotos: Boolean,
        photoCount: Int,
        dataSha256: String,
    ): String {
        val countsJson = JSONObject()
        counts.forEach { (key, value) -> countsJson.put(key, value) }
        return JSONObject()
            .put("format", FORMAT_NAME)
            .put("formatVersion", FORMAT_VERSION)
            .put("schemaVersion", SCHEMA_VERSION)
            .put("appVersion", appVersion)
            .put("deviceId", deviceId)
            .put("deviceShort", deviceId.takeLast(4).padStart(4, '0'))
            .put("createdAt", createdAt)
            .put("counts", countsJson)
            .put("includesPhotos", includesPhotos)
            .put("photoCount", photoCount)
            .put("dataSha256", dataSha256)
            .toString()
    }

    fun verifyDataJson(dataJson: String, expectedSha256: String) {
        val actual = BackupCrypto.sha256Hex(dataJson.toByteArray(Charsets.UTF_8))
        if (!actual.equals(expectedSha256, ignoreCase = true)) {
            throw BackupFormatException("备份校验失败：data.json 内容不一致")
        }
        val schema = runCatching { JSONObject(dataJson).optInt("schemaVersion", -1) }.getOrDefault(-1)
        if (schema <= 0) {
            throw BackupFormatException("备份缺少有效的 schemaVersion")
        }
        if (schema > SCHEMA_VERSION) {
            throw BackupFormatException("备份来自更新版本的轻刻，请先升级 App")
        }
    }

    fun manifestSchemaVersion(manifestJson: String): Int {
        return runCatching { JSONObject(manifestJson).optInt("schemaVersion", -1) }.getOrDefault(-1)
    }

    private fun UserProfileEntity?.toJsonArray(): JSONArray {
        val array = JSONArray()
        if (this != null) array.put(toJson())
        return array
    }

    private fun UserProfileEntity.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("sex", sex.name)
        put("birthYear", birthYear)
        put("heightCm", heightCm)
        put("currentWeightKg", currentWeightKg)
        put("targetWeightKg", targetWeightKg)
        putNullable("bodyFatPct", bodyFatPct)
        put("activityLevel", activityLevel.name)
        put("pace", pace.name)
        put("allergiesJson", allergiesJson)
        put("dislikesJson", dislikesJson)
        put("maxPrepMin", maxPrepMin)
        put("cookingSkill", cookingSkill)
        put("mealSplitJson", mealSplitJson)
        put("units", units)
        put("calorieAdjustmentKcal", calorieAdjustmentKcal)
        put("dayStartHour", dayStartHour)
        put("diningMode", diningMode.name)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    private fun List<WeightLogEntity>.weightLogsJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("date", row.date)
                put("weightKg", row.weightKg)
                putNullable("note", row.note)
                put("createdAt", row.createdAt)
            })
        }
        return array
    }

    private fun List<DailyTargetEntity>.dailyTargetsJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("date", row.date)
                put("bmr", row.bmr)
                put("tdee", row.tdee)
                put("deficitKcal", row.deficitKcal)
                put("kcalTarget", row.kcalTarget)
                put("proteinG", row.proteinG)
                put("fatG", row.fatG)
                put("carbG", row.carbG)
                put("fiberG", row.fiberG)
                put("splitJson", row.splitJson)
                put("rateKgWeek", row.rateKgWeek)
                put("formulaVersion", row.formulaVersion)
                put("source", row.source)
                put("createdAt", row.createdAt)
            })
        }
        return array
    }

    private fun List<MealEntryEntity>.mealEntriesJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("eatenAt", row.eatenAt)
                put("localDate", row.localDate)
                put("mealType", row.mealType.name)
                put("source", row.source.name)
                put("status", row.status.name)
                putNullable("photoPath", row.photoPath)
                putNullable("thumbPath", row.thumbPath)
                put("title", row.title)
                put("kcal", row.kcal)
                put("kcalLow", row.kcalLow)
                put("kcalHigh", row.kcalHigh)
                put("proteinG", row.proteinG)
                put("fatG", row.fatG)
                put("carbG", row.carbG)
                put("confidence", row.confidence)
                putNullable("planId", row.planId)
                putNullable("aiCallId", row.aiCallId)
                putNullable("note", row.note)
                put("createdAt", row.createdAt)
                put("updatedAt", row.updatedAt)
                putNullable("deletedAt", row.deletedAt)
            })
        }
        return array
    }

    private fun List<FoodItemEntity>.foodItemsJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("entryId", row.entryId)
                put("name", row.name)
                put("grams", row.grams)
                put("kcal", row.kcal)
                put("proteinG", row.proteinG)
                put("fatG", row.fatG)
                put("carbG", row.carbG)
                putNullable("confidence", row.confidence)
                put("source", row.source)
                put("sortOrder", row.sortOrder)
            })
        }
        return array
    }

    private fun List<MealPlanEntity>.mealPlansJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("date", row.date)
                put("mealType", row.mealType.name)
                put("optionIndex", row.optionIndex)
                put("title", row.title)
                put("kcal", row.kcal)
                put("proteinG", row.proteinG)
                put("fatG", row.fatG)
                put("carbG", row.carbG)
                put("prepMin", row.prepMin)
                put("ingredientsJson", row.ingredientsJson)
                put("stepsJson", row.stepsJson)
                put("why", row.why)
                put("source", row.source.name)
                putNullable("model", row.model)
                putNullable("promptVersion", row.promptVersion)
                putNullable("adoptedEntryId", row.adoptedEntryId)
                put("createdAt", row.createdAt)
            })
        }
        return array
    }

    private fun List<DishCacheEntity>.dishCacheJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("normalizedName", row.normalizedName)
                put("displayName", row.displayName)
                put("aliasesJson", row.aliasesJson)
                put("per100gJson", row.per100gJson)
                put("defaultGrams", row.defaultGrams)
                put("correctionFactor", row.correctionFactor)
                put("useCount", row.useCount)
                put("lastUsedAt", row.lastUsedAt)
            })
        }
        return array
    }

    private fun List<BodyMeasurementEntity>.bodyMeasurementsJson(): JSONArray {
        val array = JSONArray()
        forEach { row ->
            array.put(JSONObject().apply {
                put("id", row.id)
                put("date", row.date)
                putNullable("waistCm", row.waistCm)
                putNullable("chestCm", row.chestCm)
                putNullable("hipCm", row.hipCm)
                putNullable("bodyFatPct", row.bodyFatPct)
                putNullable("note", row.note)
                put("createdAt", row.createdAt)
            })
        }
        return array
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }
}
