package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.domain.ai.AppError
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object AiErrorMapper {
    fun fromHttp(
        statusCode: Int,
        responseBody: String,
        provider: AiProvider,
        modelId: String,
        retryAfterSec: Int? = null,
    ): AppError {
        if ((statusCode == 400 || statusCode == 422) && looksLikeImageError(responseBody)) {
            return AppError.ImageUnsupported
        }
        return when (statusCode) {
            400 -> AppError.InvalidResponse("请求被模型拒绝")
            401, 403 -> AppError.Auth(provider)
            402 -> AppError.InsufficientBalance
            404 -> AppError.ModelNotFound(modelId)
            429 -> AppError.RateLimited(retryAfterSec)
            in 500..599 -> AppError.ProviderServer(statusCode)
            else -> AppError.InvalidResponse("HTTP $statusCode")
        }
    }

    fun fromNetwork(error: IOException): AppError = when (error) {
        is SocketTimeoutException, is InterruptedIOException -> AppError.Timeout
        is UnknownHostException, is ConnectException -> AppError.NoNetwork
        else -> AppError.NoNetwork
    }

    private fun looksLikeImageError(body: String): Boolean {
        val normalized = body.lowercase()
        return listOf("image", "vision", "multimodal", "image_url").any(normalized::contains)
    }
}
