package io.github.origami019.meallens.data.secret

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.domain.secret.SecretStore
import java.io.IOException
import kotlinx.coroutines.flow.first

/**
 * DataStore only ever receives ciphertext. A corrupt or undecryptable value is
 * treated as "no key" so the user can replace it instead of crashing.
 */
class EncryptedSecretStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) : SecretStore {
    override suspend fun getApiKey(provider: AiProvider): String? {
        val encrypted = try {
            dataStore.data.first()[keyFor(provider)]
        } catch (e: IOException) {
            return null
        }
        if (encrypted.isNullOrBlank()) return null

        return try {
            cipher.decrypt(encrypted).ifBlank { null }
        } catch (e: SecretCipherException) {
            null
        }
    }

    override suspend fun saveApiKey(provider: AiProvider, apiKey: String) {
        val normalized = apiKey.trim()
        require(normalized.isNotEmpty()) { "API key must not be blank" }
        val encrypted = cipher.encrypt(normalized)
        dataStore.edit { preferences ->
            preferences[keyFor(provider)] = encrypted
        }
    }

    override suspend fun clearApiKey(provider: AiProvider) {
        dataStore.edit { preferences ->
            preferences.remove(keyFor(provider))
        }
    }

    override suspend fun hasApiKey(provider: AiProvider): Boolean =
        getApiKey(provider) != null

    private fun keyFor(provider: AiProvider) = when (provider) {
        AiProvider.QWEN -> QWEN_KEY
        AiProvider.DEEPSEEK -> DEEPSEEK_KEY
    }

    private companion object {
        val QWEN_KEY = stringPreferencesKey("qwen_api_key_enc")
        val DEEPSEEK_KEY = stringPreferencesKey("deepseek_api_key_enc")
    }
}
