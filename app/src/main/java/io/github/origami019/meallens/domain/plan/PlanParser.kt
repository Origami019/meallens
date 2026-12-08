package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.domain.ai.AppError
import io.github.origami019.meallens.domain.ai.JsonExtractor
import java.text.Normalizer
import org.json.JSONArray
import org.json.JSONObject

object PlanParser {
    private val ALLERGY_ALIASES = mapOf(
        "花生" to listOf("花生", "花生油", "花生酱"),
        "海鲜" to listOf("海鲜", "虾", "蟹", "贝", "鱼", "鱿鱼", "蚝油"),
        "乳制品" to listOf("乳制品", "牛奶", "酸奶", "芝士", "黄油", "奶油"),
        "麸质" to listOf("麸质", "面粉", "面包", "面条", "馒头", "饼干"),
        "蛋" to listOf("蛋", "鸡蛋", "蛋清", "蛋黄", "蛋液"),
        "鸡蛋" to listOf("鸡蛋", "蛋清", "蛋黄", "蛋液"),
        "大豆" to listOf("大豆", "豆腐", "豆浆", "豆干", "黄豆"),
    )

    private val MEDICAL_TERMS = listOf("治疗", "治愈", "药物", "疗效", "处方")

    fun parse(
        raw: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
        recentDishes: List<String> = emptyList(),
    ): PlanParseResult {
        return try {
            parse(
                root = JsonExtractor.extractObject(raw),
                target = target,
                allergies = parseStrings(profile?.allergiesJson),
                dislikes = parseStrings(profile?.dislikesJson),
                recentDishes = recentDishes,
            )
        } catch (e: AppError) {
            PlanParseResult.Invalid(
                listOf(PlanIssue(PlanIssueCode.INVALID_JSON, e.displayMessage)),
            )
        }
    }

    /**
     * Parses a single-meal response used by "换一换". The daily sum is not
     * checked here because the other meals are already fixed; only the meal's
     * allergens, duplicates, and ±15% calorie range matter.
     */
    fun parseMeal(
        raw: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
        mealType: MealType,
        avoidDishes: List<String> = emptyList(),
    ): PlanParseResult {
        return try {
            val root = JsonExtractor.extractObject(raw)
            val mealJson = root.optJSONObject("meal") ?: root
            val typeName = mealJson.optString("type").trim().lowercase()
            if (typeName != mealType.apiName()) {
                return invalid(
                    PlanIssueCode.MEAL_TYPE,
                    "meal.type 必须是 ${mealType.apiName()}",
                )
            }
            val optionsArray = mealJson.optJSONArray("options")
            if (optionsArray == null || optionsArray.length() != 2) {
                return invalid(
                    PlanIssueCode.OPTIONS_COUNT,
                    "${mealType.label()}必须恰好有 2 个方案",
                )
            }
            val issues = mutableListOf<PlanIssue>()
            val options = mutableListOf<PlanOption>()
            for (index in 0 until optionsArray.length()) {
                val optionJson = optionsArray.optJSONObject(index)
                if (optionJson == null) {
                    issues += issue(
                        PlanIssueCode.OPTIONS_COUNT,
                        "${mealType.label()}第 ${index + 1} 个方案为空",
                        mealType,
                        index,
                    )
                    continue
                }
                parseOption(optionJson, mealType, index, issues)?.let(options::add)
            }
            if (issues.isNotEmpty()) return PlanParseResult.Invalid(issues.distinct())

            val expected = PlanTargets.from(target).first { it.type == mealType }
            val allergenTerms = allergenTerms(parseStrings(profile?.allergiesJson))
            val dislikeTerms = parseStrings(profile?.dislikesJson)
                .map(::normalize)
                .filter { it.isNotEmpty() }
            val avoidTerms = avoidDishes
                .map(::normalize)
                .filter { it.isNotEmpty() }
                .toSet()
            val warnings = mutableListOf<PlanWarning>()
            val kept = mutableListOf<PlanOption>()
            val seen = mutableSetOf<String>()
            for (option in options) {
                val foodText = normalize(
                    buildString {
                        append(option.title).append(' ')
                        append(option.why).append(' ')
                        option.ingredients.forEach { append(it.name).append(' ') }
                    },
                )
                val title = normalize(option.title)
                val blocked = when {
                    allergenTerms.any { foodText.contains(it) } -> {
                        warnings += PlanWarning.ALLERGY_FILTERED
                        true
                    }
                    dislikeTerms.any { foodText.contains(it) } -> {
                        warnings += PlanWarning.DISLIKE_FILTERED
                        true
                    }
                    MEDICAL_TERMS.any { foodText.contains(normalize(it)) } -> {
                        warnings += PlanWarning.MEDICAL_FILTERED
                        true
                    }
                    title in avoidTerms || title in seen -> {
                        warnings += PlanWarning.DUPLICATE_FILTERED
                        true
                    }
                    else -> false
                }
                if (!blocked) {
                    seen += title
                    kept += option
                }
            }
            if (kept.size != 2) {
                return invalid(
                    PlanIssueCode.OPTIONS_COUNT,
                    "${mealType.label()}需要 2 个不重复且避开忌口的方案，请重新换一换",
                )
            }
            val low = expected.kcal * 0.85 - 0.0001
            val high = expected.kcal * 1.15 + 0.0001
            kept.forEachIndexed { index, option ->
                if (option.kcal < low || option.kcal > high) {
                    issues += issue(
                        PlanIssueCode.MEAL_KCAL_RANGE,
                        "${mealType.label()}方案 ${index + 1} 热量 ${option.kcal} kcal 超出目标 ${expected.kcal} ±15%",
                        mealType,
                        index,
                    )
                }
            }
            if (issues.isNotEmpty()) return PlanParseResult.Invalid(issues.distinct())
            PlanParseResult.Success(
                PlanDay(
                    date = target.date,
                    meals = listOf(
                        PlanMeal(
                            type = mealType,
                            options = kept,
                            kcalTarget = expected.kcal,
                            proteinTarget = expected.proteinG,
                        ),
                    ),
                    dailyNote = "按点单建议选择，酱料分装。",
                    warnings = warnings.distinct(),
                ),
            )
        } catch (e: AppError) {
            PlanParseResult.Invalid(
                listOf(PlanIssue(PlanIssueCode.INVALID_JSON, e.displayMessage)),
            )
        }
    }

    fun parse(
        root: JSONObject,
        target: DailyTargetEntity,
        allergies: List<String> = emptyList(),
        dislikes: List<String> = emptyList(),
        recentDishes: List<String> = emptyList(),
    ): PlanParseResult {
        val targets = PlanTargets.from(target)
        val mealsArray = root.optJSONArray("meals")
        if (mealsArray == null || mealsArray.length() != 3) {
            return invalid(
                PlanIssueCode.MEALS_COUNT,
                "meals 必须恰好包含早餐、午餐、晚餐 3 项",
            )
        }

        val structuralIssues = mutableListOf<PlanIssue>()
        val parsedMeals = mutableListOf<PlanMeal>()
        for (index in 0 until 3) {
            val mealJson = mealsArray.optJSONObject(index)
            val expected = targets[index]
            if (mealJson == null) {
                structuralIssues += PlanIssue(
                    PlanIssueCode.MEAL_TYPE,
                    "第 ${index + 1} 餐缺失",
                    expected.type,
                )
                continue
            }
            val typeName = mealJson.optString("type").trim().lowercase()
            if (typeName != expected.type.apiName()) {
                structuralIssues += PlanIssue(
                    PlanIssueCode.MEAL_TYPE,
                    "第 ${index + 1} 餐 type 必须是 ${expected.type.apiName()}",
                    expected.type,
                )
            }
            val optionsArray = mealJson.optJSONArray("options")
            if (optionsArray == null || optionsArray.length() != 2) {
                structuralIssues += PlanIssue(
                    PlanIssueCode.OPTIONS_COUNT,
                    "${expected.type.label()}必须恰好有 2 个方案",
                    expected.type,
                )
            }
            val options = mutableListOf<PlanOption>()
            if (optionsArray != null) {
                for (optionIndex in 0 until optionsArray.length()) {
                    val optionJson = optionsArray.optJSONObject(optionIndex)
                    if (optionJson == null) {
                        structuralIssues += PlanIssue(
                            PlanIssueCode.OPTIONS_COUNT,
                            "${expected.type.label()}第 ${optionIndex + 1} 个方案为空",
                            expected.type,
                            optionIndex,
                        )
                        continue
                    }
                    val parsed = parseOption(
                        optionJson,
                        expected.type,
                        optionIndex,
                        structuralIssues,
                    )
                    if (parsed != null) options += parsed
                }
            }
            if (options.size > 2) {
                structuralIssues += PlanIssue(
                    PlanIssueCode.OPTIONS_COUNT,
                    "${expected.type.label()}方案超过 2 个",
                    expected.type,
                )
            }
            parsedMeals += PlanMeal(
                type = expected.type,
                options = options,
                kcalTarget = expected.kcal,
                proteinTarget = expected.proteinG,
            )
        }

        val dailyNote = root.optString("daily_note").trim()
        if (dailyNote.isBlank()) {
            structuralIssues += PlanIssue(
                PlanIssueCode.DAILY_NOTE,
                "daily_note 不能为空",
            )
        } else if (dailyNote.length > PlanPrompt.MAX_NOTE_LENGTH) {
            structuralIssues += PlanIssue(
                PlanIssueCode.DAILY_NOTE,
                "daily_note 不能超过 ${PlanPrompt.MAX_NOTE_LENGTH} 字",
            )
        }
        if (structuralIssues.isNotEmpty()) {
            return PlanParseResult.Invalid(structuralIssues)
        }

        return filterAndValidate(
            date = target.date,
            target = target,
            meals = parsedMeals,
            dailyNote = dailyNote,
            allergies = allergies,
            dislikes = dislikes,
            recentDishes = recentDishes,
        )
    }

    private fun parseOption(
        json: JSONObject,
        mealType: MealType,
        optionIndex: Int,
        issues: MutableList<PlanIssue>,
    ): PlanOption? {
        val title = json.optString("title").trim()
        if (title.length !in 2..30) {
            issues += issue(
                PlanIssueCode.TITLE,
                "${mealType.label()}方案 ${optionIndex + 1} 的 title 需要 2–30 字",
                mealType,
                optionIndex,
            )
        }
        val kcal = JsonExtractor.optInt(json, "kcal")
        if (kcal == null || kcal !in 1..2000) {
            issues += issue(
                PlanIssueCode.KCAL,
                "${mealType.label()}方案 ${optionIndex + 1} 的 kcal 无效",
                mealType,
                optionIndex,
            )
        }
        val protein = JsonExtractor.optDouble(json, "protein_g")
        val fat = JsonExtractor.optDouble(json, "fat_g")
        val carb = JsonExtractor.optDouble(json, "carb_g")
        if (protein == null || fat == null || carb == null ||
            protein < 0 || fat < 0 || carb < 0
        ) {
            issues += issue(
                PlanIssueCode.MACROS,
                "${mealType.label()}方案 ${optionIndex + 1} 的宏量营养不完整",
                mealType,
                optionIndex,
            )
        }
        val prepMin = JsonExtractor.optInt(json, "prep_min")
        if (prepMin == null || prepMin !in 5..60) {
            issues += issue(
                PlanIssueCode.PREP_MIN,
                "${mealType.label()}方案 ${optionIndex + 1} 的 prep_min 需要 5–60",
                mealType,
                optionIndex,
            )
        }
        val ingredients = parseIngredients(json.optJSONArray("ingredients"), mealType, optionIndex, issues)
        val steps = parseSteps(json.optJSONArray("steps"), mealType, optionIndex, issues)
        val why = json.optString("why").trim()
        if (why.length !in 5..60) {
            issues += issue(
                PlanIssueCode.WHY,
                "${mealType.label()}方案 ${optionIndex + 1} 的 why 需要 5–60 字",
                mealType,
                optionIndex,
            )
        }
        if (title.isEmpty() || kcal == null || protein == null || fat == null || carb == null ||
            prepMin == null || why.isEmpty()
        ) {
            return null
        }
        return PlanOption(
            title = title,
            kcal = kcal,
            proteinG = protein,
            fatG = fat,
            carbG = carb,
            prepMin = prepMin,
            ingredients = ingredients,
            steps = steps,
            why = why,
        )
    }

    private fun parseIngredients(
        array: JSONArray?,
        mealType: MealType,
        optionIndex: Int,
        issues: MutableList<PlanIssue>,
    ): List<PlanIngredient> {
        if (array == null || array.length() !in 1..10) {
            issues += issue(
                PlanIssueCode.INGREDIENTS,
                "${mealType.label()}方案 ${optionIndex + 1} 需要 1–10 个食材",
                mealType,
                optionIndex,
            )
            return emptyList()
        }
        val result = mutableListOf<PlanIngredient>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
            val name = item?.optString("name")?.trim().orEmpty()
            val grams = item?.let { JsonExtractor.optInt(it, "grams") }
            if (name.isEmpty() || grams == null || grams !in 1..1000) {
                issues += issue(
                    PlanIssueCode.INGREDIENTS,
                    "${mealType.label()}方案 ${optionIndex + 1} 第 ${index + 1} 个食材无效",
                    mealType,
                    optionIndex,
                )
                continue
            }
            result += PlanIngredient(name, grams)
        }
        return result
    }

    private fun parseSteps(
        array: JSONArray?,
        mealType: MealType,
        optionIndex: Int,
        issues: MutableList<PlanIssue>,
    ): List<String> {
        if (array == null || array.length() !in 1..5) {
            issues += issue(
                PlanIssueCode.STEPS,
                "${mealType.label()}方案 ${optionIndex + 1} 需要 1–5 个步骤",
                mealType,
                optionIndex,
            )
            return emptyList()
        }
        val result = mutableListOf<String>()
        for (index in 0 until array.length()) {
            val step = array.optString(index).trim()
            if (step.length !in 2..80) {
                issues += issue(
                    PlanIssueCode.STEPS,
                    "${mealType.label()}方案 ${optionIndex + 1} 第 ${index + 1} 个步骤需要 2–80 字",
                    mealType,
                    optionIndex,
                )
                continue
            }
            result += step
        }
        return result
    }

    private fun filterAndValidate(
        date: String,
        target: DailyTargetEntity,
        meals: List<PlanMeal>,
        dailyNote: String,
        allergies: List<String>,
        dislikes: List<String>,
        recentDishes: List<String>,
    ): PlanParseResult {
        val issues = mutableListOf<PlanIssue>()
        val warnings = mutableListOf<PlanWarning>()
        val allergenTerms = allergenTerms(allergies)
        val dislikeTerms = dislikes.map(::normalize).filter { it.isNotEmpty() }
        val recentTitles = recentDishes.map(::normalize).filter { it.isNotEmpty() }.toSet()
        val seenTitles = mutableSetOf<String>()

        val filteredMeals = meals.map { meal ->
            val kept = mutableListOf<PlanOption>()
            meal.options.forEachIndexed { index, option ->
                val foodText = normalize(
                    buildString {
                        append(option.title)
                        append(' ')
                        append(option.why)
                        append(' ')
                        option.ingredients.forEach { append(it.name).append(' ') }
                    },
                )
                val allergyHit = allergenTerms.any { foodText.contains(it) }
                val dislikeHit = dislikeTerms.any { foodText.contains(it) }
                val medicalHit = MEDICAL_TERMS.any { foodText.contains(normalize(it)) }
                val title = normalize(option.title)
                val duplicate = title in seenTitles || title in recentTitles
                when {
                    allergyHit -> warnings += PlanWarning.ALLERGY_FILTERED
                    dislikeHit -> warnings += PlanWarning.DISLIKE_FILTERED
                    medicalHit -> warnings += PlanWarning.MEDICAL_FILTERED
                    duplicate -> warnings += PlanWarning.DUPLICATE_FILTERED
                }
                if (allergyHit || dislikeHit || medicalHit || duplicate) {
                    return@forEachIndexed
                }
                if (title.isNotEmpty()) seenTitles += title
                if (option.isLowProtein) warnings += PlanWarning.PROTEIN_LOW
                kept += option
            }

            if (kept.isEmpty()) {
                issues += PlanIssue(
                    PlanIssueCode.NO_OPTIONS,
                    "${meal.type.label()}没有可用方案，请重新生成",
                    meal.type,
                )
                return@map meal.copy(options = emptyList())
            }
            if (kept.size < 2) {
                warnings += PlanWarning.OPTION_COUNT_REDUCED
            }
            for ((index, option) in kept.withIndex()) {
                val low = meal.kcalTarget * 0.85 - 0.0001
                val high = meal.kcalTarget * 1.15 + 0.0001
                if (option.kcal < low || option.kcal > high) {
                    issues += PlanIssue(
                        PlanIssueCode.MEAL_KCAL_RANGE,
                        "${meal.type.label()}方案 ${index + 1} 热量 ${option.kcal} kcal 超出目标 ${meal.kcalTarget} ±15%",
                        meal.type,
                        index,
                    )
                }
            }
            meal.copy(options = kept)
        }

        if (issues.isEmpty() && filteredMeals.all { it.options.isNotEmpty() }) {
            val combos = dailyCombinations(filteredMeals)
            val low = target.kcalTarget * 0.95
            val high = target.kcalTarget * 1.05
            if (combos.isEmpty() || combos.any { it < low || it > high }) {
                issues += PlanIssue(
                    PlanIssueCode.DAILY_KCAL_RANGE,
                    "三餐组合没有全部落在每日目标 ${target.kcalTarget} ±5% 内",
                )
            }
        }

        if (issues.isNotEmpty()) return PlanParseResult.Invalid(issues.distinct())
        return PlanParseResult.Success(
            PlanDay(
                date = date,
                meals = filteredMeals,
                dailyNote = dailyNote,
                warnings = warnings.distinct(),
            ),
        )
    }

    private fun dailyCombinations(meals: List<PlanMeal>): List<Int> {
        var sums = listOf(0)
        for (meal in meals) {
            if (meal.options.isEmpty()) return emptyList()
            sums = sums.flatMap { previous ->
                meal.options.map { previous + it.kcal }
            }
        }
        return sums
    }

    private fun allergenTerms(allergies: List<String>): List<String> {
        val result = mutableListOf<String>()
        for (allergy in allergies) {
            val normalized = normalize(allergy)
            if (normalized.isEmpty()) continue
            result += normalized
            ALLERGY_ALIASES.forEach { (key, aliases) ->
                val normalizedKey = normalize(key)
                if (normalized.contains(normalizedKey) || normalizedKey.contains(normalized)) {
                    result += aliases.map(::normalize)
                }
            }
        }
        return result.distinct()
    }

    private fun parseStrings(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val text = array.optString(i).trim()
                    if (text.isNotEmpty()) add(text)
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun normalize(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
        return buildString {
            for (char in normalized) {
                if (char.isLetterOrDigit()) append(char)
            }
        }
    }

    private fun invalid(code: PlanIssueCode, message: String): PlanParseResult =
        PlanParseResult.Invalid(listOf(PlanIssue(code, message)))

    private fun issue(
        code: PlanIssueCode,
        message: String,
        mealType: MealType,
        optionIndex: Int,
    ): PlanIssue = PlanIssue(code, message, mealType, optionIndex)

    private fun MealType.apiName(): String = name.lowercase()

    private fun MealType.label(): String = when (this) {
        MealType.BREAKFAST -> "早餐"
        MealType.LUNCH -> "午餐"
        MealType.DINNER -> "晚餐"
        MealType.SNACK -> "加餐"
    }
}
