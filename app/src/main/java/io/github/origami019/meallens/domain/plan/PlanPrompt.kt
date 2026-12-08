package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.UserProfileEntity
import org.json.JSONArray
import org.json.JSONObject

object PlanPrompt {
    const val VERSION = "plan-v2.1"
    const val TEMPERATURE = 0.4
    const val MEAL_VERSION = "plan-meal-v1"
    const val MEAL_TEMPERATURE = 0.75
    const val MAX_NOTE_LENGTH = 120

    val SYSTEM_PROMPT = """
        你是一名减脂餐规划师，为一位成年人设计一天三餐。

        规则：
        1. 只输出一个 JSON 对象，不要 Markdown 代码块，不要解释文字。
        2. 全部按外卖、食堂、便利店场景设计；不要设计需要用户买菜下厨的菜，也不要写烹饪步骤。
        3. 每餐给 2 个可替换方案；每餐热量接近 kcal_target（±15%），全天接近总和（±5%）。
        4. 严格避开 allergies 中的过敏原和 dislikes 中的食材；不确定的酱料不要用。
        5. 蛋白质优先，每餐至少 20g；优先高饱腹感食材（蔬菜、全谷物、瘦肉、鱼、蛋、豆制品）。
        6. 不提供医疗建议，不承诺疗效，不推荐补剂或药物。
        7. 不重复 recent_dishes 中的菜名。
        8. prep_min 填预计出餐/排队时间（5–60 分钟）；ingredients 填这份餐的主要食材与估算克数，供过敏/忌口核对；steps 写 1–5 条点单备注或选菜建议，不要写烹饪步骤。
        9. 严格输出以下字段，不要增加字段：
           meals[{type, options[{title,kcal,protein_g,fat_g,carb_g,prep_min,
           ingredients[{name,grams}], steps[], why}]}], daily_note
        10. type 只能是 breakfast、lunch、dinner，顺序固定。
        11. 如果提供了 avoid_dishes，绝对不能重复其中的菜名；同一餐的两个方案也不能同名。
    """.trimIndent()

    val MEAL_SYSTEM_PROMPT = """
        你是一名减脂餐规划师，现在只替换一餐，不重排整天。

        规则：
        1. 只输出一个 JSON 对象，不要 Markdown，不要解释。
        2. 场景只限外卖、食堂、便利店；不要写买菜、洗切、烹饪步骤。
        3. 只生成 2 个新方案，菜名必须和 avoid_dishes 中任何一项不同，两个方案也不能同名。
        4. 严格避开 allergies 和 dislikes；不确定的酱料不要用。
        5. 每个方案热量落在该餐 kcal_target 的 ±15% 内，蛋白质尽量 ≥20g。
        6. 优先高饱腹感食材：蔬菜、全谷物、瘦肉、鱼、蛋、豆制品。
        7. prep_min 填出餐/排队时间（5–60 分钟）；steps 填 1–5 条点单备注，不要写烹饪步骤。
        8. 不要医疗建议、疗效或补剂。
        9. 字段固定：
           {"meal":{"type":"breakfast|lunch|dinner","options":[
           {"title","kcal","protein_g","fat_g","carb_g","prep_min",
           "ingredients":[{"name","grams"}],"steps":[],"why"}]},
           "daily_note"}
        10. type 必须等于输入 meal.type；不要输出其他餐。
    """.trimIndent()

    fun mealUserPrompt(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
        mealType: MealType,
        avoidDishes: List<String>,
    ): String {
        val mealTarget = PlanTargets.from(target).first { it.type == mealType }
        val meal = JSONObject()
            .put("type", mealType.apiName())
            .put("kcal_target", mealTarget.kcal)
            .put("protein_target", mealTarget.proteinG)
        return JSONObject()
            .put("date", date)
            .put("meal", meal)
            .put("scene", "OUTSIDE")
            .put("allergies", JSONArray(parseStrings(profile?.allergiesJson)))
            .put("dislikes", JSONArray(parseStrings(profile?.dislikesJson)))
            .put("avoid_dishes", JSONArray(avoidDishes.distinct().take(30)))
            .toString()
    }

    fun userPrompt(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
        recentDishes: List<String>,
        avoidDishes: List<String> = emptyList(),
    ): String {
        val meals = PlanTargets.from(target)
        val mealsJson = JSONArray()
        for (meal in meals) {
            mealsJson.put(
                JSONObject()
                    .put("type", meal.type.apiName())
                    .put("kcal_target", meal.kcal)
                    .put("protein_target", meal.proteinG),
            )
        }
        return JSONObject()
            .put("date", date)
            .put("meals", mealsJson)
            .put("allergies", JSONArray(parseStrings(profile?.allergiesJson)))
            .put("dislikes", JSONArray(parseStrings(profile?.dislikesJson)))
            .put("scene", "OUTSIDE")
            .put("recent_dishes", JSONArray(recentDishes.distinct().take(20)))
            .put("avoid_dishes", JSONArray(avoidDishes.distinct().take(20)))
            .toString()
    }

    fun repairPrompt(issues: List<PlanIssue>): String = buildString {
        appendLine("上一次输出没有通过程序校验，问题如下：")
        issues.take(12).forEachIndexed { index, issue ->
            appendLine("${index + 1}. ${issue.message}")
        }
        appendLine("请重新输出完整的 JSON 对象，严格满足 system 中的全部规则。")
        append("只输出 JSON，不要解释，不要 Markdown。")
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
}

private fun MealType.apiName(): String = name.lowercase()
