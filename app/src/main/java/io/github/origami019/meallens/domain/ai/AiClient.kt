package io.github.origami019.meallens.domain.ai

/**
 * Generic OpenAI-compatible chat client. Task-specific prompt/JSON validation
 * lives above this interface so the client stays testable and provider-neutral.
 */
interface AiClient {
    suspend fun complete(request: AiRequest): AiCompletion
}
