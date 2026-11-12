package io.github.origami019.meallens.data.backup

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.repository.BackupConfigRepository
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SyncSummary(
    val status: String,
    val message: String,
    val merged: Boolean = false,
    val counts: Map<String, Int> = emptyMap(),
)

@Singleton
class SyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configRepository: BackupConfigRepository,
    private val backupManager: BackupManager,
    private val snapshotSource: BackupSnapshotSource,
    private val restoreRepository: BackupRestoreRepository,
) {
    private val mutex = Mutex()

    /**
     * Conservative single-snapshot sync: download cloud, merge local-first,
     * write the merged local state, then upload it again.
     */
    suspend fun syncNow(force: Boolean = false): SyncSummary = mutex.withLock {
        val settings = configRepository.load()
            ?: return SyncSummary("SKIPPED", "请先配置 WebDAV")
        if (!force && !settings.autoEnabled) {
            return SyncSummary("SKIPPED", "自动同步未开启")
        }
        if (settings.password.isBlank()) {
            return SyncSummary("SKIPPED", "请先保存 WebDAV 应用密码")
        }
        return runCatching {
            val createdAt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
                .withZone(ZoneOffset.UTC)
                .format(Instant.now())
            val localSnapshot = snapshotSource.capture(
                createdAt = createdAt,
                deviceId = androidDeviceId(context),
                includesPhotos = false,
                photoCount = 0,
            )
            val localTables = BackupDeserializer.parse(localSnapshot.dataJson)
            val remote = backupManager.downloadState()
                ?: run {
                    backupManager.backupNow()
                    return SyncSummary("UPLOADED", "云端没有快照，已上传本地数据")
                }
            val remoteTables = BackupDeserializer.parse(remote.dataJson)
            val remoteIsEmpty = remoteTables.userProfile == null &&
                remoteTables.mealEntries.isEmpty() &&
                remoteTables.weightLogs.isEmpty()
            if (remoteIsEmpty) {
                backupManager.backupNow()
                return SyncSummary("UPLOADED", "云端快照为空，已上传本地数据")
            }
            val localIsEmpty = localTables.userProfile == null &&
                localTables.mealEntries.isEmpty() &&
                localTables.weightLogs.isEmpty()
            if (localIsEmpty) {
                val restored = restoreRepository.restore(remote)
                return SyncSummary(
                    status = "IMPORTED",
                    message = "已从云端恢复",
                    counts = restored.counts,
                )
            }

            val merge = BackupTablesMerger.merge(localTables, remoteTables)
            val keepIds = merge.remotePreferredEntryIds
            val photos = remote.photos.filterKeys { key ->
                entryIdFromPhotoKey(key) in keepIds
            }
            val thumbs = remote.thumbs.filterKeys { key ->
                entryIdFromPhotoKey(key) in keepIds
            }
            val restored = restoreRepository.replace(
                tables = merge.tables,
                photos = photos,
                thumbs = thumbs,
                keepMissingPhotos = true,
            )
            backupManager.backupNow()
            SyncSummary(
                status = "MERGED",
                message = "已合并本地与云端数据",
                merged = true,
                counts = restored.counts,
            )
        }.getOrElse { error ->
            SyncSummary("ERROR", error.message ?: "同步失败")
        }
    }

    private fun entryIdFromPhotoKey(key: String): String =
        key.substringAfterLast('/').substringBefore("_photo").substringBefore("_thumb")

    private fun androidDeviceId(context: Context): String {
        val raw = android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID,
        ).orEmpty().ifBlank { "meallens" }
        return raw.take(8)
    }
}
