package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.domain.ai.ModelCatalog
import io.github.origami019.meallens.domain.ai.ModelValidationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class OpenAiModelValidatorTest {
    private lateinit var server: MockWebServer
    private lateinit var validator: OpenAiModelValidator

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        validator = OpenAiModelValidator(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun sendsModelAndReturnsContent() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"content":"OK"}}]}"""),
        )

        val result = validator.validateAt(
            catalog = ModelCatalog.QWEN,
            apiKey = "sk-test",
            modelId = "qwen3.8-flash",
            baseUrl = server.url("/").toString(),
        )

        assertEquals("OK", result.reply)
        assertTrue(result.latencyMs >= 1)

        val request = server.takeRequest()
        assertEquals("/chat/completions", request.path)
        assertEquals("Bearer sk-test", request.getHeader("Authorization"))
        val body = JSONObject(request.body.readUtf8())
        assertEquals("qwen3.8-flash", body.getString("model"))
        assertEquals(16, body.getInt("max_tokens"))
        assertTrue(!body.has("thinking"))
    }

    @Test
    fun deepSeekRequestKeepsThinkingDisabled() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"content":"OK"}}]}"""),
        )

        validator.validateAt(
            catalog = ModelCatalog.DEEPSEEK,
            apiKey = "sk-ds",
            modelId = "deepseek-chat",
            baseUrl = server.url("/").toString(),
        )

        val body = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals("disabled", body.getJSONObject("thinking").getString("type"))
    }

    @Test
    fun unauthorizedMapsToApiKeyError() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"message":"Invalid API key"}}"""),
        )

        assertValidationErrorContains("API Key 无效")
    }

    @Test
    fun notFoundMapsToModelError() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setBody("""{"error":{"message":"model not found"}}"""),
        )

        assertValidationErrorContains("模型或接口不存在")
    }

    @Test
    fun emptyChoicesMapsToEmptyResponseError() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[]}"""),
        )

        assertValidationErrorContains("模型返回为空")
    }

    private suspend fun assertValidationErrorContains(expected: String) {
        try {
            validator.validateAt(
                catalog = ModelCatalog.QWEN,
                apiKey = "sk-test",
                modelId = "qwen3.8-flash",
                baseUrl = server.url("/").toString(),
            )
            fail("Expected ModelValidationException")
        } catch (e: ModelValidationException) {
            assertTrue("Expected '$expected' in '${e.message}'", e.message.orEmpty().contains(expected))
        }
    }
}
