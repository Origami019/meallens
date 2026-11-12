package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.domain.backup.WebDavConfig
import io.github.origami019.meallens.domain.backup.WebDavFailure
import io.github.origami019.meallens.domain.backup.WebDavFailureKind
import io.github.origami019.meallens.domain.backup.WebDavResource
import io.github.origami019.meallens.domain.backup.WebDavStep
import io.github.origami019.meallens.domain.backup.WebDavStepResult
import io.github.origami019.meallens.domain.backup.WebDavStepStatus
import io.github.origami019.meallens.domain.backup.WebDavTestResult
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Minimal WebDAV transport. It deliberately does not persist credentials or
 * logs request bodies; the S-12 settings flow owns secure storage.
 */
@Singleton
class WebDavClient @Inject constructor(
    private val httpClient: OkHttpClient,
) {
    /** Overridable in unit tests to point at MockWebServer. */
    internal var baseUrlOverride: String? = null
    suspend fun testConnection(config: WebDavConfig): WebDavTestResult = withContext(Dispatchers.IO) {
        val steps = mutableListOf<WebDavStepResult>()
        var failure: WebDavFailure? = null

        suspend fun step(
            step: WebDavStep,
            block: suspend () -> WebDavStepResult,
        ): Boolean {
            val startedAt = System.currentTimeMillis()
            return try {
                val result = block()
                steps += result.copy(latencyMs = System.currentTimeMillis() - startedAt)
                true
            } catch (e: WebDavFailure) {
                failure = e
                steps += WebDavStepResult(
                    step = step,
                    status = WebDavStepStatus.FAILED,
                    message = e.message ?: "WebDAV 请求失败",
                    httpCode = e.httpCode,
                    latencyMs = System.currentTimeMillis() - startedAt,
                )
                false
            } catch (e: Exception) {
                val mapped = failureFor(step, null, "WebDAV 请求失败", e)
                failure = mapped
                steps += WebDavStepResult(
                    step = step,
                    status = WebDavStepStatus.FAILED,
                    message = mapped.message ?: "WebDAV 请求失败",
                    httpCode = mapped.httpCode,
                    latencyMs = System.currentTimeMillis() - startedAt,
                )
                false
            }
        }

        val configValid = runCatching { config.remotePathSegments }.isSuccess
        if (!configValid) {
            failure = WebDavFailure(
                WebDavStep.CONNECT,
                WebDavFailureKind.INVALID_CONFIG,
                null,
                "远端目录不合法",
            )
        }

        if (failure == null) {
            val connected = step(WebDavStep.CONNECT) {
                val base = baseUrl(config)
                val response = execute(
                    request(config, base)
                        .header("Depth", "0")
                        .method("PROPFIND", null)
                        .build(),
                    WebDavStep.CONNECT,
                )
                val code = response.use {
                    ensureStatus(it, WebDavStep.CONNECT, setOf(200, 207), "连接失败")
                    it.code
                }
                WebDavStepResult(WebDavStep.CONNECT, WebDavStepStatus.OK, "连接成功", code)
            }
            if (connected) {
                val directories = step(WebDavStep.ENSURE_DIRECTORIES) {
                    val directoriesToCreate = config.remotePathSegments + BACKUPS_DIR
                    var lastCode = 201
                    directoriesToCreate.forEachIndexed { index, _ ->
                        val directory = directoryUrl(config, directoriesToCreate.take(index + 1))
                        val response = execute(
                            request(config, directory).method("MKCOL", null).build(),
                            WebDavStep.ENSURE_DIRECTORIES,
                        )
                        lastCode = response.use {
                            // 405 means MKCOL is not supported but the folder already exists.
                            if (it.code !in setOf(201, 405, 409)) {
                                throw failureFor(
                                    WebDavStep.ENSURE_DIRECTORIES,
                                    it.code,
                                    "目录创建失败",
                                )
                            }
                            it.code
                        }
                    }
                    WebDavStepResult(
                        WebDavStep.ENSURE_DIRECTORIES,
                        WebDavStepStatus.OK,
                        "目录已就绪",
                        lastCode,
                    )
                }
                if (directories) {
                    val written = step(WebDavStep.WRITE) {
                        val probe = targetUrl(config, ".probe")
                        val response = execute(
                            request(config, probe)
                                .put(PROBE_TEXT.toRequestBody(TEXT_MEDIA_TYPE))
                                .build(),
                            WebDavStep.WRITE,
                        )
                        val code = response.use {
                            ensureStatus(it, WebDavStep.WRITE, setOf(200, 201, 204), "写入失败")
                            it.code
                        }
                        WebDavStepResult(WebDavStep.WRITE, WebDavStepStatus.OK, "写入成功", code)
                    }
                    if (written) {
                        val read = step(WebDavStep.READ) {
                            val probe = targetUrl(config, ".probe")
                            val response = execute(
                                request(config, probe).get().build(),
                                WebDavStep.READ,
                            )
                            var readCode = 200
                            val body = response.use {
                                ensureStatus(it, WebDavStep.READ, setOf(200), "读取失败")
                                readCode = it.code
                                it.body?.string().orEmpty()
                            }
                            if (body != PROBE_TEXT) {
                                throw WebDavFailure(
                                    WebDavStep.READ,
                                    WebDavFailureKind.INVALID_RESPONSE,
                                    null,
                                    "读取内容与写入不一致",
                                )
                            }
                            WebDavStepResult(WebDavStep.READ, WebDavStepStatus.OK, "读取校验通过", readCode)
                        }
                        if (read) {
                            step(WebDavStep.DELETE) {
                                val probe = targetUrl(config, ".probe")
                                try {
                                    val response = execute(
                                        request(config, probe).delete().build(),
                                        WebDavStep.DELETE,
                                    )
                                    response.use {
                                        if (it.code in setOf(200, 204)) {
                                            WebDavStepResult(
                                                WebDavStep.DELETE,
                                                WebDavStepStatus.OK,
                                                "探针已清理",
                                                it.code,
                                            )
                                        } else {
                                            WebDavStepResult(
                                                WebDavStep.DELETE,
                                                WebDavStepStatus.WARN,
                                                "探针删除失败，不影响备份",
                                                it.code,
                                            )
                                        }
             
                                    }
                                } catch (e: WebDavFailure) {
                                    WebDavStepResult(
                                        WebDavStep.DELETE,
                                        WebDavStepStatus.WARN,
                                        "探针删除失败，不影响备份",
                                        e.httpCode,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        WebDavTestResult(
            success = failure == null,
            steps = steps,
            failure = failure,
        )
    }

    /**
     * Lists direct children of the backups directory. A server that refuses
     * Depth 1 is treated as an empty list so the UI can explain the failure.
     */
    suspend fun ensureDirectory(config: WebDavConfig, path: String) = withContext(Dispatchers.IO) {
        val extra = path.trim('/').split('/').filter { it.isNotEmpty() }
        require(extra.none { it == "." || it == ".." }) { "目录名不合法" }
        val segments = config.remotePathSegments + extra
        segments.forEachIndexed { index, _ ->
            val directory = directoryUrl(config, segments.take(index + 1))
            execute(
                request(config, directory).method("MKCOL", null).build(),
                WebDavStep.ENSURE_DIRECTORIES,
            ).use {
                if (it.code !in setOf(201, 405, 409)) {
                    throw failureFor(WebDavStep.ENSURE_DIRECTORIES, it.code, "目录创建失败")
                }
            }
        }
    }

    suspend fun listBackups(config: WebDavConfig): List<WebDavResource> = withContext(Dispatchers.IO) {
        val url = directoryUrl(config, config.remotePathSegments + BACKUPS_DIR)
        val response = execute(
            request(config, url).header("Depth", "1").method("PROPFIND", null).build(),
            WebDavStep.CONNECT,
        )
        response.use {
            if (it.code !in setOf(200, 207)) {
                throw failureFor(WebDavStep.CONNECT, it.code, "读取备份列表失败")
            }
            val body = it.body?.string().orEmpty()
            WebDavXml.parseMultiStatus(body)
                .filter { resource ->
                    val name = resource.href.trimEnd('/').substringAfterLast('/')
                    name.endsWith(".clb", ignoreCase = true)
                }
                .sortedByDescending { it.lastModified ?: "" }
        }
    }

    suspend fun downloadFile(config: WebDavConfig, relativePath: String): ByteArray =
        withContext(Dispatchers.IO) {
            val safePath = relativePath.trim('/').split('/').filter { it.isNotEmpty() }
            require(safePath.isNotEmpty() && safePath.none { it == "." || it == ".." }) {
                "备份文件名不合法"
            }
            val response = execute(
                request(config, targetUrl(config, safePath.joinToString("/"))).get().build(),
                WebDavStep.READ,
            )
            response.use {
                ensureStatus(it, WebDavStep.READ, setOf(200), "下载备份失败")
                val body = it.body ?: throw WebDavFailure(
                    WebDavStep.READ,
                    WebDavFailureKind.INVALID_RESPONSE,
                    it.code,
                    "备份内容为空",
                )
                if (body.contentLength() > MAX_BACKUP_BYTES) {
                    throw WebDavFailure(
                        WebDavStep.READ,
                        WebDavFailureKind.TOO_LARGE,
                        it.code,
                        "备份文件超过 200MB",
                    )
                }
                body.bytes()
            }
        }

    suspend fun deleteFile(config: WebDavConfig, relativePath: String) =
        withContext(Dispatchers.IO) {
            val safePath = relativePath.trim('/').split('/').filter { it.isNotEmpty() }
            require(safePath.isNotEmpty() && safePath.none { it == "." || it == ".." }) {
                "备份文件名不合法"
            }
            execute(
                request(config, targetUrl(config, safePath.joinToString("/"))).delete().build(),
                WebDavStep.DELETE,
            ).use {
                if (it.code !in setOf(200, 204, 404)) {
                    throw failureFor(WebDavStep.DELETE, it.code, "删除旧备份失败")
                }
            }
        }

    /**
     * Upload a file with the documented temp-name + MOVE flow. If the server
     * rejects MOVE with 405, fall back to a direct PUT to the final path.
     */
    suspend fun uploadFile(
        config: WebDavConfig,
        relativePath: String,
        bytes: ByteArray,
        contentType: String = "application/octet-stream",
    ) = withContext(Dispatchers.IO) {
        val safePath = relativePath.trim('/').split('/').filter { it.isNotEmpty() }
        require(safePath.isNotEmpty() && safePath.none { it == "." || it == ".." }) {
            "备份文件名不合法"
        }
        val finalUrl = targetUrl(config, safePath.joinToString("/"))
        val tempUrl = targetUrl(config, safePath.joinToString("/") + ".tmp")
        val media = contentType.toMediaType()
        val body = bytes.toRequestBody(media)

        execute(request(config, tempUrl).put(body).build(), WebDavStep.WRITE).use {
            ensureStatus(it, WebDavStep.WRITE, setOf(200, 201, 204), "临时文件写入失败")
        }

        val move = execute(
            request(config, tempUrl)
                .method("MOVE", null)
                .header("Destination", finalUrl.toString())
                .header("Overwrite", "T")
                .build(),
            WebDavStep.WRITE,
        )
        val moveCode = move.use { it.code }
        if (moveCode == 405 || moveCode == 409 || moveCode == 412) {
            val directBody = bytes.toRequestBody(media)
            execute(request(config, finalUrl).put(directBody).build(), WebDavStep.WRITE).use {
                ensureStatus(it, WebDavStep.WRITE, setOf(200, 201, 204), "文件写入失败")
            }
        } else if (moveCode !in setOf(200, 201, 204)) {
            throw failureFor(WebDavStep.WRITE, moveCode, "文件重命名失败")
        }
    }

    private fun baseUrl(config: WebDavConfig): HttpUrl =
        ((baseUrlOverride ?: config.url).trimEnd('/') + "/").toHttpUrl()

    private fun directoryUrl(config: WebDavConfig, segments: List<String>): HttpUrl {
        val builder = baseUrl(config).newBuilder()
        segments.forEach(builder::addPathSegment)
        return builder.build()
    }

    private fun targetUrl(config: WebDavConfig, relativeName: String): HttpUrl =
        directoryUrl(config, config.remotePathSegments).newBuilder()
            .addPathSegments(relativeName.trim('/'))
            .build()

    private fun request(config: WebDavConfig, url: HttpUrl): Request.Builder = Request.Builder()
        .url(url)
        .header("Authorization", Credentials.basic(config.username, config.password))
        .header("User-Agent", USER_AGENT)

    private fun execute(request: Request, step: WebDavStep): Response = try {
        httpClient.newCall(request).execute()
    } catch (e: SocketTimeoutException) {
        throw WebDavFailure(step, WebDavFailureKind.TIMEOUT, null, "连接超时")
    } catch (e: InterruptedIOException) {
        throw WebDavFailure(step, WebDavFailureKind.TIMEOUT, null, "连接超时")
    } catch (e: IOException) {
        throw WebDavFailure(step, WebDavFailureKind.NETWORK, null, "网络不可用")
    } catch (e: IllegalArgumentException) {
        throw WebDavFailure(step, WebDavFailureKind.INVALID_CONFIG, null, "WebDAV 地址不合法")
    }

    private fun ensureStatus(
        response: Response,
        step: WebDavStep,
        expected: Set<Int>,
        operation: String,
    ) {
        if (response.code !in expected) throw failureFor(step, response.code, operation)
    }

    private fun failureFor(
        step: WebDavStep,
        code: Int?,
        operation: String,
        cause: Throwable? = null,
    ): WebDavFailure {
        val kind = when {
            code == 401 -> WebDavFailureKind.AUTH
            code == 403 -> WebDavFailureKind.FORBIDDEN
            code == 404 -> WebDavFailureKind.NOT_FOUND
            code == 405 -> WebDavFailureKind.METHOD_NOT_ALLOWED
            code == 409 -> WebDavFailureKind.CONFLICT
            code == 423 -> WebDavFailureKind.LOCKED
            code == 507 -> WebDavFailureKind.INSUFFICIENT_STORAGE
            code == 413 -> WebDavFailureKind.TOO_LARGE
            code != null && code in 500..599 -> WebDavFailureKind.SERVER
            code == null && cause is IOException -> WebDavFailureKind.NETWORK
            else -> WebDavFailureKind.UNKNOWN
        }
        val message = when (kind) {
            WebDavFailureKind.INVALID_CONFIG -> "WebDAV 配置不合法"
            WebDavFailureKind.AUTH -> "用户名或应用密码不正确（401）"
            WebDavFailureKind.FORBIDDEN -> "服务器拒绝访问该目录（403）"
            WebDavFailureKind.NOT_FOUND -> "远端目录不存在（404）"
            WebDavFailureKind.METHOD_NOT_ALLOWED -> "服务器不支持该操作（405）"
            WebDavFailureKind.CONFLICT -> "目录冲突或父目录不存在（409）"
            WebDavFailureKind.LOCKED -> "文件被锁定（423）"
            WebDavFailureKind.INSUFFICIENT_STORAGE -> "服务器空间不足（507）"
            WebDavFailureKind.TOO_LARGE -> "备份文件超过服务器限制（413）"
            WebDavFailureKind.SERVER -> "WebDAV 服务器异常（${code ?: "5xx"}）"
            WebDavFailureKind.NETWORK -> "网络不可用"
            WebDavFailureKind.TIMEOUT -> "连接超时"
            WebDavFailureKind.INVALID_RESPONSE -> "WebDAV 响应不合法"
            WebDavFailureKind.UNKNOWN -> "WebDAV 请求失败${code?.let { "（$it）" } ?: ""}"
        }
        return WebDavFailure(step, kind, code, message)
    }

    private companion object {
        const val USER_AGENT = "MealLens/0.1 (Android)"
        const val PROBE_TEXT = "meallens-probe"
        const val BACKUPS_DIR = "backups"
        const val MAX_BACKUP_BYTES = 200L * 1024L * 1024L
        val TEXT_MEDIA_TYPE = "text/plain; charset=utf-8".toMediaType()
    }
}
