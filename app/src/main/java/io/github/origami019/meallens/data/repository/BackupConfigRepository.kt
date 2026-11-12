package io.github.origami019.meallens.data.repository

import io.github.origami019.meallens.data.local.BackupConfigDao
import io.github.origami019.meallens.data.local.BackupConfigEntity
import io.github.origami019.meallens.domain.backup.BackupCredentialStore
import io.github.origami019.meallens.domain.backup.WebDavConfig
import javax.inject.Inject
import javax.inject.Singleton

data class BackupSettings(
    val url: String,
    val username: String,
    val password: String,
    val remotePath: String,
    val includePhotos: Boolean,
    val autoEnabled: Boolean,
    val lastBackupAt: Long?,
    val lastStatus: String?,
    val lastError: String?,
) {
    fun toWebDavConfig(): WebDavConfig = WebDavConfig(
        url = url,
        username = username,
        password = password,
        remotePath = remotePath,
    )
}

data class BackupSettingsInput(
    val url: String,
    val username: String,
    val password: String?,
    val remotePath: String,
    val includePhotos: Boolean,
    val autoEnabled: Boolean,
)

@Singleton
class BackupConfigRepository @Inject constructor(
    private val dao: BackupConfigDao,
    private val credentials: BackupCredentialStore,
) {
    suspend fun load(): BackupSettings? {
        val entity = dao.get() ?: return null
        val password = credentials.getWebDavPassword() ?: ""
        return BackupSettings(
            url = entity.url,
            username = entity.username,
            password = password,
            remotePath = entity.remotePath,
            includePhotos = entity.includePhotos,
            autoEnabled = entity.autoEnabled,
            lastBackupAt = entity.lastBackupAt,
            lastStatus = entity.lastStatus,
            lastError = entity.lastError,
        )
    }

    suspend fun save(input: BackupSettingsInput) {
        val now = System.currentTimeMillis()
        val existing = dao.get()
        val normalizedUrl = input.url.trim().trimEnd('/')
        require(normalizedUrl.startsWith("https://")) { "WebDAV 地址必须使用 HTTPS" }
        require(input.username.isNotBlank()) { "请填写用户名" }
        val password = input.password?.trim()?.takeIf { it.isNotEmpty() }
        require(password != null || existing != null) { "请填写应用密码" }
        if (password != null) credentials.saveWebDavPassword(password)
        val entity = BackupConfigEntity(
            id = 1,
            url = normalizedUrl,
            username = input.username.trim(),
            remotePath = input.remotePath.trim().trim('/').ifBlank { "MealLensSync" },
            includePhotos = input.includePhotos,
            autoEnabled = input.autoEnabled,
            lastBackupAt = existing?.lastBackupAt,
            lastStatus = existing?.lastStatus,
            lastError = existing?.lastError,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        dao.upsert(entity)
    }

    suspend fun updateStatus(status: String, error: String? = null, at: Long = System.currentTimeMillis()) {
        val existing = dao.get() ?: return
        dao.upsert(
            existing.copy(
                lastBackupAt = if (status == "OK") at else existing.lastBackupAt,
                lastStatus = status,
                lastError = error,
                updatedAt = at,
            ),
        )
    }

    suspend fun savePassphrase(passphrase: String) {
        require(passphrase.trim().length >= 8) { "备份口令至少 8 位" }
        credentials.saveBackupPassphrase(passphrase)
    }

    suspend fun passphrase(): String? = credentials.getBackupPassphrase()

    suspend fun clear() {
        credentials.clearAll()
    }
}
