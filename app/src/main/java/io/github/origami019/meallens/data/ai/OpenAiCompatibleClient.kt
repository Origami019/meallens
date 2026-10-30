package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.domain.ai.AiClient
import io.github.origami019.meallens.domain.ai.AiCompletion
import io.github.origami019.meallens.domain.ai.AiRequest
import io.github.origami019.meallens.domain.ai.AppError
import io.github.origami019.meallens.domain.ai.ModelCatalog
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

@Singleton
class OpenAiCompatibleClient @Inject constructor(
    private val httpClient: OkHttpClient,
    private val callLogger: AiCallLogger,
) : AiClient {
    /** Overridable in unit tests to point at MockWebServer. */
    internal var baseUrlOverride: String? = null
    internal var retryDelayMs: Long = 1_000L
    internal var jitterMillis: () -> Long = { Random.nextLong(0, 301) }

    override suspend fun complete(request: AiRequest): AiCompletion = withContext(Dispatchers.IO) {
        check(request.apiKey.isNotBlank()) { "API key is blank" }
        check(request.modelId.isNotBlank()) { "Model id is blank" }
        check(request.maxTokens > 0) { "max_tokens must be positive" }

        val catalog = ModelCatalog.fromProvider(request.provider)
        val body = try {
            ChatRequestDto(
                model = request.modelId.trim(),
                messages = request.messages.map(ChatMessageDto::from),
                maxTokens = request.maxTokens,
                temperature = request.temperature,
            ).toJson(catalog.extraBodyJson)
        } catch (e: Exception) {
            throw AppError.InvalidResponse("请求参数格式错误")
        }

        val httpRequest = Request.Builder()
            .url((baseUrlOverride ?: catalog.baseUrl).trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer ${request.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var attempt = 0
        while (true) {
            try {
                return@withContext executeOnce(httpRequest, request)
            } catch (retry: RetryableFailure) {
                if (attempt >= 1) throw retry.error
                attempt += 1
                val waitMs = retry.retryAfterSec
                    ?.takeIf { it in 0..MAX_RETRY_AFTER_SEC }
                    ?.times(1_000L)
                    ?: (retryDelayMs + jitterMillis()).coerceAtLeast(0)
                if (waitMs > 0) delay(waitMs)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    private suspend fun executeOnce(
        httpRequest: Request,
        request: AiRequest,
    ): AiCompletion {
        val startedAt = System.currentTimeMillis()
        try {
            httpClient.newCall(httpRequest).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                val latency = (System.currentTimeMillis() - startedAt).coerceAtLeast(1)
                if (!response.isSuccessful) {
                    val retryAfter = response.header("Retry-After")?.toIntOrNull()
                    val error = AiErrorMapper.fromHttp(
                        statusCode = response.code,
                        responseBody = responseBody,
                        provider = request.provider,
                        modelId = request.modelId,
                        retryAfterSec = retryAfter,
                    )
                    recordFailure(request, latency, error)
                    if (error.isRetryable()) {
                        throw RetryableFailure(error, retryAfter)
                    }
                    throw error
                }

                val dto = try {
                    ChatResponseDto.parse(responseBody)
                } catch (e: Exception) {
                    val error = AppError.InvalidResponse("模型返回 JSON 无法解析")
                    recordFailure(request, latency, error)
                    throw error
                }

                val content = dto.content?.trim().orEmpty()
                if (content.isEmpty()) {
                    val error = AppError.InvalidResponse("模型没有返回内容（思考模式可能占满输出）")
                    recordFailure(request, latency, error)
                    throw error
                }
                if (dto.finishReason == "length") {
                    val error = AppError.InvalidResponse("模型输出被截断")
                    recordFailure(request, latency, error)
                    throw error
                }

                recordSuccess(request, latency, dto)
                return AiCompletion(
                    provider = request.provider,
                    modelId = request.modelId,
                    content = content,
                    tokensIn = dto.tokensIn,
                    tokensOut = dto.tokensOut,
                    latencyMs = latency,
                    finishReason = dto.finishReason,
                )
            }
        } catch (e: RetryableFailure) {
            throw e
        } catch (e: AppError) {
            throw e
        } catch (e: SocketTimeoutException) {
            val error = AppError.Timeout
            recordFailure(request, elapsedSince(startedAt), error)
            throw RetryableFailure(error, null)
        } catch (e: InterruptedIOException) {
            val error = AppError.Timeout
            recordFailure(request, elapsedSince(startedAt), error)
            throw RetryableFailure(error, null)
        } catch (e: IOException) {
            val error = AiErrorMapper.fromNetwork(e)
            recordFailure(request, elapsedSince(startedAt), error)
            throw error
        }
    }

    private suspend fun recordSuccess(
        request: AiRequest,
        latencyMs: Long,
        dto: ChatResponseDto,
    ) {
        safeRecord(
            AiCallRecord(
                role = request.role,
                provider = request.provider,
                model = request.modelId,
                promptVersion = request.promptVersion,
                tokensIn = dto.tokensIn,
                tokensOut = dto.tokensOut,
                latencyMs = latencyMs,
                status = "SUCCESS",
                errorCode = null,
                entryId = request.entryId,
                planDate = request.planDate,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun recordFailure(
        request: AiRequest,
        latencyMs: Long,
        error: AppError,
    ) {
        safeRecord(
            AiCallRecord(
                role = request.role,
                provider = request.provider,
                model = request.modelId,
                promptVersion = request.promptVersion,
                tokensIn = null,
                tokensOut = null,
                latencyMs = latencyMs,
                status = "FAILED",
                errorCode = error.errorCode,
                entryId = request.entryId,
                planDate = request.planDate,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun safeRecord(record: AiCallRecord) {
        runCatching { callLogger.record(record) }
    }

    private fun elapsedSince(startedAt: Long): Long =
        (System.currentTimeMillis() - startedAt).coerceAtLeast(1)

    private fun AppError.isRetryable(): Boolean =
        this is AppError.RateLimited || this is AppError.ProviderServer || this is AppError.Timeout

    private class RetryableFailure(
        val error: AppError,
        val retryAfterSec: Int?,
    ) : Exception()

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val USER_AGENT = "MealLens/0.1 (Android)"
        const val MAX_RETRY_AFTER_SEC = 30
    }
}
