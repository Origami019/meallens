package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class PlanIngredient(
    val name: String,
    val grams: Int,
)

data class PlanOption(
    val title: String,
    val kcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val prepMin: Int,
    val ingredients: List<PlanIngredient>,
    val steps: List<String>,
    val why: String,
) {
    val isLowProtein: Boolean get() = proteinG < 20.0
}

data class PlanMeal(
    val type: MealType,
    val options: List<PlanOption>,
    val kcalTarget: Int,
    val proteinTarget: Int,
)

data class PlanDay(
    val date: String,
    val meals: List<PlanMeal>,
    val dailyNote: String,
    val source: PlanSource = PlanSource.AI,
    val model: String? = null,
    val promptVersion: String? = null,
    val warnings: List<PlanWarning> = emptyList(),
) {
    fun toEntities(createdAt: Long = System.currentTimeMillis()): List<MealPlanEntity> =
        meals.flatMap { meal ->
            meal.options.mapIndexed { optionIndex, option ->
                MealPlanEntity(
                    date = date,
                    mealType = meal.type,
                    optionIndex = optionIndex,
                    title = option.title,
                    kcal = option.kcal,
                    proteinG = option.proteinG,
                    fatG = option.fatG,
                    carbG = option.carbG,
                    prepMin = option.prepMin,
                    ingredientsJson = option.ingredients.toJson(),
                    stepsJson = JSONArray(option.steps).toString(),
                    why = option.why,
                    source = source,
                    model = model,
                    promptVersion = promptVersion,
                    createdAt = createdAt,
                )
            }
        }
}

private fun List<PlanIngredient>.toJson(): String {
    val array = JSONArray()
    for (ingredient in this) {
        array.put(
            JSONObject()
                .put("name", ingredient.name)
                .put("grams", ingredient.grams),
        )
    }
    return array.toString()
}

enum class PlanWarning {
    ALLERGY_FILTERED,
    DISLIKE_FILTERED,
    MEDICAL_FILTERED,
    DUPLICATE_FILTERED,
    PROTEIN_LOW,
    OPTION_COUNT_REDUCED,
}

data class PlanIssue(
    val code: PlanIssueCode,
    val message: String,
    val mealType: MealType? = null,
    val optionIndex: Int? = null,
)

enum class PlanIssueCode {
    INVALID_JSON,
    MEALS_COUNT,
    MEAL_TYPE,
    OPTIONS_COUNT,
    TITLE,
    KCAL,
    MACROS,
    PREP_MIN,
    INGREDIENTS,
    STEPS,
    WHY,
    DAILY_NOTE,
    NO_OPTIONS,
    MEAL_KCAL_RANGE,
    DAILY_KCAL_RANGE,
}

sealed interface PlanParseResult {
    data class Success(val day: PlanDay) : PlanParseResult
    data class Invalid(val issues: List<PlanIssue>) : PlanParseResult
}

sealed interface PlanGenerationResult {
    data class Success(val day: PlanDay) : PlanGenerationResult
    data class Failure(val error: Exception) : PlanGenerationResult
    data class OfflineFallback(val day: PlanDay?) : PlanGenerationResult
}

data class MealTarget(
    val type: MealType,
    val kcal: Int,
    val proteinG: Int,
)

object PlanTargets {
    val ORDER = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)

    fun from(target: DailyTargetEntity): List<MealTarget> {
        val split = parseSplit(target.splitJson)
        val percentages = if (split.size == 3 && split.all { it in 20..45 } && split.sum() == 100) {
            split
        } else {
            listOf(30, 40, 30)
        }
        val first = (target.kcalTarget * percentages[0] / 100.0).roundToInt()
        val second = (target.kcalTarget * percentages[1] / 100.0).roundToInt()
        val third = target.kcalTarget - first - second
        val proteinPerMeal = (target.proteinG / 3.0).roundToInt()
        return listOf(
            MealTarget(ORDER[0], first, proteinPerMeal),
            MealTarget(ORDER[1], second, proteinPerMeal),
            MealTarget(ORDER[2], third, proteinPerMeal),
        )
    }

    private fun parseSplit(json: String): List<Int> = runCatching {
        val array = JSONArray(json)
        List(array.length()) { index -> array.getInt(index) }
    }.getOrElse { listOf(30, 40, 30) }
}
