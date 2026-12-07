package io.github.origami019.meallens.ui.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.repository.ProviderStatus
import io.github.origami019.meallens.domain.ai.ModelCatalog
import io.github.origami019.meallens.ui.assertClickableNodesHaveLabels
import io.github.origami019.meallens.ui.theme.MealLensTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModelSettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun switchingProviderCallsSelect() {
        var selected: AiProvider? = null
        compose.setContent {
            MealLensTheme {
                ModelSettingsScreen(
                    state = ModelSettingsUiState(
                        isLoading = false,
                        selectedProvider = AiProvider.QWEN,
                        providers = listOf(
                            ProviderStatus(
                                catalog = ModelCatalog.QWEN,
                                modelId = "qwen3-omni-flash",
                                hasApiKey = true,
                                isSelected = true,
                            ),
                            ProviderStatus(
                                catalog = ModelCatalog.DEEPSEEK,
                                modelId = "deepseek-flash",
                                hasApiKey = true,
                                isSelected = false,
                            ),
                        ),
                    ),
                    onBack = {},
                    onRetry = {},
                    onStartEditing = {},
                    onCancelEditing = {},
                    onModelIdChange = {},
                    onKeyChange = {},
                    onToggleVisibility = {},
                    onValidateAndSave = {},
                    onRequestClear = {},
                    onDismissClear = {},
                    onConfirmClear = {},
                    onSelect = { selected = it },
                    onTest = {},
                    onDismissError = {},
                )
            }
        }

        compose.assertClickableNodesHaveLabels()
        compose.onNodeWithText("通义千问").assertIsDisplayed()
        compose.onNodeWithText("设为当前").performClick()
        assertEquals(AiProvider.DEEPSEEK, selected)
    }
}
