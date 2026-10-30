package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.domain.ai.AppError
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiErrorMapperTest {
    @Test
    fun mapsAuthAndBalanceAndNotFound() {
        assertTrue(
            AiErrorMapper.fromHttp(401, "bad key", AiProvider.QWEN, "m") is AppError.Auth,
        )
        assertTrue(
            AiErrorMapper.fromHttp(402, "no money", AiProvider.QWEN, "m") is AppError.InsufficientBalance,
        )
        assertTrue(
            AiErrorMapper.fromHttp(404, "gone", AiProvider.QWEN, "m") is AppError.ModelNotFound,
        )
    }

    @Test
    fun mapsRateLimitAndServerErrors() {
        val rate = AiErrorMapper.fromHttp(429, "slow", AiProvider.QWEN, "m", retryAfterSec = 7)
        assertEquals(7, (rate as AppError.RateLimited).retryAfterSec)

        val server = AiErrorMapper.fromHttp(503, "boom", AiProvider.QWEN, "m")
        assertEquals(503, (server as AppError.ProviderServer).code)
    }

    @Test
    fun detectsImageUnsupportedOnlyForImageRelated400() {
        assertTrue(
            AiErrorMapper.fromHttp(
                400,
                """{"error":{"message":"model does not support image input"}}""",
                AiProvider.DEEPSEEK,
                "m",
            ) is AppError.ImageUnsupported,
        )
        assertTrue(
            AiErrorMapper.fromHttp(400, """{"error":{"message":"bad temperature"}}""", AiProvider.QWEN, "m")
                is AppError.InvalidResponse,
        )
    }

    @Test
    fun mapsTimeoutAndNoNetwork() {
        assertTrue(
            AiErrorMapper.fromNetwork(SocketTimeoutException("slow")) is AppError.Timeout,
        )
        assertTrue(
            AiErrorMapper.fromNetwork(UnknownHostException("dns")) is AppError.NoNetwork,
        )
        assertTrue(
            AiErrorMapper.fromNetwork(ConnectException("refused")) is AppError.NoNetwork,
        )
        assertTrue(
            AiErrorMapper.fromNetwork(IOException("other")) is AppError.NoNetwork,
        )
    }

    @Test
    fun errorCodesAreStableForLogging() {
        assertEquals("AUTH", AppError.Auth(AiProvider.QWEN).errorCode)
        assertEquals("INVALID_RESPONSE", AppError.InvalidResponse("bad").errorCode)
        assertEquals("PROVIDER_SERVER", AppError.ProviderServer(500).errorCode)
    }
}
