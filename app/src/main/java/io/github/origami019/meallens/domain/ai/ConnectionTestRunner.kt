package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

enum class ConnectionTestStatus {
    OK,
    TEXT_ONLY,
    AUTH,
    BALANCE,
    MODEL_NOT_FOUND,
    NETWORK,
    ERROR,
}

data class ConnectionTestOutcome(
    val status: ConnectionTestStatus,
    val imageSupported: Boolean?,
    val textLatencyMs: Long?,
    val imageLatencyMs: Long?,
    val message: String,
)

/**
 * Runs the S-11 probe: a tiny text request first, then a bundled meal image.
 *
 * A failed image request never invalidates a working text/key configuration.
 * Only an explicit image/vision rejection marks the provider as text-only.
 */
@Singleton
class ConnectionTestRunner @Inject constructor(
    private val client: AiClient,
    private val testImage: TestImage,
) {
    suspend fun run(
        provider: AiProvider,
        modelId: String,
        apiKey: String,
    ): ConnectionTestOutcome {
        val text = try {
            client.complete(
                AiRequest(
                    provider = provider,
                    modelId = modelId,
                    apiKey = apiKey,
                    role = AiRole.TEST,
                    promptVersion = "test-text-v1",
                    messages = listOf(AiMessage.user("回复 OK")),
                    maxTokens = 5,
                    temperature = 0.0,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError) {
            return failure(e)
        } catch (e: Exception) {
            return failure(AppError.Unknown)
        }

        return try {
            val image = client.complete(
                AiRequest(
                    provider = provider,
                    modelId = modelId,
                    apiKey = apiKey,
                    role = AiRole.TEST,
                    promptVersion = "test-image-v1",
                    messages = listOf(
                        AiMessage(
                            role = "user",
                            text = "图里是什么食物？只回答名称。",
                            imageDataUrl = testImage.dataUrl,
                        ),
                    ),
                    maxTokens = 20,
                    temperature = 0.0,
                ),
            )
            ConnectionTestOutcome(
                status = ConnectionTestStatus.OK,
                imageSupported = true,
                textLatencyMs = text.latencyMs,
                imageLatencyMs = image.latencyMs,
                message = "文字和图片连接成功（${text.latencyMs + image.latencyMs} ms）",
            )
        } catch (e: AppError.ImageUnsupported) {
            ConnectionTestOutcome(
                status = ConnectionTestStatus.TEXT_ONLY,
                imageSupported = false,
                textLatencyMs = text.latencyMs,
                imageLatencyMs = null,
                message = "文字连接成功；该模型不支持图片，仍可用于文字建议。",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError) {
            ConnectionTestOutcome(
                status = ConnectionTestStatus.ERROR,
                imageSupported = null,
                textLatencyMs = text.latencyMs,
                imageLatencyMs = null,
                message = "文字连接成功，但图片测试失败：${e.displayMessage}",
            )
        } catch (e: Exception) {
            ConnectionTestOutcome(
                status = ConnectionTestStatus.ERROR,
                imageSupported = null,
                textLatencyMs = text.latencyMs,
                imageLatencyMs = null,
                message = "文字连接成功，但图片测试失败，请稍后重试。",
            )
        }
    }

    private fun failure(error: AppError): ConnectionTestOutcome =
        ConnectionTestOutcome(
            status = when (error) {
                is AppError.Auth -> ConnectionTestStatus.AUTH
                is AppError.InsufficientBalance -> ConnectionTestStatus.BALANCE
                is AppError.ModelNotFound -> ConnectionTestStatus.MODEL_NOT_FOUND
                is AppError.NoNetwork, is AppError.Timeout -> ConnectionTestStatus.NETWORK
                else -> ConnectionTestStatus.ERROR
            },
            imageSupported = null,
            textLatencyMs = null,
            imageLatencyMs = null,
            message = "连接失败：${error.displayMessage}",
        )
}
