package io.github.origami019.meallens.ui.feature.camera

import io.github.origami019.meallens.domain.ai.VisionAnalysis
import io.github.origami019.meallens.domain.ai.VisionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VisionDraftTest {

    private fun analysis(
        items: List<VisionItem> = listOf(
            VisionItem("鸡腿", 100.0, 200.0, 10.0, 5.0, 20.0, 0.8),
        ),
    ) = VisionAnalysis(
        dishName = "测试餐",
        items = items,
        totalKcal = items.sumOf { it.kcal }.toInt(),
        proteinG = items.sumOf { it.proteinG },
        fatG = items.sumOf { it.fatG },
        carbG = items.sumOf { it.carbG },
        rangeLow = 180,
        rangeHigh = 220,
        confidence = 0.8,
        uncertainties = emptyList(),
        questions = emptyList(),
        allergenHits = emptyList(),
        needsReview = false,
    )

    @Test
    fun editingGramsRescalesEnergyMacrosAndRange() {
        val draft = VisionDraft.from(analysis())
        val item = draft.items.first()

        val edited = draft.withItemGrams(item.id, "200")

        assertEquals(400, edited.totalKcal)
        assertEquals(20.0, edited.proteinG, 0.001)
        assertEquals(10.0, edited.fatG, 0.001)
        assertEquals(40.0, edited.carbG, 0.001)
        assertEquals(360, edited.editedRangeLow)
        assertEquals(440, edited.editedRangeHigh)
        assertNull(edited.validationError())
    }

    @Test
    fun wholeMealItemDoesNotScaleWithGrams() {
        val draft = VisionDraft.from(
            analysis(
                items = listOf(
                    VisionItem("整餐", 0.0, 300.0, 20.0, 10.0, 30.0, 0.4),
                ),
            ),
        )
        val item = draft.items.first()
        val edited = draft.withItemGrams(item.id, "500")

        assertEquals(300, edited.totalKcal)
        assertEquals(0.0, edited.items.first().grams, 0.001)
        assertEquals(20.0, edited.proteinG, 0.001)
    }

    @Test
    fun invalidDraftHasValidationMessage() {
        val draft = VisionDraft.from(analysis())
        val blankName = draft.withDishName("  ")
        val zeroGrams = draft.withItemGrams(draft.items.first().id, "0")

        assertNotNull(blankName.validationError())
        assertNotNull(zeroGrams.validationError())
    }

    @Test
    fun foodItemsKeepRoundOrderAndScaledValues() {
        val draft = VisionDraft.from(analysis())
        val edited = draft.withItemGrams(draft.items.first().id, "200")
        val foodItems = edited.toFoodItems("entry-1")

        assertEquals(1, foodItems.size)
        assertEquals("鸡腿", foodItems.first().name)
        assertEquals(200.0, foodItems.first().grams, 0.001)
        assertEquals(400.0, foodItems.first().kcal, 0.001)
        assertEquals("AI", foodItems.first().source)
    }
}
