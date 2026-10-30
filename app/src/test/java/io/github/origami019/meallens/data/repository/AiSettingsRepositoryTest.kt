package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import io.github.origami019.meallens.domain.secret.SecretStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSettingsRepositoryTest {
    @Test
    fun defaultsToQwenWhenNothingIsSaved() = runBlocking {
        val repository = AiSettingsRepository(FakeMetaDao(), FakeSecretStore())

        val snapshot = repository.load()

        assertEquals(AiProvider.QWEN, snapshot.selectedProvider)
        assertFalse(snapshot.providers.first { it.catalog.provider == AiProvider.QWEN }.hasApiKey)
        assertFalse(snapshot.providers.first { it.catalog.provider == AiProvider.DEEPSEEK }.hasApiKey)
    }

    @Test
    fun reportsStoredKeysAndSelectedProvider() = runBlocking {
        val metaDao = FakeMetaDao().apply {
            upsert(AppMetaEntity("selected_ai_provider", AiProvider.DEEPSEEK.name))
        }
        val repository = AiSettingsRepository(
            metaDao,
            FakeSecretStore().apply { saveApiKey(AiProvider.DEEPSEEK, "sk-deepseek") },
        )

        val snapshot = repository.load()

        assertEquals(AiProvider.DEEPSEEK, snapshot.selectedProvider)
        assertTrue(snapshot.providers.first { it.catalog.provider == AiProvider.DEEPSEEK }.hasApiKey)
        assertTrue(snapshot.providers.first { it.catalog.provider == AiProvider.DEEPSEEK }.isSelected)
        assertFalse(snapshot.providers.first { it.catalog.provider == AiProvider.QWEN }.hasApiKey)
    }

    @Test
    fun selectingProviderPersistsForTheNextLoad() = runBlocking {
        val repository = AiSettingsRepository(FakeMetaDao(), FakeSecretStore())

        repository.selectProvider(AiProvider.DEEPSEEK)
        val snapshot = repository.load()

        assertEquals(AiProvider.DEEPSEEK, snapshot.selectedProvider)
        assertTrue(snapshot.providers.first { it.catalog.provider == AiProvider.DEEPSEEK }.isSelected)
    }

    @Test
    fun clearingTheSelectedProviderFallsBackToAConfiguredOne() = runBlocking {
        val store = FakeSecretStore().apply {
            saveApiKey(AiProvider.QWEN, "sk-qwen")
            saveApiKey(AiProvider.DEEPSEEK, "sk-deepseek")
        }
        val repository = AiSettingsRepository(FakeMetaDao(), store)
        repository.selectProvider(AiProvider.DEEPSEEK)

        repository.clearApiKey(AiProvider.DEEPSEEK)
        val snapshot = repository.load()

        assertEquals(AiProvider.QWEN, snapshot.selectedProvider)
        assertTrue(snapshot.providers.first { it.catalog.provider == AiProvider.QWEN }.isSelected)
    }

    @Test
    fun savingValidatedModelPersistsIdAndTimestamp() = runBlocking {
        val store = FakeSecretStore().apply { saveApiKey(AiProvider.QWEN, "sk-qwen") }
        val repository = AiSettingsRepository(FakeMetaDao(), store)

        repository.saveValidatedModel(
            provider = AiProvider.QWEN,
            modelId = "qwen3.8-flash",
            apiKey = null,
        )
        val snapshot = repository.load()

        val qwen = snapshot.providers.first { it.catalog.provider == AiProvider.QWEN }
        assertEquals("qwen3.8-flash", qwen.modelId)
        assertNotNull(qwen.lastValidatedAt)
    }

    @Test
    fun savingValidatedModelStoresANewKey() = runBlocking {
        val store = FakeSecretStore()
        val repository = AiSettingsRepository(FakeMetaDao(), store)

        repository.saveValidatedModel(
            provider = AiProvider.DEEPSEEK,
            modelId = "deepseek-chat",
            apiKey = "sk-new",
        )

        assertEquals("sk-new", store.getApiKey(AiProvider.DEEPSEEK))
    }

    @Test
    fun testResultPersistsAndClearingKeyResetsIt() = runBlocking {
        val store = FakeSecretStore().apply { saveApiKey(AiProvider.QWEN, "sk-qwen") }
        val repository = AiSettingsRepository(FakeMetaDao(), store)

        repository.saveTestResult(
            provider = AiProvider.QWEN,
            status = "OK",
            imageOk = true,
            testedAt = 1234L,
        )
        val tested = repository.load().providers.first { it.catalog.provider == AiProvider.QWEN }
        assertEquals("OK", tested.lastTestStatus)
        assertEquals(true, tested.imageOk)
        assertEquals(1234L, tested.lastTestAt)

        repository.clearApiKey(AiProvider.QWEN)
        val cleared = repository.load().providers.first { it.catalog.provider == AiProvider.QWEN }
        assertNull(cleared.lastTestStatus)
        assertNull(cleared.imageOk)
        assertNull(cleared.lastTestAt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun savingValidatedModelWithoutAKeyFails() = runBlocking {
        val repository = AiSettingsRepository(FakeMetaDao(), FakeSecretStore())

        repository.saveValidatedModel(
            provider = AiProvider.QWEN,
            modelId = "qwen3.8-flash",
            apiKey = null,
        )
    }

    private class FakeMetaDao : AppMetaDao {
        private val values = mutableMapOf<String, String>()

        override suspend fun get(key: String): String? = values[key]

        override suspend fun upsert(entity: AppMetaEntity) {
            values[entity.key] = entity.value
        }
    }

    private class FakeSecretStore : SecretStore {
        private val values = mutableMapOf<AiProvider, String>()

        override suspend fun getApiKey(provider: AiProvider): String? = values[provider]

        override suspend fun saveApiKey(provider: AiProvider, apiKey: String) {
            values[provider] = apiKey
        }

        override suspend fun clearApiKey(provider: AiProvider) {
            values.remove(provider)
        }

        override suspend fun hasApiKey(provider: AiProvider): Boolean =
            values[provider] != null
    }
}
