package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiCallDao
import io.github.origami019.meallens.data.local.AiCallEntity
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiUsageSummary
import io.github.origami019.meallens.data.local.AiRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomAiCallLoggerTest {
    @Test
    fun recordMapsEveryAiCallColumn() = runBlocking {
        val dao = CapturingAiCallDao()
        val logger = RoomAiCallLogger(dao)

        logger.record(
            AiCallRecord(
                role = AiRole.VISION,
                provider = AiProvider.DEEPSEEK,
                model = "deepseek-chat",
                promptVersion = "vision-v1",
                tokensIn = 123,
                tokensOut = 45,
                latencyMs = 678,
                status = "SUCCESS",
                errorCode = null,
                entryId = "entry-42",
                planDate = "2026-10-30",
                createdAt = 1_000L,
            ),
        )

        val entity = dao.inserted.single()
        assertEquals(AiRole.VISION, entity.role)
        assertEquals(AiProvider.DEEPSEEK, entity.provider)
        assertEquals("deepseek-chat", entity.model)
        assertEquals("vision-v1", entity.promptVersion)
        assertEquals(123, entity.tokensIn)
        assertEquals(45, entity.tokensOut)
        assertEquals(678, entity.latencyMs)
        assertEquals("SUCCESS", entity.status)
        assertNull(entity.errorCode)
        assertEquals("entry-42", entity.entryId)
        assertEquals("2026-10-30", entity.planDate)
        assertEquals(1_000L, entity.createdAt)
    }

    private class CapturingAiCallDao : AiCallDao {
        val inserted = mutableListOf<AiCallEntity>()

        override fun observeRecent(limit: Int): Flow<List<AiCallEntity>> = flowOf(emptyList())

        override suspend fun countSince(since: Long): Int = inserted.size

        override suspend fun usageSince(since: Long): AiUsageSummary = AiUsageSummary(
            calls = inserted.size,
            tokensIn = inserted.sumOf { it.tokensIn ?: 0 }.toLong(),
            tokensOut = inserted.sumOf { it.tokensOut ?: 0 }.toLong(),
        )

        override suspend fun insert(call: AiCallEntity): Long {
            inserted += call
            return inserted.size.toLong()
        }
    }
}
