package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanPromptTest {
    @Test
    fun targetsFollowDailySplitAndProteinPerMeal() {
        val targets = PlanTargets.from(target(kcal = 1650, protein = 126))
        assertEquals(listOf(495, 660, 495), targets.map { it.kcal })
        assertEquals(listOf(42, 42, 42), targets.map { it.proteinG })
    }

    @Test
    fun invalidSplitFallsBackToThirtyFortyThirty() {
        val targets = PlanTargets.from(target(kcal = 2000, protein = 120, split = "[50,30,20]"))
        assertEquals(listOf(600, 800, 600), targets.map { it.kcal })
    }

    @Test
    fun userPromptContainsTargetsAndPreferences() {
        val prompt = JSONObject(
            PlanPrompt.userPrompt(
                date = "2026-11-01",
                target = target(),
                profile = profile(),
                recentDishes = listOf("番茄炒蛋盖饭", "香煎鸡胸"),
            ),
        )
        assertEquals("2026-11-01", prompt.getString("date"))
        val meals = prompt.getJSONArray("meals")
        assertEquals(3, meals.length())
        assertEquals("breakfast", meals.getJSONObject(0).getString("type"))
        assertEquals(600, meals.getJSONObject(0).getInt("kcal_target"))
        assertEquals(40, meals.getJSONObject(0).getInt("protein_target"))
        assertEquals("""["花生"]""", prompt.getJSONArray("allergies").toString())
        assertEquals("""["香菜"]""", prompt.getJSONArray("dislikes").toString())
        assertEquals("OUTSIDE", prompt.getString("scene"))
        assertEquals(2, prompt.getJSONArray("recent_dishes").length())
    }

    @Test
    fun userPromptDeduplicatesAvoidDishes() {
        val prompt = JSONObject(
            PlanPrompt.userPrompt(
                date = "2026-11-01",
                target = target(),
                profile = profile(),
                recentDishes = emptyList(),
                avoidDishes = listOf("番茄牛肉意面", "番茄牛肉意面", "照烧鸡腿饭"),
            ),
        )
        assertEquals(
            """["番茄牛肉意面","照烧鸡腿饭"]""",
            prompt.getJSONArray("avoid_dishes").toString(),
        )
    }

    @Test
    fun repairPromptListsIssues() {
        val text = PlanPrompt.repairPrompt(
            listOf(
                PlanIssue(PlanIssueCode.MEAL_KCAL_RANGE, "早餐方案热量超出"),
                PlanIssue(PlanIssueCode.DAILY_KCAL_RANGE, "合计不在范围内"),
            ),
        )
        assertTrue(text.contains("早餐方案热量超出"))
        assertTrue(text.contains("只输出 JSON"))
    }

    @Test
    fun entitiesMapSixOptionsWithSourceAndIndex() {
        val day = PlanDay(
            date = "2026-11-01",
            meals = PlanTargets.from(target()).map { meal ->
                PlanMeal(
                    type = meal.type,
                    kcalTarget = meal.kcal,
                    proteinTarget = meal.proteinG,
                    options = listOf(option("早餐方案一"), option("早餐方案二")),
                )
            },
            dailyNote = "全天饮水 1.5–2L",
            source = PlanSource.AI,
            model = "qwen3.8-flash",
            promptVersion = "plan-v1",
        )
        val entities = day.toEntities(createdAt = 7L)
        assertEquals(6, entities.size)
        assertEquals(listOf(0, 1, 0, 1, 0, 1), entities.map { it.optionIndex })
        assertEquals(MealType.BREAKFAST, entities.first().mealType)
        assertEquals(PlanSource.AI, entities.first().source)
        assertEquals("qwen3.8-flash", entities.first().model)
        assertTrue(entities.first().ingredientsJson.contains("鸡胸肉"))
    }

    private fun option(title: String) = PlanOption(
        title = title,
        kcal = 600,
        proteinG = 30.0,
        fatG = 20.0,
        carbG = 60.0,
        prepMin = 15,
        ingredients = listOf(PlanIngredient("鸡胸肉", 100)),
        steps = listOf("清洗食材", "简单烹饪"),
        why = "高蛋白且饱腹感强",
    )

    private fun target(
        kcal: Int = 2000,
        protein: Int = 120,
        split: String = "[30,40,30]",
    ) = DailyTargetEntity(
        date = "2026-11-01",
        bmr = 1500.0,
        tdee = 2000.0,
        deficitKcal = 500.0,
        kcalTarget = kcal,
        proteinG = protein,
        fatG = 60,
        carbG = 250,
        fiberG = 30,
        splitJson = split,
        rateKgWeek = 0.4,
        formulaVersion = "1.0.0",
        source = "FORMULA",
        createdAt = 0L,
    )

    private fun profile() = UserProfileEntity(
        sex = Sex.FEMALE,
        birthYear = 1998,
        heightCm = 170.0,
        currentWeightKg = 70.0,
        targetWeightKg = 65.0,
        activityLevel = ActivityLevel.LIGHT,
        pace = Pace.STANDARD,
        allergiesJson = """["花生"]""",
        dislikesJson = """["香菜"]""",
        maxPrepMin = 30,
        cookingSkill = "BEGINNER",
        mealSplitJson = "[30,40,30]",
        units = "METRIC",
        calorieAdjustmentKcal = 0,
        dayStartHour = 0,
        diningMode = DiningMode.OUTSIDE,
        createdAt = 0L,
        updatedAt = 0L,
    )
}
