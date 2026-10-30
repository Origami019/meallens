package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiCallDao
import io.github.origami019.meallens.data.local.AiCallEntity
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole
import javax.inject.Inject
import javax.inject.Singleton

data class AiCallRecord(
    val role: AiRole,
    val provider: AiProvider,
    val model: String,
    val promptVersion: String,
    val tokensIn: Int?,
    val tokensOut: Int?,
    val latencyMs: Long,
    val status: String,
    val errorCode: String?,
    val entryId: String?,
    val planDate: String?,
    val createdAt: Long,
)

interface AiCallLogger {
    suspend fun record(record: AiCallRecord)
}

@Singleton
class RoomAiCallLogger @Inject constructor(
    private val aiCallDao: AiCallDao,
) : AiCallLogger {
    override suspend fun record(record: AiCallRecord) {
        aiCallDao.insert(
            AiCallEntity(
                role = record.role,
                provider = record.provider,
                model = record.model,
                promptVersion = record.promptVersion,
                tokensIn = record.tokensIn,
                tokensOut = record.tokensOut,
                latencyMs = record.latencyMs,
                status = record.status,
                errorCode = record.errorCode,
                entryId = record.entryId,
                planDate = record.planDate,
                createdAt = record.createdAt,
            ),
        )
    }
}
