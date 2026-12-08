package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.data.local.UserProfileEntity
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanParserTest {
    @Test
    fun parsesThreeMealsWithTwoOptions() {
        val result = PlanParser.parse(validPlan().toString(), target(), profile())
        assertTrue(result is PlanParseResult.Success)
        val day = (result as PlanParseResult.Success).day
        assertEquals(3, day.meals.size)
        assertEquals(listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER), day.meals.map { it.type })
        assertTrue(day.meals.all { it.options.size == 2 })
        assertEquals(2000, day.meals.sumOf { it.options.first().kcal })
        assertEquals(6, day.toEntities(createdAt = 1L).size)
        assertEquals(PlanSource.AI, day.toEntities(createdAt = 1L).first().source)
    }

    @Test
    fun rejectsMarkdownWrappedJson() {
        val wrapped = "```json\n${validPlan()}\n```"
        assertTrue(PlanParser.parse(wrapped, target(), profile()) is PlanParseResult.Success)
    }

    @Test
    fun rejectsInvalidJson() {
        val result = PlanParser.parse("not json", target(), profile())
        assertTrue(result is PlanParseResult.Invalid)
        assertEquals(PlanIssueCode.INVALID_JSON, (result as PlanParseResult.Invalid).issues.first().code)
    }

    @Test
    fun rejectsWrongMealCount() {
        val root = validPlan()
        root.getJSONArray("meals").remove(2)
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.MEALS_COUNT)
    }

    @Test
    fun rejectsWrongMealType() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(0).put("type", "dinner")
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.MEAL_TYPE)
    }

    @Test
    fun rejectsWrongOptionCount() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(1).getJSONArray("options").remove(1)
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.OPTIONS_COUNT)
    }

    @Test
    fun rejectsShortTitle() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(0)
            .getJSONArray("options").getJSONObject(0).put("title", "蛋")
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.TITLE)
    }

    @Test
    fun rejectsMealCaloriesOutsideRange() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(0)
            .getJSONArray("options").getJSONObject(0).put("kcal", 900)
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.MEAL_KCAL_RANGE)
    }

    @Test
    fun rejectsDailyCombinationOutsideRange() {
        val root = validPlan()
        val lunchOptions = root.getJSONArray("meals").getJSONObject(1).getJSONArray("options")
        lunchOptions.getJSONObject(0).put("kcal", 920)
        lunchOptions.getJSONObject(1).put("kcal", 920)
        val result = PlanParser.parse(root.toString(), target(), profile())
        assertIssue(result, PlanIssueCode.DAILY_KCAL_RANGE)
    }

    @Test
    fun filtersAllergyOptionAndKeepsRemainingOption() {
        val root = validPlan()
        val breakfast = root.getJSONArray("meals").getJSONObject(0).getJSONArray("options")
        breakfast.getJSONObject(0)
            .put("title", "花生酱拌面")
            .put("ingredients", JSONArray().put(JSONObject().put("name", "花生酱").put("grams", 20)))
        val result = PlanParser.parse(
            root.toString(),
            target(),
            profile(allergiesJson = """["花生"]"""),
        )
        val day = assertSuccess(result)
        assertEquals(1, day.meals[0].options.size)
        assertTrue(day.warnings.contains(PlanWarning.ALLERGY_FILTERED))
        assertTrue(day.warnings.contains(PlanWarning.OPTION_COUNT_REDUCED))
    }

    @Test
    fun rejectsWhenAllOptionsAreFiltered() {
        val root = validPlan()
        val breakfast = root.getJSONArray("meals").getJSONObject(0).getJSONArray("options")
        for (i in 0 until breakfast.length()) {
            breakfast.getJSONObject(i)
                .put("title", "花生酱拌面$i")
                .put("ingredients", JSONArray().put(JSONObject().put("name", "花生酱").put("grams", 20)))
        }
        val result = PlanParser.parse(
            root.toString(),
            target(),
            profile(allergiesJson = """["花生"]"""),
        )
        assertIssue(result, PlanIssueCode.NO_OPTIONS)
    }

    @Test
    fun filtersRecentDish() {
        val result = PlanParser.parse(
            validPlan().toString(),
            target(),
            profile(),
            recentDishes = listOf("breakfast方案1"),
        )
        val day = assertSuccess(result)
        assertEquals(1, day.meals[0].options.size)
        assertTrue(day.warnings.contains(PlanWarning.DUPLICATE_FILTERED))
    }

    @Test
    fun filtersDislikedFood() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(2)
            .getJSONArray("options").getJSONObject(0)
            .put("ingredients", JSONArray().put(JSONObject().put("name", "香菜").put("grams", 10)))
        val result = PlanParser.parse(
            root.toString(),
            target(),
            profile(dislikesJson = """["香菜"]"""),
        )
        val day = assertSuccess(result)
        assertTrue(day.warnings.contains(PlanWarning.DISLIKE_FILTERED))
    }

    @Test
    fun filtersMedicalClaim() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(1)
            .getJSONArray("options").getJSONObject(0).put("why", "可治疗血糖问题")
        val result = PlanParser.parse(root.toString(), target(), profile())
        val day = assertSuccess(result)
        assertTrue(day.warnings.contains(PlanWarning.MEDICAL_FILTERED))
    }

    @Test
    fun warnsButAcceptsLowProtein() {
        val root = validPlan()
        root.getJSONArray("meals").getJSONObject(0)
            .getJSONArray("options").getJSONObject(0).put("protein_g", 10)
        val day = assertSuccess(PlanParser.parse(root.toString(), target(), profile()))
        assertTrue(day.warnings.contains(PlanWarning.PROTEIN_LOW))
    }

    @Test
    fun rejectsInvalidFieldLengths() {
        val root = validPlan()
        val option = root.getJSONArray("meals").getJSONObject(0)
            .getJSONArray("options").getJSONObject(0)
        option.put("prep_min", 3)
            .put("steps", JSONArray().put("做"))
            .put("why", "好")
            .put("ingredients", JSONArray())
        val result = PlanParser.parse(root.toString(), target(), profile())
        val issues = (result as PlanParseResult.Invalid).issues.map { it.code }.toSet()
        assertTrue(PlanIssueCode.PREP_MIN in issues)
        assertTrue(PlanIssueCode.STEPS in issues)
        assertTrue(PlanIssueCode.WHY in issues)
        assertTrue(PlanIssueCode.INGREDIENTS in issues)
    }

    private fun assertSuccess(result: PlanParseResult): PlanDay {
        assertTrue(result is PlanParseResult.Success)
        return (result as PlanParseResult.Success).day
    }

    private fun assertIssue(result: PlanParseResult, code: PlanIssueCode) {
        assertTrue(result is PlanParseResult.Invalid)
        assertTrue((result as PlanParseResult.Invalid).issues.any { it.code == code })
    }

    @Test
    fun parsesSingleMealAndKeepsOnlyRequestedMeal() {
        val root = JSONObject()
            .put("meal", validPlan().getJSONArray("meals").getJSONObject(0))
            .put("daily_note", "外食点单备注")
        val result = PlanParser.parseMeal(
            raw = root.toString(),
            target = target(),
            profile = profile(),
            mealType = MealType.BREAKFAST,
        )
        val day = assertSuccess(result)
        assertEquals(1, day.meals.size)
        assertEquals(MealType.BREAKFAST, day.meals.first().type)
        assertEquals(2, day.meals.first().options.size)
        assertEquals(PlanSource.AI, day.toEntities(createdAt = 1L).first().source)
    }

    @Test
    fun rejectsSingleMealWithAvoidedDish() {
        val meal = validPlan().getJSONArray("meals").getJSONObject(0)
        val options = meal.getJSONArray("options")
        for (i in 0 until options.length()) {
            options.getJSONObject(i).put("title", "避开的菜$i")
        }
        val root = JSONObject().put("meal", meal).put("daily_note", "外食点单备注")
        val result = PlanParser.parseMeal(
            raw = root.toString(),
            target = target(),
            profile = profile(),
            mealType = MealType.BREAKFAST,
            avoidDishes = listOf("避开的菜0", "避开的菜1"),
        )
        assertTrue(result is PlanParseResult.Invalid)
    }

    private fun validPlan(): JSONObject {
        val root = JSONObject()
        val meals = JSONArray()
        val specs = listOf(
            MealType.BREAKFAST to 600,
            MealType.LUNCH to 800,
            MealType.DINNER to 600,
        )
        for ((type, kcal) in specs) {
            val options = JSONArray()
            for (i in 0 until 2) {
                options.put(
                    JSONObject()
                        .put("title", "${type.name.lowercase()}方案${i + 1}")
                        .put("kcal", kcal)
                        .put("protein_g", 30)
                        .put("fat_g", 20)
                        .put("carb_g", 60)
                        .put("prep_min", 15)
                        .put(
                            "ingredients",
                            JSONArray().put(
                                JSONObject().put("name", "食材${type.name}${i}").put("grams", 100),
                            ),
                        )
                        .put("steps", JSONArray().put("清洗食材").put("简单烹饪"))
                        .put("why", "高蛋白且饱腹感强"),
                )
            }
            meals.put(
                JSONObject()
                    .put("type", type.name.lowercase())
                    .put("options", options),
            )
        }
        root.put("meals", meals)
        root.put("daily_note", "全天饮水 1.5–2L，按计划吃。")
        return root
    }

    private fun target(): DailyTargetEntity = DailyTargetEntity(
        date = "2026-11-01",
        bmr = 1500.0,
        tdee = 2000.0,
        deficitKcal = 500.0,
        kcalTarget = 2000,
        proteinG = 120,
        fatG = 60,
        carbG = 250,
        fiberG = 30,
        splitJson = "[30,40,30]",
        rateKgWeek = 0.4,
        formulaVersion = "1.0.0",
        source = "FORMULA",
        createdAt = 0L,
    )

    private fun profile(
        allergiesJson: String = "[]",
        dislikesJson: String = "[]",
    ): UserProfileEntity = UserProfileEntity(
        sex = Sex.FEMALE,
        birthYear = 1998,
        heightCm = 170.0,
        currentWeightKg = 70.0,
        targetWeightKg = 65.0,
        activityLevel = ActivityLevel.LIGHT,
        pace = Pace.STANDARD,
        allergiesJson = allergiesJson,
        dislikesJson = dislikesJson,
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
