package io.github.origami019.meallens.domain.ai

class ModelValidationException(message: String) : Exception(message)

data class ModelValidationSuccess(
    val latencyMs: Long,
    val reply: String,
)
