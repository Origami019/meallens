package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {
    @Test
    fun qwenUsesTheVerifiedCompatibleModeEndpoint() {
        val qwen = ModelCatalog.QWEN

        assertEquals(AiProvider.QWEN, qwen.provider)
        assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1", qwen.baseUrl)
        assertEquals("qwen3-omni-flash", qwen.defaultModelId)
        assertEquals("""{"enable_thinking":false}""", qwen.extraBodyJson)
    }

    @Test
    fun deepSeekAlwaysDisablesThinking() {
        val deepSeek = ModelCatalog.DEEPSEEK

        assertEquals(AiProvider.DEEPSEEK, deepSeek.provider)
        assertEquals("https://api.deepseek.com/v1", deepSeek.baseUrl)
        assertEquals("deepseek-flash", deepSeek.defaultModelId)
        assertEquals("""{"thinking":{"type":"disabled"}}""", deepSeek.extraBodyJson)
    }

    @Test
    fun tokenBudgetsMatchTheIntegrationSpec() {
        assertEquals(800, ModelCatalog.QWEN.visionMaxTokens)
        assertEquals(3_000, ModelCatalog.QWEN.planMaxTokens)
        assertEquals(800, ModelCatalog.DEEPSEEK.visionMaxTokens)
        assertEquals(4_000, ModelCatalog.DEEPSEEK.planMaxTokens)
    }

    @Test
    fun fromProviderMapsBothProviders() {
        assertEquals(ModelCatalog.QWEN, ModelCatalog.fromProvider(AiProvider.QWEN))
        assertEquals(ModelCatalog.DEEPSEEK, ModelCatalog.fromProvider(AiProvider.DEEPSEEK))
    }

    @Test
    fun catalogCoversEveryProvider() {
        assertEquals(
            AiProvider.entries.toSet(),
            ModelCatalog.entries.map { it.provider }.toSet(),
        )
    }
}
