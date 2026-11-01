package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanRepositoryMergeTest {
    @Test
    fun refreshKeepsAdoptedMealAndReplacesOtherMeals() {
        val existing = listOf(
            plan(id = 1, type = MealType.BREAKFAST, option = 0, adopted = "entry-1"),
            plan(id = 2, type = MealType.BREAKFAST, option = 1),
            plan(id = 3, type = MealType.LUNCH, option = 0),
        )
        val generated = listOf(
            plan(id = 10, type = MealType.BREAKFAST, option = 0),
            plan(id = 11, type = MealType.BREAKFAST, option = 1),
            plan(id = 12, type = MealType.LUNCH, option = 0),
            plan(id = 13, type = MealType.LUNCH, option = 1),
            plan(id = 14, type = MealType.DINNER, option = 0),
            plan(id = 15, type = MealType.DINNER, option = 1),
        )

        val merged = mergeGeneratedPlans(existing, generated)

        assertEquals(setOf(1L, 2L, 12L, 13L, 14L, 15L), merged.map { it.id }.toSet())
        assertEquals("entry-1", merged.first { it.id == 1L }.adoptedEntryId)
        assertTrue(merged.none { it.id in 10L..11L })
    }

    @Test
    fun refreshReplacesEverythingWhenNothingIsAdopted() {
        val existing = listOf(plan(id = 1, type = MealType.BREAKFAST, option = 0))
        val generated = listOf(
            plan(id = 20, type = MealType.BREAKFAST, option = 0),
            plan(id = 21, type = MealType.BREAKFAST, option = 1),
        )

        val merged = mergeGeneratedPlans(existing, generated)

        assertEquals(setOf(20L, 21L), merged.map { it.id }.toSet())
    }

    private fun plan(
        id: Long,
        type: MealType,
        option: Int,
        adopted: String? = null,
    ) = MealPlanEntity(
        id = id,
        date = "2026-11-01",
        mealType = type,
        optionIndex = option,
        title = "测试方案",
        kcal = 500,
        proteinG = 20.0,
        fatG = 15.0,
        carbG = 60.0,
        prepMin = 20,
        ingredientsJson = "[]",
        stepsJson = "[]",
        why = "测试",
        source = PlanSource.AI,
        adoptedEntryId = adopted,
        createdAt = 0,
    )
}
