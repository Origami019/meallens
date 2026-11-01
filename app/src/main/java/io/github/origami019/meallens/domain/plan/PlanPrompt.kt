package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.UserProfileEntity
import org.json.JSONArray
import org.json.JSONObject

object PlanPrompt {
    const val VERSION = "plan-v1"
    const val TEMPERATURE = 0.4
    const val MAX_NOTE_LENGTH = 120

    val SYSTEM_PROMPT = """
        你是一名减脂餐规划师，为一位成年人设计一天的三餐。

        规则：
        1. 只输出一个 JSON 对象，不要 Markdown 代码块，不要解释文字。
        2. 中式家常菜，食材在中国超市/菜市场容易买到，步骤简单，适合标注的厨艺水平。
        3. 每餐给 2 个可替换方案；每餐热量接近 kcal_target（±15%），全天接近总和（±5%）。
        4. 严格避开 allergies 中的过敏原和 dislikes 中的食材；不确定的酱料不要用。
        5. 蛋白质优先，每餐至少 20g；优先高饱腹感食材（蔬菜、全谷物、瘦肉、鱼、蛋、豆制品）。
        6. 不提供医疗建议，不承诺疗效，不推荐补剂或药物。
        7. 不重复 recent_dishes 中的菜名。
        8. 严格输出以下字段，不要增加字段：
           meals[{type, options[{title,kcal,protein_g,fat_g,carb_g,prep_min,
           ingredients[{name,grams}], steps[], why}]}], daily_note
        9. type 只能是 breakfast、lunch、dinner，顺序固定。
    """.trimIndent()

    fun userPrompt(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
        recentDishes: List<String>,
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
            .put("max_prep_min", profile?.maxPrepMin ?: 30)
            .put("cooking_skill", profile?.cookingSkill ?: "BEGINNER")
            .put("recent_dishes", JSONArray(recentDishes.distinct().take(20)))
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
