package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.domain.backup.WebDavConfig
import io.github.origami019.meallens.domain.backup.WebDavFailureKind
import io.github.origami019.meallens.domain.backup.WebDavStep
import io.github.origami019.meallens.domain.backup.WebDavStepStatus
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WebDavClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: WebDavClient

    private val config = WebDavConfig(
        url = "https://example.test/dav/",
        username = "meal@example.test",
        password = "app-password",
        remotePath = "MealLens",
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = WebDavClient(
            OkHttpClient.Builder()
                .callTimeout(2, TimeUnit.SECONDS)
                .build(),
        ).apply { baseUrlOverride = server.url("/dav/").toString() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fiveStepProbeSucceedsAndUsesBasicAuth() = runBlocking {
        enqueue(207)
        enqueue(201)
        enqueue(201)
        enqueue(201)
        enqueue(200, "meallens-probe")
        enqueue(204)

        val result = client.testConnection(config)

        assertTrue(result.failure?.message ?: "", result.success)
        assertEquals(5, result.steps.size)
        assertTrue(result.steps.all { it.status == WebDavStepStatus.OK })
        assertEquals(WebDavStep.DELETE, result.steps.last().step)

        val first = server.takeRequest()
        assertEquals("PROPFIND", first.method)
        assertEquals("/dav/", first.path)
        assertEquals("0", first.getHeader("Depth"))
        assertEquals(Credentials.basic(config.username, config.password), first.getHeader("Authorization"))

        assertEquals("/dav/MealLens", server.takeRequest().path)
        assertEquals("/dav/MealLens/backups", server.takeRequest().path)
        val write = server.takeRequest()
        assertEquals("/dav/MealLens/.probe", write.path)
        assertEquals("PUT", write.method)
        val read = server.takeRequest()
        assertEquals("/dav/MealLens/.probe", read.path)
        assertEquals("GET", read.method)
        assertEquals("DELETE", server.takeRequest().method)
    }

    @Test
    fun mkcol405IsTreatedAsExistingDirectory() = runBlocking {
        enqueue(207)
        enqueue(405)
        enqueue(201)
        enqueue(201)
        enqueue(200, "meallens-probe")
        enqueue(204)

        val result = client.testConnection(config)

        assertTrue(result.success)
        assertEquals(5, result.steps.size)
    }

    @Test
    fun configToStringNeverLeaksPassword() {
        assertFalse(config.toString().contains(config.password))
    }

    @Test
    fun unauthorizedStopsAtConnect() = runBlocking {
        enqueue(401)

        val result = client.testConnection(config)

        assertFalse(result.success)
        assertEquals(1, result.steps.size)
        assertEquals(WebDavFailureKind.AUTH, result.failure?.kind)
        assertEquals(401, result.failure?.httpCode)
    }

    @Test
    fun insufficientStorageMapsToWriteFailure() = runBlocking {
        enqueue(207)
        enqueue(201)
        enqueue(201)
        enqueue(507)

        val result = client.testConnection(config)

        assertFalse(result.success)
        assertEquals(3, result.steps.size)
        assertEquals(WebDavStep.WRITE, result.steps.last().step)
        assertEquals(WebDavFailureKind.INSUFFICIENT_STORAGE, result.failure?.kind)
        assertEquals(507, result.failure?.httpCode)
    }

    @Test
    fun deleteFailureIsWarningButTestSucceeds() = runBlocking {
        enqueue(207)
        enqueue(201)
        enqueue(201)
        enqueue(201)
        enqueue(200, "meallens-probe")
        enqueue(500)

        val result = client.testConnection(config)

        assertTrue(result.success)
        assertEquals(WebDavStepStatus.WARN, result.steps.last().status)
        assertEquals(WebDavStep.DELETE, result.steps.last().step)
    }

    @Test
    fun timeoutMapsToTimeoutFailure() = runBlocking {
        val timeoutClient = WebDavClient(
            OkHttpClient.Builder()
                .callTimeout(300, TimeUnit.MILLISECONDS)
                .build(),
        ).apply { baseUrlOverride = server.url("/dav/").toString() }
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE))

        val result = timeoutClient.testConnection(config)

        assertFalse(result.success)
        assertEquals(WebDavFailureKind.TIMEOUT, result.failure?.kind)
    }

    @Test
    fun uploadFallsBackToDirectPutWhenMoveIs405() = runBlocking {
        enqueue(201)
        enqueue(405)
        enqueue(201)

        client.uploadFile(config, "backups/2026/10/test.clb", byteArrayOf(1, 2, 3))

        assertEquals("/dav/MealLens/backups/2026/10/test.clb.tmp", server.takeRequest().path)
        assertEquals("MOVE", server.takeRequest().method)
        assertEquals("/dav/MealLens/backups/2026/10/test.clb", server.takeRequest().path)
    }

    private fun enqueue(code: Int, body: String = "") {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setBody(body),
        )
    }
}
