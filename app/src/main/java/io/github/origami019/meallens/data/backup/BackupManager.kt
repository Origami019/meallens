package io.github.origami019.meallens.data.backup

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.repository.BackupConfigRepository
import io.github.origami019.meallens.domain.backup.WebDavFailure
import io.github.origami019.meallens.domain.backup.WebDavFailureKind
import io.github.origami019.meallens.domain.backup.WebDavConfig
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONObject

data class BackupRunResult(
    val fileName: String,
    val bytes: Int,
    val createdAt: String,
    val counts: Map<String, Int>,
    val photoCount: Int,
)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configRepository: BackupConfigRepository,
    private val snapshotSource: BackupSnapshotSource,
    private val webDavClient: io.github.origami019.meallens.data.backup.WebDavClient,
    private val restoreRepository: BackupRestoreRepository,
) {
    /** Upload one encrypted snapshot to the fixed sync folder. */
    suspend fun backupNow(): BackupRunResult {
        val settings = configRepository.load() ?: throw BackupOperationException("请先配置 WebDAV")
        require(settings.password.isNotBlank()) { "请先保存 WebDAV 应用密码" }
        val passphrase = settings.password

        val createdAt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())
        val snapshot = snapshotSource.capture(
            createdAt = createdAt,
            deviceId = deviceId(),
            includesPhotos = settings.includePhotos,
            photoCount = 0,
        )
        val photoBytes = if (settings.includePhotos) collectPhotos(snapshot.dataJson) else emptyMap()
        val thumbBytes = if (settings.includePhotos) collectThumbs(snapshot.dataJson) else emptyMap()
        val manifest = BackupJson.buildManifest(
            createdAt = createdAt,
            appVersion = BackupJson.DEFAULT_APP_VERSION,
            deviceId = deviceId(),
            counts = snapshot.counts,
            includesPhotos = settings.includePhotos,
            photoCount = photoBytes.size,
            dataSha256 = snapshot.dataSha256,
        )
        val finalSnapshot = snapshot.copy(manifestJson = manifest)
        val container = BackupContainer.create(
            snapshot = finalSnapshot,
            passphrase = passphrase.toCharArray(),
            photos = photoBytes,
            thumbs = thumbBytes,
        )
        val config = settings.toWebDavConfig()
        webDavClient.ensureDirectory(config, "")
        webDavClient.uploadFile(
            config = config,
            relativePath = STATE_FILE,
            bytes = container,
            contentType = "application/octet-stream",
        )
        webDavClient.uploadFile(
            config = config,
            relativePath = META_FILE,
            bytes = JSONObject()
                .put("file", STATE_FILE)
                .put("createdAt", createdAt)
                .put("size", container.size)
                .put("schemaVersion", finalSnapshot.schemaVersion)
                .put("dataSha256", finalSnapshot.dataSha256)
                .put("includesPhotos", settings.includePhotos)
                .put("photoCount", photoBytes.size)
                .toString()
                .toByteArray(Charsets.UTF_8),
            contentType = "application/json",
        )
        configRepository.updateStatus("OK")
        return BackupRunResult(STATE_FILE, container.size, createdAt, snapshot.counts, photoBytes.size)
    }

    /** Download and decrypt the fixed snapshot. Null means the cloud is empty. */
    suspend fun downloadState(): BackupContents? {
        val settings = configRepository.load() ?: throw BackupOperationException("请先配置 WebDAV")
        require(settings.password.isNotBlank()) { "请先保存 WebDAV 应用密码" }
        val config = settings.toWebDavConfig()
        val bytes = try {
            webDavClient.downloadFile(config, STATE_FILE)
        } catch (e: WebDavFailure) {
            if (e.kind == WebDavFailureKind.NOT_FOUND) return null
            throw e
        }
        return BackupContainer.open(bytes, settings.password.toCharArray())
    }

    /** Upload a merged snapshot after a local merge. */
    suspend fun uploadMergedState(snapshot: BackupSnapshot): BackupRunResult {
        val settings = configRepository.load() ?: throw BackupOperationException("请先配置 WebDAV")
        require(settings.password.isNotBlank()) { "请先保存 WebDAV 应用密码" }
        val photoBytes = if (settings.includePhotos) collectPhotos(snapshot.dataJson) else emptyMap()
        val thumbBytes = if (settings.includePhotos) collectThumbs(snapshot.dataJson) else emptyMap()
        val container = BackupContainer.create(
            snapshot = snapshot,
            passphrase = settings.password.toCharArray(),
            photos = photoBytes,
            thumbs = thumbBytes,
        )
        val config = settings.toWebDavConfig()
        webDavClient.ensureDirectory(config, "")
        webDavClient.uploadFile(
            config = config,
            relativePath = STATE_FILE,
            bytes = container,
            contentType = "application/octet-stream",
        )
        configRepository.updateStatus("SYNC_OK")
        return BackupRunResult(STATE_FILE, container.size, snapshot.createdAt, snapshot.counts, photoBytes.size)
    }

    suspend fun restore(contents: BackupContents): BackupRestoreResult =
        restoreRepository.restore(contents)

    private fun collectPhotos(dataJson: String): Map<String, ByteArray> =
        collect(dataJson, "photoPath", "photos", "_photo.jpg")

    private fun collectThumbs(dataJson: String): Map<String, ByteArray> =
        collect(dataJson, "thumbPath", "thumbs", "_thumb.jpg")

    private fun collect(dataJson: String, field: String, prefix: String, suffix: String): Map<String, ByteArray> {
        val root = runCatching { JSONObject(dataJson) }.getOrNull() ?: return emptyMap()
        val entries = root.optJSONObject("tables")
            ?.optJSONArray("meal_entry")
            ?: return emptyMap()
        val result = linkedMapOf<String, ByteArray>()
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val id = entry.optString("id").takeIf { it.isNotBlank() } ?: continue
            val path = entry.optString(field).takeIf { it.isNotBlank() } ?: continue
            val file = File(path)
            if (file.isFile) {
                runCatching { result["$prefix/$id$suffix"] = file.readBytes() }
            }
        }
        return result
    }

    private fun deviceId(): String {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            .orEmpty()
            .ifBlank { "meallens" }
        return raw.take(8)
    }

    companion object {
        const val SYNC_DIR = "MealLensSync"
        const val STATE_FILE = "state.clb"
        const val META_FILE = "meta.json"
    }
}

class BackupOperationException(message: String) : Exception(message)
