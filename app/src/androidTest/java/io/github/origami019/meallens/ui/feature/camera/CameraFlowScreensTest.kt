package io.github.origami019.meallens.ui.feature.camera

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.origami019.meallens.data.image.ProcessedMealImage
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.ui.assertClickableNodesHaveLabels
import io.github.origami019.meallens.ui.theme.MealLensTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraFlowScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private fun image(): ProcessedMealImage {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "camera-flow-test.jpg")
        context.assets.open("test_meal.jpg").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return ProcessedMealImage(
            uploadFile = file,
            previewFile = file,
            thumbFile = file,
            width = 256,
            height = 256,
            uploadBytes = file.length(),
            dHash = 0L,
        )
    }

    @Test
    fun confirmScreenExposesMealTypeAndAnalyze() {
        var mealType: MealType? = null
        var analyzed = false
        compose.setContent {
            MealLensTheme {
                CameraConfirmScreen(
                    image = image(),
                    mealType = MealType.LUNCH,
                    isAnalyzing = false,
                    analysisError = null,
                    onMealTypeChange = { mealType = it },
                    onAnalyze = { analyzed = true },
                    onBack = {},
                    onRetake = {},
                    onPickAnother = {},
                    onDone = {},
                )
            }
        }

        compose.assertClickableNodesHaveLabels()
        compose.onNodeWithText("确认餐食照片").assertIsDisplayed()
        compose.onNodeWithText("晚餐").performClick()
        assertEquals(MealType.DINNER, mealType)

        compose.onNodeWithText("开始识别").performClick()
        assertTrue(analyzed)
    }

    @Test
    fun resultScreenShowsTotalAndSaves() {
        var saved = false
        val draft = VisionDraft(
            dishName = "鸡腿饭",
            items = listOf(
                VisionDraftItem(
                    name = "鸡腿",
                    gramsText = "120",
                    referenceGrams = 120.0,
                    referenceKcal = 520.0,
                    referenceProteinG = 32.0,
                    referenceFatG = 14.0,
                    referenceCarbG = 60.0,
                    confidence = 0.8,
                ),
            ),
            confidence = 0.8,
            rangeLow = 480,
            rangeHigh = 560,
            originalTotalKcal = 520,
            uncertainties = emptyList(),
            questions = emptyList(),
            allergenHits = emptyList(),
            needsReview = false,
        )

        compose.setContent {
            MealLensTheme {
                VisionResultScreen(
                    draft = draft,
                    isSaving = false,
                    saveError = null,
                    saved = false,
                    onDishNameChange = {},
                    onItemNameChange = { _, _ -> },
                    onItemGramsChange = { _, _ -> },
                    onRemoveItem = {},
                    onSave = { saved = true },
                    onDone = {},
                    onBack = {},
                    onRetake = {},
                )
            }
        }

        compose.assertClickableNodesHaveLabels()
        compose.onNodeWithText("AI 识别结果").assertIsDisplayed()
        compose.onAllNodesWithText("520 kcal").onFirst().assertIsDisplayed()
        compose.onNodeWithText("保存到今日").performClick()
        assertTrue(saved)
    }
}
