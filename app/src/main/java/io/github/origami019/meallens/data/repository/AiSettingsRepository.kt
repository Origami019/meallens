package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import io.github.origami019.meallens.domain.ai.ModelCatalog
import io.github.origami019.meallens.domain.secret.SecretStore
import javax.inject.Inject
import javax.inject.Singleton

data class ProviderStatus(
    val catalog: ModelCatalog,
    val modelId: String,
    val hasApiKey: Boolean,
    val isSelected: Boolean,
    val lastValidatedAt: Long? = null,
    val imageOk: Boolean? = null,
    val lastTestAt: Long? = null,
    val lastTestStatus: String? = null,
)

data class AiSettingsSnapshot(
    val selectedProvider: AiProvider,
    val providers: List<ProviderStatus>,
)

@Singleton
class AiSettingsRepository @Inject constructor(
    private val appMetaDao: AppMetaDao,
    private val secretStore: SecretStore,
) {
    suspend fun load(): AiSettingsSnapshot {
        val selected = appMetaDao.get(SELECTED_PROVIDER_KEY).toProvider()
        return AiSettingsSnapshot(
            selectedProvider = selected,
            providers = ModelCatalog.entries.map { catalog ->
                ProviderStatus(
                    catalog = catalog,
                    modelId = appMetaDao.get(modelIdKey(catalog.provider))
                        .orEmpty()
                        .ifBlank { catalog.defaultModelId },
                    hasApiKey = secretStore.hasApiKey(catalog.provider),
                    isSelected = catalog.provider == selected,
                    lastValidatedAt = appMetaDao.get(validatedAtKey(catalog.provider))
                        ?.toLongOrNull(),
                    imageOk = appMetaDao.get(imageOkKey(catalog.provider))
                        ?.toBooleanStrictOrNull(),
                    lastTestAt = appMetaDao.get(lastTestAtKey(catalog.provider))
                        ?.toLongOrNull(),
                    lastTestStatus = appMetaDao.get(lastTestStatusKey(catalog.provider))
                        ?.takeIf { it.isNotBlank() && it != UNTESTED },
                )
            },
        )
    }

    suspend fun getApiKey(provider: AiProvider): String? = secretStore.getApiKey(provider)

    suspend fun saveApiKey(provider: AiProvider, apiKey: String) {
        secretStore.saveApiKey(provider, apiKey)
    }

    /**
     * Only called after a successful network validation, so the model ID shown
     * in the UI always corresponds to a combination that has been tested.
     */
    suspend fun saveValidatedModel(
        provider: AiProvider,
        modelId: String,
        apiKey: String?,
    ) {
        val normalizedModel = modelId.trim()
        require(normalizedModel.isNotEmpty()) { "Model ID must not be blank" }
        if (!apiKey.isNullOrBlank()) {
            secretStore.saveApiKey(provider, apiKey)
        }
        require(secretStore.hasApiKey(provider)) { "API key must exist before saving a model" }

        appMetaDao.upsert(AppMetaEntity(key = modelIdKey(provider), value = normalizedModel))
        appMetaDao.upsert(
            AppMetaEntity(
                key = validatedAtKey(provider),
                value = System.currentTimeMillis().toString(),
            ),
        )
        clearTestState(provider)
    }

    suspend fun saveTestResult(
        provider: AiProvider,
        status: String,
        imageOk: Boolean?,
        testedAt: Long = System.currentTimeMillis(),
    ) {
        appMetaDao.upsert(AppMetaEntity(key = lastTestStatusKey(provider), value = status))
        appMetaDao.upsert(AppMetaEntity(key = lastTestAtKey(provider), value = testedAt.toString()))
        appMetaDao.upsert(
            AppMetaEntity(key = imageOkKey(provider), value = imageOk?.toString().orEmpty()),
        )
        if (status == "OK" || status == "TEXT_ONLY") {
            appMetaDao.upsert(AppMetaEntity(key = validatedAtKey(provider), value = testedAt.toString()))
        }
    }

    suspend fun clearApiKey(provider: AiProvider) {
        clearTestState(provider)
        secretStore.clearApiKey(provider)

        val selected = appMetaDao.get(SELECTED_PROVIDER_KEY).toProvider()
        if (selected == provider) {
            val fallback = ModelCatalog.entries
                .firstOrNull { it.provider != provider && secretStore.hasApiKey(it.provider) }
                ?.provider
                ?: AiProvider.QWEN
            appMetaDao.upsert(
                AppMetaEntity(key = SELECTED_PROVIDER_KEY, value = fallback.name),
            )
        }
    }

    suspend fun selectProvider(provider: AiProvider) {
        appMetaDao.upsert(
            AppMetaEntity(key = SELECTED_PROVIDER_KEY, value = provider.name),
        )
    }

    private fun String?.toProvider(): AiProvider =
        AiProvider.entries.firstOrNull { it.name == this } ?: AiProvider.QWEN

    private fun modelIdKey(provider: AiProvider): String = "model_id_${provider.name.lowercase()}"

    private fun validatedAtKey(provider: AiProvider): String =
        "model_validated_at_${provider.name.lowercase()}"

    private fun imageOkKey(provider: AiProvider): String =
        "${provider.name.lowercase()}_image_ok"

    private fun lastTestAtKey(provider: AiProvider): String =
        "${provider.name.lowercase()}_last_test_at"

    private fun lastTestStatusKey(provider: AiProvider): String =
        "${provider.name.lowercase()}_last_test_status"

    private suspend fun clearTestState(provider: AiProvider) {
        appMetaDao.upsert(AppMetaEntity(key = lastTestStatusKey(provider), value = UNTESTED))
        appMetaDao.upsert(AppMetaEntity(key = lastTestAtKey(provider), value = ""))
        appMetaDao.upsert(AppMetaEntity(key = imageOkKey(provider), value = ""))
    }

    private companion object {
        const val SELECTED_PROVIDER_KEY = "selected_ai_provider"
        const val UNTESTED = "UNTESTED"
    }
}
