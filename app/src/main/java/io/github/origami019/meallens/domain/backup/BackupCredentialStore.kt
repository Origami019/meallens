package io.github.origami019.meallens.domain.backup

/**
 * Encrypted-at-rest storage for backup-only secrets. These are intentionally
 * separate from AI provider keys so clearing one never touches the other.
 */
interface BackupCredentialStore {
    suspend fun getWebDavPassword(): String?

    suspend fun saveWebDavPassword(password: String)

    suspend fun clearWebDavPassword()

    suspend fun getBackupPassphrase(): String?

    suspend fun saveBackupPassphrase(passphrase: String)

    suspend fun clearBackupPassphrase()

    suspend fun clearAll()
}
