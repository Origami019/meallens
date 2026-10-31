package io.github.origami019.meallens.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class VisionParserTest {

    @Test
    fun parsesItemsAndRecalculatesTotal() {
        val raw = """
            {
              "is_food": true,
              "dish_name": "番茄炒蛋盖饭",
              "items": [
                {"name":"米饭","grams":200,"kcal":260,"protein_g":5,"fat_g":1,"carb_g":56,"confidence":0.9},
                {"name":"番茄炒蛋","grams":250,"kcal":320,"protein_g":18,"fat_g":18,"carb_g":18,"confidence":0.7}
              ],
              "total": {"kcal": 999, "protein_g": 1, "fat_g": 1, "carb_g": 1},
              "range": {"kcal_low": 500, "kcal_high": 600},
              "confidence": 0.82,
              "uncertainties": [],
              "questions": []
            }
        """.trimIndent()

        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis

        assertEquals("番茄炒蛋盖饭", result.dishName)
        assertEquals(2, result.items.size)
        assertEquals(580, result.totalKcal)
        assertEquals(23.0, result.proteinG, 0.01)
        assertEquals(19.0, result.fatG, 0.01)
        assertEquals(74.0, result.carbG, 0.01)
        assertEquals(500, result.rangeLow)
        assertEquals(600, result.rangeHigh)
        assertTrue(result.uncertainties.any { it.contains("重算") })
        assertFalse(result.needsReview)
    }

    @Test
    fun notFoodReturnsNotFood() {
        val raw = """{"is_food":false,"items":[],"questions":["这不是食物"]}"""
        assertEquals(VisionOutcome.NotFood, VisionParser.parse(raw))
    }

    @Test
    fun synthesizesWholeMealWhenItemsAreEmpty() {
        val raw = """
            {"is_food":true,"dish_name":"牛肉面","items":[],
             "total":{"kcal":550,"protein_g":24,"fat_g":16,"carb_g":76},
             "confidence":0.6,"uncertainties":[],"questions":[]}
        """.trimIndent()

        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis

        assertEquals(1, result.items.size)
        assertEquals("整餐", result.items.single().name)
        assertEquals(550, result.totalKcal)
        assertEquals(24.0, result.proteinG, 0.01)
        assertEquals(16.0, result.fatG, 0.01)
        assertEquals(76.0, result.carbG, 0.01)
    }

    @Test
    fun clampsItemValues() {
        val raw = """
            {"is_food":true,"items":[
              {"name":"A","grams":-5,"kcal":2500,"protein_g":999,"fat_g":999,"carb_g":999,"confidence":3},
              {"name":"B","grams":5000,"kcal":-1}
            ],"confidence":0.5}
        """.trimIndent()

        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        val item = result.items.single()
        assertEquals("A", item.name)
        assertEquals(1.0, item.grams, 0.001)
        assertEquals(2000.0, item.kcal, 0.001)
        assertEquals(300.0, item.proteinG, 0.001)
        assertEquals(300.0, item.fatG, 0.001)
        assertEquals(300.0, item.carbG, 0.001)
        assertEquals(1.0, item.confidence, 0.001)
    }

    @Test
    fun defaultsAndRoundsRange() {
        val raw = """{"is_food":true,"items":[{"name":"饭","grams":300,"kcal":650}],"confidence":0.7}"""
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis

        assertEquals(550, result.rangeLow)
        assertEquals(750, result.rangeHigh)
        assertTrue(result.rangeLow < result.totalKcal)
        assertTrue(result.rangeHigh > result.totalKcal)
        assertEquals(0, result.rangeLow % 10)
        assertEquals(0, result.rangeHigh % 10)
    }

    @Test
    fun invalidRangeFallsBackToDefault() {
        val raw = """
            {"is_food":true,"items":[{"name":"饭","grams":300,"kcal":600}],
             "range":{"kcal_low":1000,"kcal_high":1000},"confidence":0.7}
        """.trimIndent()
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        assertTrue(result.rangeLow < result.totalKcal)
        assertTrue(result.rangeHigh > result.totalKcal)
    }

    @Test
    fun lowConfidenceAndQuestionsForceReview() {
        val raw = """
            {"is_food":true,"items":[{"name":"饭","grams":300,"kcal":600}],
             "confidence":0.3,"questions":["份量是多少？"]}
        """.trimIndent()
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        assertTrue(result.needsReview)
        assertEquals(listOf("份量是多少？"), result.questions)
    }

    @Test
    fun abnormalCaloriesForceReview() {
        val raw = """
            {"is_food":true,"items":[
              {"name":"A","grams":100,"kcal":2000},
              {"name":"B","grams":100,"kcal":2000}
            ],"confidence":0.9}
        """.trimIndent()
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        assertEquals(4000, result.totalKcal)
        assertTrue(result.needsReview)
        assertTrue(result.uncertainties.any { it.contains("异常") })
    }

    @Test
    fun capsAtTwentyItemsByCalories() {
        val items = (1..25).joinToString(",") {
            """{"name":"食物$it","grams":100,"kcal":${it * 10}}"""
        }
        val raw = """{"is_food":true,"items":[$items],"confidence":0.8}"""
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        assertEquals(20, result.items.size)
        assertEquals(3100, result.totalKcal)
        assertTrue(result.uncertainties.any { it.contains("20 项") })
    }

    @Test
    fun reportsAllergenHitsWithoutDroppingItem() {
        val raw = """
            {"is_food":true,"items":[
              {"name":"花生酱吐司","grams":80,"kcal":320},
              {"name":"牛奶","grams":200,"kcal":130}
            ],"confidence":0.8}
        """.trimIndent()
        val result = (VisionParser.parse(raw, setOf("花生", "乳制品")) as VisionOutcome.Success).analysis
        assertEquals(2, result.items.size)
        assertEquals(listOf("花生"), result.allergenHits)
    }

    @Test
    fun blankItemsWithoutTotalThrowsInvalidResponse() {
        val raw = """{"is_food":true,"items":[],"confidence":0.8}"""
        try {
            VisionParser.parse(raw)
            fail("expected InvalidResponse")
        } catch (_: AppError.InvalidResponse) {
            // expected
        }
    }

    @Test
    fun parsesFencedJson() {
        val raw = """
            ```json
            {"is_food":true,"dish_name":"沙拉","items":[{"name":"沙拉","grams":200,"kcal":180}],"confidence":0.6}
            ```
        """.trimIndent()
        val result = (VisionParser.parse(raw) as VisionOutcome.Success).analysis
        assertEquals("沙拉", result.dishName)
        assertEquals(180, result.totalKcal)
    }
}
