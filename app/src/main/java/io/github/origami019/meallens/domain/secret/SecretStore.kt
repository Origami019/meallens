package io.github.origami019.meallens.domain.secret

import io.github.origami019.meallens.data.local.AiProvider

/**
 * Stores API keys encrypted-at-rest. Implementations must never log, back up,
 * or expose plaintext keys outside the request path.
 */
interface SecretStore {
    suspend fun getApiKey(provider: AiProvider): String?

    suspend fun saveApiKey(provider: AiProvider, apiKey: String)

    suspend fun clearApiKey(provider: AiProvider)

    suspend fun hasApiKey(provider: AiProvider): Boolean
}
