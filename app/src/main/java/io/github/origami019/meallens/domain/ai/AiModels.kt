package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole

/**
 * A single chat message. Text-only messages use a string content; a message
 * with [imageDataUrl] becomes a multipart content array (text first, image
 * second), matching the OpenAI-compatible vision format.
 */
data class AiMessage(
    val role: String,
    val text: String? = null,
    val imageDataUrl: String? = null,
) {
    companion object {
        fun system(text: String): AiMessage = AiMessage(role = "system", text = text)

        fun user(text: String): AiMessage = AiMessage(role = "user", text = text)

        fun userWithImage(text: String, imageDataUrl: String): AiMessage =
            AiMessage(role = "user", text = text, imageDataUrl = imageDataUrl)
    }
}

data class AiRequest(
    val provider: AiProvider,
    val modelId: String,
    val apiKey: String,
    val role: AiRole,
    val promptVersion: String,
    val messages: List<AiMessage>,
    val maxTokens: Int,
    val temperature: Double = 0.2,
    val entryId: String? = null,
    val planDate: String? = null,
)

data class AiCompletion(
    val provider: AiProvider,
    val modelId: String,
    val content: String,
    val tokensIn: Int?,
    val tokensOut: Int?,
    val latencyMs: Long,
    val finishReason: String?,
)
