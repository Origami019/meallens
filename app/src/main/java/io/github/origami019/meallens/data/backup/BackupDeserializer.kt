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
import org.json.JSONArray
import org.json.JSONObject

/** Parses the v4 data.json payload. Unknown fields are ignored for forward compatibility. */
object BackupDeserializer {
    fun parse(dataJson: String): BackupTables {
        val root = runCatching { JSONObject(dataJson) }
            .getOrElse { throw BackupFormatException("备份数据不是有效 JSON", it) }
        val tables = root.optJSONObject("tables")
            ?: throw BackupFormatException("备份缺少 tables")
        val table = { name: String -> tables.optJSONArray(name) ?: JSONArray() }
        return BackupTables(
            userProfile = table(BackupTables.TABLE_USER_PROFILE).objects().firstOrNull()?.toProfile(),
            weightLogs = table(BackupTables.TABLE_WEIGHT_LOG).objects().map { it.toWeight() },
            dailyTargets = table(BackupTables.TABLE_DAILY_TARGET).objects().map { it.toTarget() },
            mealEntries = table(BackupTables.TABLE_MEAL_ENTRY).objects().map { it.toMeal() },
            foodItems = table(BackupTables.TABLE_FOOD_ITEM).objects().map { it.toFood() },
            mealPlans = table(BackupTables.TABLE_MEAL_PLAN).objects().map { it.toPlan() },
            dishCache = table(BackupTables.TABLE_DISH_CACHE).objects().map { it.toDish() },
            bodyMeasurements = table(BackupTables.TABLE_BODY_MEASUREMENT).objects().map { it.toMeasurement() },
        )
    }

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONObject.string(name: String): String = optString(name)
    private fun JSONObject.stringOrNull(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotEmpty() }

    private fun JSONObject.longOrNull(name: String): Long? =
        if (isNull(name)) null else optLong(name)

    private fun JSONObject.doubleOrNull(name: String): Double? =
        if (isNull(name)) null else optDouble(name)

    private fun JSONObject.toProfile() = UserProfileEntity(
        id = optInt("id", 1),
        sex = Sex.valueOf(string("sex")),
        birthYear = optInt("birthYear"),
        heightCm = optDouble("heightCm"),
        currentWeightKg = optDouble("currentWeightKg"),
        targetWeightKg = optDouble("targetWeightKg"),
        bodyFatPct = doubleOrNull("bodyFatPct"),
        activityLevel = ActivityLevel.valueOf(string("activityLevel")),
        pace = Pace.valueOf(string("pace")),
        allergiesJson = optString("allergiesJson", "[]"),
        dislikesJson = optString("dislikesJson", "[]"),
        maxPrepMin = optInt("maxPrepMin", 30),
        cookingSkill = optString("cookingSkill", "BEGINNER"),
        mealSplitJson = optString("mealSplitJson", "[30,40,30]"),
        units = optString("units", "METRIC"),
        calorieAdjustmentKcal = optInt("calorieAdjustmentKcal"),
        dayStartHour = optInt("dayStartHour"),
        diningMode = runCatching { DiningMode.valueOf(string("diningMode")) }
            .getOrDefault(DiningMode.OUTSIDE),
        createdAt = optLong("createdAt"),
        updatedAt = optLong("updatedAt"),
    )

    private fun JSONObject.toWeight() = WeightLogEntity(
        id = optLong("id"),
        date = string("date"),
        weightKg = optDouble("weightKg"),
        note = stringOrNull("note"),
        createdAt = optLong("createdAt"),
    )

    private fun JSONObject.toTarget() = DailyTargetEntity(
        date = string("date"),
        bmr = optDouble("bmr"),
        tdee = optDouble("tdee"),
        deficitKcal = optDouble("deficitKcal"),
        kcalTarget = optInt("kcalTarget"),
        proteinG = optInt("proteinG"),
        fatG = optInt("fatG"),
        carbG = optInt("carbG"),
        fiberG = optInt("fiberG"),
        splitJson = optString("splitJson", "[30,40,30]"),
        rateKgWeek = optDouble("rateKgWeek"),
        formulaVersion = optString("formulaVersion"),
        source = optString("source"),
        createdAt = optLong("createdAt"),
    )

    private fun JSONObject.toMeal() = MealEntryEntity(
        id = string("id"),
        eatenAt = optLong("eatenAt"),
        localDate = string("localDate"),
        mealType = MealType.valueOf(string("mealType")),
        source = EntrySource.valueOf(string("source")),
        status = EntryStatus.valueOf(string("status")),
        photoPath = stringOrNull("photoPath"),
        thumbPath = stringOrNull("thumbPath"),
        title = string("title"),
        kcal = optInt("kcal"),
        kcalLow = optInt("kcalLow"),
        kcalHigh = optInt("kcalHigh"),
        proteinG = optDouble("proteinG"),
        fatG = optDouble("fatG"),
        carbG = optDouble("carbG"),
        confidence = optDouble("confidence"),
        planId = longOrNull("planId"),
        aiCallId = longOrNull("aiCallId"),
        note = stringOrNull("note"),
        createdAt = optLong("createdAt"),
        updatedAt = optLong("updatedAt"),
        deletedAt = longOrNull("deletedAt"),
    )

    private fun JSONObject.toFood() = FoodItemEntity(
        id = optLong("id"),
        entryId = string("entryId"),
        name = string("name"),
        grams = optDouble("grams"),
        kcal = optDouble("kcal"),
        proteinG = optDouble("proteinG"),
        fatG = optDouble("fatG"),
        carbG = optDouble("carbG"),
        confidence = doubleOrNull("confidence"),
        source = optString("source", "RESTORE"),
        sortOrder = optInt("sortOrder"),
    )

    private fun JSONObject.toPlan() = MealPlanEntity(
        id = optLong("id"),
        date = string("date"),
        mealType = MealType.valueOf(string("mealType")),
        optionIndex = optInt("optionIndex"),
        title = string("title"),
        kcal = optInt("kcal"),
        proteinG = optDouble("proteinG"),
        fatG = optDouble("fatG"),
        carbG = optDouble("carbG"),
        prepMin = optInt("prepMin"),
        ingredientsJson = optString("ingredientsJson", "[]"),
        stepsJson = optString("stepsJson", "[]"),
        why = optString("why"),
        source = PlanSource.valueOf(string("source")),
        model = stringOrNull("model"),
        promptVersion = stringOrNull("promptVersion"),
        adoptedEntryId = stringOrNull("adoptedEntryId"),
        createdAt = optLong("createdAt"),
    )

    private fun JSONObject.toDish() = DishCacheEntity(
        id = optLong("id"),
        normalizedName = string("normalizedName"),
        displayName = string("displayName"),
        aliasesJson = optString("aliasesJson", "[]"),
        per100gJson = string("per100gJson"),
        defaultGrams = optDouble("defaultGrams"),
        correctionFactor = optDouble("correctionFactor"),
        useCount = optInt("useCount"),
        lastUsedAt = optLong("lastUsedAt"),
    )

    private fun JSONObject.toMeasurement() = BodyMeasurementEntity(
        id = optLong("id"),
        date = string("date"),
        waistCm = doubleOrNull("waistCm"),
        chestCm = doubleOrNull("chestCm"),
        hipCm = doubleOrNull("hipCm"),
        bodyFatPct = doubleOrNull("bodyFatPct"),
        note = stringOrNull("note"),
        createdAt = optLong("createdAt"),
    )
}
