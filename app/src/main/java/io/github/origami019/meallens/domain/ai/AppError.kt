package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiProvider

/**
 * User-facing AI failures. Provider response bodies and API keys must never
 * be embedded in these objects or written to logs.
 */
sealed class AppError(message: String) : Exception(message) {
    data object NoNetwork : AppError("网络不可用")
    data object Timeout : AppError("模型响应超时")
    data class Auth(val provider: AiProvider) : AppError("API Key 无效或已过期")
    data class MissingApiKey(val provider: AiProvider) : AppError("请先配置 API Key")
    data object InsufficientBalance : AppError("账户余额不足")
    data class ModelNotFound(val model: String) : AppError("模型可能已下线")
    data object ImageUnsupported : AppError("该模型不能看图")
    data class RateLimited(val retryAfterSec: Int?) : AppError("请求太频繁")
    data class ProviderServer(val code: Int) : AppError("厂商服务异常")
    data class InvalidResponse(val reason: String) : AppError("模型返回格式异常")
    data class WebDav(val httpCode: Int?, val reason: String) : AppError("WebDAV 操作失败")
    data class Storage(val reason: String) : AppError("存储空间不足")
    data object Unknown : AppError("未知错误")

    val errorCode: String
        get() = when (this) {
            NoNetwork -> "NO_NETWORK"
            Timeout -> "TIMEOUT"
            is Auth -> "AUTH"
            is MissingApiKey -> "MISSING_API_KEY"
            InsufficientBalance -> "INSUFFICIENT_BALANCE"
            is ModelNotFound -> "MODEL_NOT_FOUND"
            ImageUnsupported -> "IMAGE_UNSUPPORTED"
            is RateLimited -> "RATE_LIMITED"
            is ProviderServer -> "PROVIDER_SERVER"
            is InvalidResponse -> "INVALID_RESPONSE"
            is WebDav -> "WEBDAV"
            is Storage -> "STORAGE"
            Unknown -> "UNKNOWN"
        }

    val displayMessage: String
        get() = message ?: "未知错误"
}
