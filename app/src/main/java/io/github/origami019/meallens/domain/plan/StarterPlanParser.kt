package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.local.UserProfileEntity
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/**
 * 把 assets/starter_plans.json 中的 2000 kcal 基础示例，按当天目标等比例缩放。
 *
 * 模板本身先经过 [PlanParser] 校验；这样离线示例和 AI 计划使用同一套规则，
 * 不会出现示例绕过过敏/字段校验的情况。
 */
object StarterPlanParser {
    const val VERSION = "starter-v1"
    const val BASE_KCAL = 2000

    fun parse(
        raw: String,
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity? = null,
    ): PlanDay? {
        val localDate = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val days = root.optJSONArray("days") ?: return null
        if (days.length() != 7) return null

        val index = (localDate.dayOfWeek.value - 1).coerceIn(0, 6)
        val dayJson = days.optJSONObject(index) ?: return null
        val baseTarget = baseTarget(date)
        val parsed = PlanParser.parse(
            root = dayJson,
            target = baseTarget,
            allergies = profile.parseStringList { it.allergiesJson },
            dislikes = profile.parseStringList { it.dislikesJson },
            recentDishes = emptyList(),
        )
        val day = (parsed as? PlanParseResult.Success)?.day ?: return null
        return scale(day, target, date)
    }

    private fun scale(day: PlanDay, target: DailyTargetEntity, date: String): PlanDay {
        val factor = target.kcalTarget.toDouble() / BASE_KCAL
        val actualTargets = PlanTargets.from(target).associateBy { it.type }
        val scaledMeals = day.meals.map { meal ->
            val mealTarget = actualTargets[meal.type]
            val options = meal.options.map { option ->
                option.copy(
                    kcal = (option.kcal * factor).roundToInt().coerceAtLeast(1),
                    proteinG = option.proteinG.round1(factor),
                    fatG = option.fatG.round1(factor),
                    carbG = option.carbG.round1(factor),
                    ingredients = option.ingredients.map { ingredient ->
                        ingredient.copy(
                            grams = (ingredient.grams * factor).roundToLong().toInt().coerceAtLeast(1),
                        )
                    },
                )
            }
            meal.copy(
                options = options,
                kcalTarget = mealTarget?.kcal ?: meal.kcalTarget,
                proteinTarget = mealTarget?.proteinG ?: meal.proteinTarget,
            )
        }
        val lowProtein = scaledMeals.any { meal -> meal.options.any { it.isLowProtein } }
        val warnings = (day.warnings + if (lowProtein) listOf(PlanWarning.PROTEIN_LOW) else emptyList())
            .distinct()
        return day.copy(
            date = date,
            meals = scaledMeals,
            source = PlanSource.OFFLINE,
            model = null,
            promptVersion = VERSION,
            warnings = warnings,
        )
    }

    private fun baseTarget(date: String) = DailyTargetEntity(
        date = date,
        bmr = 0.0,
        tdee = 0.0,
        deficitKcal = 0.0,
        kcalTarget = BASE_KCAL,
        proteinG = 120,
        fatG = 60,
        carbG = 250,
        fiberG = 30,
        splitJson = "[30,40,30]",
        rateKgWeek = 0.0,
        formulaVersion = VERSION,
        source = "OFFLINE",
        createdAt = 0L,
    )

    private fun Double.round1(factor: Double): Double =
        (this * factor * 10.0).roundToInt() / 10.0

    private fun UserProfileEntity?.parseStringList(selector: (UserProfileEntity) -> String): List<String> {
        val entity = this ?: return emptyList()
        return runCatching {
            val array = JSONArray(selector(entity))
            List(array.length()) { index -> array.optString(index).trim() }
                .filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }
}
