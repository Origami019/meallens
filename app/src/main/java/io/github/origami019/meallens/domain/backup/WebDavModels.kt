package io.github.origami019.meallens.domain.backup

enum class WebDavStep { CONNECT, ENSURE_DIRECTORIES, WRITE, READ, DELETE }

enum class WebDavStepStatus { OK, WARN, FAILED }

data class WebDavStepResult(
    val step: WebDavStep,
    val status: WebDavStepStatus,
    val message: String,
    val httpCode: Int? = null,
    val latencyMs: Long? = null,
)

data class WebDavTestResult(
    val success: Boolean,
    val steps: List<WebDavStepResult>,
    val failure: WebDavFailure? = null,
)

enum class WebDavFailureKind {
    INVALID_CONFIG,
    AUTH,
    FORBIDDEN,
    NOT_FOUND,
    METHOD_NOT_ALLOWED,
    CONFLICT,
    LOCKED,
    INSUFFICIENT_STORAGE,
    TOO_LARGE,
    SERVER,
    NETWORK,
    TIMEOUT,
    INVALID_RESPONSE,
    UNKNOWN,
}

class WebDavFailure(
    val step: WebDavStep,
    val kind: WebDavFailureKind,
    val httpCode: Int? = null,
    message: String,
) : Exception(message)

data class WebDavResource(
    val href: String,
    val contentLength: Long?,
    val lastModified: String?,
)
