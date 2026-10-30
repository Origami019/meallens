package io.github.origami019.meallens.domain.ai

import org.json.JSONObject

/**
 * Extracts the JSON object from a model response. Models sometimes wrap JSON
 * in Markdown fences or add a short preface; both are stripped here.
 */
object JsonExtractor {
    fun extractObject(raw: String): JSONObject {
        val text = stripFence(raw)
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw AppError.InvalidResponse("模型返回中没有 JSON 对象")
        }
        return try {
            JSONObject(text.substring(start, end + 1))
        } catch (e: Exception) {
            throw AppError.InvalidResponse("模型返回的 JSON 无法解析")
        }
    }

    fun stripFence(raw: String): String {
        var text = raw.trim()
        text = text.replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
        text = text.replace(Regex("\\s*```$"), "")
        return text.trim()
    }

    /** Accepts a JSON number or a numeric string; blank/non-numeric => null. */
    fun optDouble(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key)
        val number = when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
        return number?.takeIf { it.isFinite() }
    }

    fun optInt(obj: JSONObject, key: String): Int? =
        optDouble(obj, key)?.toInt()

    fun optString(obj: JSONObject, key: String): String? =
        obj.optString(key)
            .takeIf { it.isNotBlank() && it != "null" }
}
