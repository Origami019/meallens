package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider

/**
 * The two supported OpenAI-compatible presets.
 *
 * This is deliberately a closed catalog: the app does not accept arbitrary
 * base URLs or providers. Request bodies must merge [extraBodyJson]; DeepSeek
 * returns an empty message when thinking mode consumes the token budget.
 */
enum class ModelCatalog(
    val provider: AiProvider,
    val displayName: String,
    val baseUrl: String,
    val defaultModelId: String,
    val keyUrl: String,
    val extraBodyJson: String,
    val visionMaxTokens: Int,
    val planMaxTokens: Int,
) {
    QWEN(
        provider = AiProvider.QWEN,
        displayName = "通义千问",
        baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        defaultModelId = "qwen3-omni-flash",
        keyUrl = "https://bailian.console.aliyun.com/",
        extraBodyJson = """{"enable_thinking":false}""",
        visionMaxTokens = 800,
        planMaxTokens = 3_000,
    ),
    DEEPSEEK(
        provider = AiProvider.DEEPSEEK,
        displayName = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        defaultModelId = "deepseek-flash",
        keyUrl = "https://platform.deepseek.com/api_keys",
        extraBodyJson = """{"thinking":{"type":"disabled"}}""",
        visionMaxTokens = 800,
        planMaxTokens = 4_000,
    ),
    ;

    companion object {
        fun fromProvider(provider: AiProvider): ModelCatalog =
            entries.first { it.provider == provider }
    }
}
