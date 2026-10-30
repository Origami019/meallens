package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole
import io.github.origami019.meallens.domain.ai.AiMessage
import io.github.origami019.meallens.domain.ai.AiRequest
import io.github.origami019.meallens.domain.ai.AppError
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenAiCompatibleClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OpenAiCompatibleClient
    private lateinit var logger: FakeAiCallLogger

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        logger = FakeAiCallLogger()
        client = OpenAiCompatibleClient(
            httpClient = OkHttpClient.Builder()
                .callTimeout(2, TimeUnit.SECONDS)
                .build(),
            callLogger = logger,
        ).apply {
            baseUrlOverride = server.url("/").toString()
            retryDelayMs = 0
            jitterMillis = { 0 }
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun successRecordsUsageAndSendsExpectedRequest() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"choices":[{"message":{"content":"OK"},"finish_reason":"stop"}],
                   "usage":{"prompt_tokens":11,"completion_tokens":3}}""",
            ),
        )

        val result = client.complete(request())

        assertEquals("OK", result.content)
        assertEquals(11, result.tokensIn)
        assertEquals(3, result.tokensOut)
        assertEquals("stop", result.finishReason)
        assertEquals(1, logger.records.size)
        assertEquals("SUCCESS", logger.records.single().status)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/chat/completions", recorded.path)
        assertEquals("Bearer sk-test", recorded.getHeader("Authorization"))
        assertEquals("MealLens/0.1 (Android)", recorded.getHeader("User-Agent"))
        val body = JSONObject(recorded.body.readUtf8())
        assertEquals("qwen3.8-flash", body.getString("model"))
        assertEquals(64, body.getInt("max_tokens"))
        assertEquals(0.2, body.getDouble("temperature"), 0.0001)
        assertEquals(false, body.getBoolean("stream"))
        assertTrue(!body.has("thinking"))
    }

    @Test
    fun deepSeekKeepsThinkingDisabled() = runBlocking {
        server.enqueue(jsonResponse("""{"choices":[{"message":{"content":"OK"}}]}"""))

        client.complete(request(provider = AiProvider.DEEPSEEK, modelId = "deepseek-chat"))

        val body = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals("disabled", body.getJSONObject("thinking").getString("type"))
    }

    @Test
    fun joinsArrayContentParts() = runBlocking {
        server.enqueue(
            jsonResponse(
                """{"choices":[{"message":{"content":[
                    {"type":"text","text":"番"},
                    {"type":"text","text":"茄"}
                ]}}]}""",
            ),
        )

        assertEquals("番茄", client.complete(request()).content)
    }

    @Test
    fun emptyContentIsInvalidResponseAndIsLogged() = runBlocking {
        server.enqueue(jsonResponse("""{"choices":[{"message":{"content":""}}]}"""))

        val error = failure { client.complete(request()) }

        assertTrue(error is AppError.InvalidResponse)
        assertEquals(1, server.requestCount)
        assertEquals("FAILED", logger.records.single().status)
        assertEquals("INVALID_RESPONSE", logger.records.single().errorCode)
    }

    @Test
    fun unauthorizedIsNotRetried() = runBlocking {
        server.enqueue(jsonResponse("""{"error":{"message":"bad key"}}""", code = 401))

        val error = failure { client.complete(request()) }

        assertTrue(error is AppError.Auth)
        assertEquals(1, server.requestCount)
        assertEquals("AUTH", logger.records.single().errorCode)
    }

    @Test
    fun rateLimitIsRetriedOnceAndSucceeds() = runBlocking {
        server.enqueue(
            jsonResponse("""{"error":{"message":"slow down"}}""", code = 429)
                .addHeader("Retry-After", "0"),
        )
        server.enqueue(jsonResponse("""{"choices":[{"message":{"content":"OK"}}]}"""))

        val result = client.complete(request())

        assertEquals("OK", result.content)
        assertEquals(2, server.requestCount)
        assertEquals(2, logger.records.size)
        assertEquals("FAILED", logger.records[0].status)
        assertEquals("SUCCESS", logger.records[1].status)
    }

    @Test
    fun serverErrorRetriesOnceThenSurfacesProviderError() = runBlocking {
        server.enqueue(jsonResponse("""{"error":{"message":"boom"}}""", code = 503))
        server.enqueue(jsonResponse("""{"error":{"message":"boom"}}""", code = 503))

        val error = failure { client.complete(request()) }

        assertTrue(error is AppError.ProviderServer)
        assertEquals(2, server.requestCount)
        assertEquals(2, logger.records.size)
        assertEquals("PROVIDER_SERVER", logger.records.last().errorCode)
    }

    @Test
    fun malformedJsonIsInvalidResponse() = runBlocking {
        server.enqueue(jsonResponse("not a json object"))

        val error = failure { client.complete(request()) }

        assertTrue(error is AppError.InvalidResponse)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun paymentRequiredIsInsufficientBalance() = runBlocking {
        server.enqueue(jsonResponse("""{"error":{"message":"no balance"}}""", code = 402))

        val error = failure { client.complete(request()) }

        assertTrue(error is AppError.InsufficientBalance)
        assertEquals(1, server.requestCount)
    }

    private fun request(
        provider: AiProvider = AiProvider.QWEN,
        modelId: String = "qwen3.8-flash",
    ): AiRequest = AiRequest(
        provider = provider,
        modelId = modelId,
        apiKey = "sk-test",
        role = AiRole.VISION,
        promptVersion = "vision-v1",
        messages = listOf(AiMessage.user("这张图是什么？")),
        maxTokens = 64,
        temperature = 0.2,
        entryId = "entry-1",
    )

    private fun jsonResponse(body: String, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    private suspend fun failure(block: suspend () -> Unit): Throwable? =
        runCatching { block() }.exceptionOrNull()
}

private class FakeAiCallLogger : AiCallLogger {
    val records = mutableListOf<AiCallRecord>()

    override suspend fun record(record: AiCallRecord) {
        records += record
    }
}
