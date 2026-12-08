package io.github.origami019.meallens.ui.feature.plan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.ui.assertClickableNodesHaveLabels
import io.github.origami019.meallens.ui.theme.MealLensTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun plan(
        id: Long,
        mealType: MealType,
        title: String,
        optionIndex: Int = 0,
    ) = MealPlanEntity(
        id = id,
        date = "2026-11-18",
        mealType = mealType,
        optionIndex = optionIndex,
        title = title,
        kcal = 520,
        proteinG = 32.0,
        fatG = 14.0,
        carbG = 60.0,
        prepMin = 20,
        ingredientsJson = "[]",
        stepsJson = "[]",
        why = "蛋白质充足",
        source = PlanSource.OFFLINE,
        createdAt = 0L,
    )

    @Test
    fun mealCardActionsCallTheirCallbacks() {
        var swapped: MealType? = null
        var adoptedId: Long? = null
        var selectedMeal: MealType? = null

        compose.setContent {
            MealLensTheme {
                PlanScreen(
                    state = PlanUiState(
                        date = "2026-11-18",
                        plans = listOf(
                            plan(42L, MealType.BREAKFAST, "番茄鸡蛋饭"),
                            plan(43L, MealType.BREAKFAST, "番茄鸡蛋面", optionIndex = 1),
                        ),
                        source = PlanSource.OFFLINE,
                        isLoading = false,
                    ),
                    onPreviousDay = {},
                    onNextDay = {},
                    onToday = {},
                    onSelectMeal = { selectedMeal = it },
                    onRefresh = {},
                    onSwap = { swapped = it },
                    onPrevious = {},
                    onNext = {},
                    onDetail = {},
                    onAdopt = { adoptedId = it.id },
                    onUndo = { _, _ -> },
                    onRetry = {},
                    onOpenProfile = {},
                )
            }
        }

        compose.assertClickableNodesHaveLabels()
        compose.onNodeWithText("番茄鸡蛋饭").assertIsDisplayed()
        compose.onNodeWithText("看上一个").assertIsNotEnabled()
        compose.onNodeWithText("看下一个").assertIsNotEnabled()
        compose.onNodeWithText("换一换").performClick()
        assertEquals(MealType.BREAKFAST, swapped)

        compose.onNodeWithText("就吃这个").performClick()
        assertEquals(42L, adoptedId)

        compose.onNodeWithText("晚餐").performClick()
        assertEquals(MealType.DINNER, selectedMeal)
    }
}
