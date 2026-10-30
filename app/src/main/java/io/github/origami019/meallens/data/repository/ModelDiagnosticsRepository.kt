package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.AiCallDao
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiUsageSummary
import io.github.origami019.meallens.domain.ai.ConnectionTestOutcome
import io.github.origami019.meallens.domain.ai.ConnectionTestRunner
import io.github.origami019.meallens.domain.ai.ConnectionTestStatus
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates the S-11 probe with persisted settings and the local usage log.
 * Network calls themselves stay in [ConnectionTestRunner] and AiClient so the
 * same ai_call logging applies to tests as to real tasks.
 */
@Singleton
class ModelDiagnosticsRepository @Inject constructor(
    private val settings: AiSettingsRepository,
    private val runner: ConnectionTestRunner,
    private val aiCallDao: AiCallDao,
) {
    suspend fun test(provider: AiProvider): ConnectionTestOutcome {
        val card = settings.load().providers.first { it.catalog.provider == provider }
        val key = settings.getApiKey(provider)
        if (!card.hasApiKey || key.isNullOrBlank()) {
            return ConnectionTestOutcome(
                status = ConnectionTestStatus.ERROR,
                imageSupported = null,
                textLatencyMs = null,
                imageLatencyMs = null,
                message = "请先配置 API Key",
            )
        }

        val outcome = runner.run(provider, card.modelId, key)
        settings.saveTestResult(
            provider = provider,
            status = outcome.status.name,
            imageOk = outcome.imageSupported,
        )
        return outcome
    }

    suspend fun usageThisMonth(
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): AiUsageSummary {
        val start = today.withDayOfMonth(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        return aiCallDao.usageSince(start)
    }
}
