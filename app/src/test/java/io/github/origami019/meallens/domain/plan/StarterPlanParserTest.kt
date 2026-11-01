package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.PlanSource
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterPlanParserTest {
    private val raw: String = File("src/main/assets/starter_plans.json").readText()

    @Test
    fun assetHasSevenDaysWithThreeMealsAndTwoOptions() {
        val root = JSONObject(raw)
        val days = root.getJSONArray("days")
        assertEquals(7, days.length())
        for (index in 0 until days.length()) {
            val day = days.getJSONObject(index)
            assertEquals(3, day.getJSONArray("meals").length())
            for (mealIndex in 0 until 3) {
                val meal = day.getJSONArray("meals").getJSONObject(mealIndex)
                assertEquals(2, meal.getJSONArray("options").length())
            }
        }
    }

    @Test
    fun allWeekdaysParseToOfflinePlansNearBaseTarget() {
        val monday = LocalDate.of(2026, 11, 2)
        for (offset in 0 until 7) {
            val date = monday.plusDays(offset.toLong())
            val plan = StarterPlanParser.parse(
                raw = raw,
                date = date.toString(),
                target = target(date.toString(), 2000),
            )
            assertNotNull("weekday $offset should parse", plan)
            plan!!
            assertEquals(PlanSource.OFFLINE, plan.source)
            assertEquals(StarterPlanParser.VERSION, plan.promptVersion)
            assertEquals(3, plan.meals.size)
            assertTrue(plan.meals.all { it.options.size == 2 })
            assertEquals(6, plan.toEntities().size)
            val combos = combinations(plan)
            assertTrue(combos.all { it in 1900..2100 })
        }
    }

    @Test
    fun scalesToUserTargetAndKeepsEightCombinationsClose() {
        val date = "2026-11-02"
        val target = target(date, kcal = 1650, protein = 126, fat = 46, carb = 186)
        val plan = StarterPlanParser.parse(raw, date, target)!!
        val combos = combinations(plan)
        assertTrue(combos.all { abs(it - 1650) <= (1650 * 0.05).toInt() })
        assertEquals(6, plan.toEntities().size)
        val targets = PlanTargets.from(target).associateBy { it.type }
        for (meal in plan.meals) {
            assertEquals(targets.getValue(meal.type).kcal, meal.kcalTarget)
            assertTrue(
                meal.options.all { option ->
                    option.kcal in (meal.kcalTarget * 0.85).toInt()..(meal.kcalTarget * 1.15).toInt()
                },
            )
        }
    }

    @Test
    fun invalidJsonReturnsNull() {
        assertEquals(null, StarterPlanParser.parse("{", "2026-11-02", target("2026-11-02")))
    }

    private fun combinations(plan: PlanDay): List<Int> {
        val kcalPerMeal = plan.meals.map { meal -> meal.options.map { it.kcal } }
        return listOf(
            kcalPerMeal[0][0] + kcalPerMeal[1][0] + kcalPerMeal[2][0],
            kcalPerMeal[0][0] + kcalPerMeal[1][0] + kcalPerMeal[2][1],
            kcalPerMeal[0][0] + kcalPerMeal[1][1] + kcalPerMeal[2][0],
            kcalPerMeal[0][0] + kcalPerMeal[1][1] + kcalPerMeal[2][1],
            kcalPerMeal[0][1] + kcalPerMeal[1][0] + kcalPerMeal[2][0],
            kcalPerMeal[0][1] + kcalPerMeal[1][0] + kcalPerMeal[2][1],
            kcalPerMeal[0][1] + kcalPerMeal[1][1] + kcalPerMeal[2][0],
            kcalPerMeal[0][1] + kcalPerMeal[1][1] + kcalPerMeal[2][1],
        )
    }

    private fun target(
        date: String,
        kcal: Int = 2000,
        protein: Int = 120,
        fat: Int = 60,
        carb: Int = 250,
    ) = DailyTargetEntity(
        date = date,
        bmr = 1500.0,
        tdee = 2000.0,
        deficitKcal = 500.0,
        kcalTarget = kcal,
        proteinG = protein,
        fatG = fat,
        carbG = carb,
        fiberG = 30,
        splitJson = "[30,40,30]",
        rateKgWeek = 0.4,
        formulaVersion = "1.0.0",
        source = "FORMULA",
        createdAt = 0L,
    )
}
