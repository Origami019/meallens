package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.domain.ai.AiMessage
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hand-written DTOs for the OpenAI-compatible chat endpoint. Keeping this
 * layer explicit avoids pulling a serialization runtime into the app and makes
 * it easy to merge provider-specific extra body fields.
 */
data class ChatMessageDto(
    val role: String,
    val text: String? = null,
    val imageDataUrl: String? = null,
) {
    fun toJson(): JSONObject {
        val json = JSONObject().put("role", role)
        if (imageDataUrl.isNullOrBlank()) {
            json.put("content", text.orEmpty())
        } else {
            val parts = JSONArray()
                .put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", text.orEmpty()),
                )
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", imageDataUrl)),
                )
            json.put("content", parts)
        }
        return json
    }

    companion object {
        fun from(message: AiMessage): ChatMessageDto =
            ChatMessageDto(
                role = message.role,
                text = message.text,
                imageDataUrl = message.imageDataUrl,
            )
    }
}

data class ChatRequestDto(
    val model: String,
    val messages: List<ChatMessageDto>,
    val maxTokens: Int,
    val temperature: Double,
) {
    fun toJson(extraBodyJson: String): JSONObject {
        val root = JSONObject(extraBodyJson.ifBlank { "{}" })
        root.put("model", model)
        root.put("messages", JSONArray(messages.map { it.toJson() }))
        root.put("max_tokens", maxTokens)
        root.put("temperature", temperature)
        root.put("stream", false)
        return root
    }
}

data class ChatResponseDto(
    val content: String?,
    val tokensIn: Int?,
    val tokensOut: Int?,
    val finishReason: String?,
) {
    companion object {
        fun parse(body: String): ChatResponseDto {
            val root = JSONObject(body)
            val choice = root.optJSONArray("choices")?.optJSONObject(0)
                ?: throw IllegalArgumentException("missing choices")
            val message = choice.optJSONObject("message")
            val content = message?.opt("content").toText()
            val usage = root.optJSONObject("usage")
            return ChatResponseDto(
                content = content,
                tokensIn = usage.optIntOrNull("prompt_tokens"),
                tokensOut = usage.optIntOrNull("completion_tokens"),
                finishReason = choice.optString("finish_reason").takeIf { it.isNotBlank() },
            )
        }

        private fun Any?.toText(): String? = when (this) {
            null, JSONObject.NULL -> null
            is String -> this
            is JSONArray -> buildString {
                for (index in 0 until length()) {
                    val part = optJSONObject(index) ?: continue
                    if (part.optString("type") == "text") {
                        append(part.optString("text"))
                    }
                }
            }.takeIf { it.isNotBlank() }
            else -> null
        }

        private fun JSONObject?.optIntOrNull(key: String): Int? {
            if (this == null || !has(key) || isNull(key)) return null
            return optInt(key)
        }
    }
}
