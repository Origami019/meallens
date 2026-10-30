package io.github.origami019.meallens.data.ai

import io.github.origami019.meallens.domain.ai.ModelCatalog
import io.github.origami019.meallens.domain.ai.ModelValidationException
import io.github.origami019.meallens.domain.ai.ModelValidationSuccess
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class OpenAiModelValidator @Inject constructor(
    private val client: OkHttpClient,
) {
    suspend fun validate(
        catalog: ModelCatalog,
        apiKey: String,
        modelId: String,
    ): ModelValidationSuccess = validateAt(catalog, apiKey, modelId, catalog.baseUrl)

    internal suspend fun validateAt(
        catalog: ModelCatalog,
        apiKey: String,
        modelId: String,
        baseUrl: String,
    ): ModelValidationSuccess = withContext(Dispatchers.IO) {
        val body = runCatching { buildRequestBody(catalog, modelId) }
            .getOrElse { throw ModelValidationException("模型配置格式错误，请检查请求参数") }
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startedAt = System.currentTimeMillis()
        try {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw ModelValidationException(errorMessage(response.code, responseBody))
                }

                val content = runCatching {
                    JSONObject(responseBody)
                        .optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                        ?.trim()
                }.getOrNull()

                if (content.isNullOrBlank()) {
                    throw ModelValidationException(
                        "模型返回为空；请确认这个模型支持文本对话，或换一个模型",
                    )
                }

                ModelValidationSuccess(
                    latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1),
                    reply = content.take(80),
                )
            }
        } catch (e: ModelValidationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw ModelValidationException("连接超时，请检查网络后重试")
        } catch (e: IOException) {
            throw ModelValidationException("网络连接失败，请检查网络或代理设置")
        }
    }

    private fun buildRequestBody(catalog: ModelCatalog, modelId: String): String {
        val root = JSONObject(catalog.extraBodyJson.ifBlank { "{}" })
        val messages = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("content", "只回复 OK，不要解释。"),
        )
        root.put("model", modelId)
        root.put("messages", messages)
        root.put("max_tokens", 16)
        root.put("temperature", 0)
        root.put("stream", false)
        return root.toString()
    }

    private fun errorMessage(statusCode: Int, responseBody: String): String {
        val providerMessage = runCatching {
            JSONObject(responseBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }?.take(80)

        val summary = when (statusCode) {
            400 -> "模型不可用或参数错误（HTTP 400）"
            401, 403 -> "API Key 无效或无权限（HTTP $statusCode）"
            404 -> "模型或接口不存在（HTTP 404）"
            429 -> "请求过于频繁或额度不足（HTTP 429）"
            in 500..599 -> "服务商暂时不可用（HTTP $statusCode）"
            else -> "校验失败（HTTP $statusCode）"
        }
        // Provider messages are often long English URLs; only keep them for
        // parameter errors where the detail helps fix the model ID.
        return if (statusCode == 400 && providerMessage != null) {
            "$summary：$providerMessage"
        } else {
            summary
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
