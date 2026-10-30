package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionTestRunnerTest {
    @Test
    fun textAndImageSuccessMarksCameraReady() = runBlocking {
        val client = FakeClient { request ->
            completion(request, latency = if (request.maxTokens == 5) 120 else 240)
        }
        val outcome = ConnectionTestRunner(client, TestImage(TEST_DATA_URL)).run(
            AiProvider.QWEN,
            "qwen3-omni-flash",
            "sk-test",
        )

        assertEquals(ConnectionTestStatus.OK, outcome.status)
        assertEquals(true, outcome.imageSupported)
        assertEquals(120L, outcome.textLatencyMs)
        assertEquals(240L, outcome.imageLatencyMs)
        assertEquals(2, client.requests.size)
        assertEquals(AiRole.TEST, client.requests[0].role)
        assertEquals("test-text-v1", client.requests[0].promptVersion)
        assertEquals(5, client.requests[0].maxTokens)
        assertEquals("test-image-v1", client.requests[1].promptVersion)
        assertEquals(TEST_DATA_URL, client.requests[1].messages.single().imageDataUrl)
    }

    @Test
    fun imageRejectionMarksTextOnlyWithoutFailingKey() = runBlocking {
        var calls = 0
        val client = FakeClient { request ->
            calls += 1
            if (calls == 2) throw AppError.ImageUnsupported
            completion(request, latency = 95)
        }
        val outcome = ConnectionTestRunner(client, TestImage(TEST_DATA_URL)).run(
            AiProvider.DEEPSEEK,
            "deepseek-flash",
            "sk-test",
        )

        assertEquals(ConnectionTestStatus.TEXT_ONLY, outcome.status)
        assertFalse(outcome.imageSupported!!)
        assertTrue(outcome.message.contains("不支持图片"))
    }

    @Test
    fun textAuthFailureDoesNotProbeImage() = runBlocking {
        val client = FakeClient { throw AppError.Auth(AiProvider.QWEN) }
        val outcome = ConnectionTestRunner(client, TestImage(TEST_DATA_URL)).run(
            AiProvider.QWEN,
            "qwen3-omni-flash",
            "sk-bad",
        )

        assertEquals(ConnectionTestStatus.AUTH, outcome.status)
        assertNull(outcome.imageSupported)
        assertEquals(1, client.requests.size)
    }

    @Test
    fun imageNetworkFailureKeepsTextSuccessMessageAndUnmarkedAbility() = runBlocking {
        var calls = 0
        val client = FakeClient { request ->
            calls += 1
            if (calls == 2) throw AppError.Timeout
            completion(request, latency = 80)
        }
        val outcome = ConnectionTestRunner(client, TestImage(TEST_DATA_URL)).run(
            AiProvider.QWEN,
            "qwen3-omni-flash",
            "sk-test",
        )

        assertEquals(ConnectionTestStatus.ERROR, outcome.status)
        assertNull(outcome.imageSupported)
        assertEquals(80L, outcome.textLatencyMs)
        assertTrue(outcome.message.contains("文字连接成功"))
        assertTrue(outcome.message.contains("超时"))
    }

    private fun completion(request: AiRequest, latency: Long): AiCompletion =
        AiCompletion(
            provider = request.provider,
            modelId = request.modelId,
            content = "OK",
            tokensIn = 2,
            tokensOut = 1,
            latencyMs = latency,
            finishReason = "stop",
        )

    private class FakeClient(
        private val handler: suspend (AiRequest) -> AiCompletion,
    ) : AiClient {
        val requests = mutableListOf<AiRequest>()

        override suspend fun complete(request: AiRequest): AiCompletion {
            requests += request
            return handler(request)
        }
    }

    private companion object {
        const val TEST_DATA_URL = "data:image/jpeg;base64,/9j/4AAQSkZJRg=="
    }
}
