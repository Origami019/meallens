package io.github.origami019.meallens.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.origami019.meallens.data.secret.SecretCipher
import io.github.origami019.meallens.data.secret.SecretCipherException
import io.github.origami019.meallens.domain.backup.BackupCredentialStore
import java.io.IOException
import kotlinx.coroutines.flow.first

class EncryptedBackupCredentialStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) : BackupCredentialStore {
    override suspend fun getWebDavPassword(): String? = read(WEBDAV_PASSWORD)
    override suspend fun saveWebDavPassword(password: String) = write(WEBDAV_PASSWORD, password)
    override suspend fun clearWebDavPassword() = remove(WEBDAV_PASSWORD)
    override suspend fun getBackupPassphrase(): String? = read(PASSPHRASE)
    override suspend fun saveBackupPassphrase(passphrase: String) = write(PASSPHRASE, passphrase)
    override suspend fun clearBackupPassphrase() = remove(PASSPHRASE)

    override suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    private suspend fun read(key: Preferences.Key<String>): String? {
        val encrypted = try {
            dataStore.data.first()[key]
        } catch (_: IOException) {
            return null
        }
        if (encrypted.isNullOrBlank()) return null
        return try {
            cipher.decrypt(encrypted).ifBlank { null }
        } catch (_: SecretCipherException) {
            null
        }
    }

    private suspend fun write(key: Preferences.Key<String>, value: String) {
        val normalized = value.trim()
        require(normalized.isNotEmpty()) { "backup secret must not be blank" }
        dataStore.edit { it[key] = cipher.encrypt(normalized) }
    }

    private suspend fun remove(key: Preferences.Key<String>) {
        dataStore.edit { it.remove(key) }
    }

    private companion object {
        val WEBDAV_PASSWORD = stringPreferencesKey("webdav_password_enc")
        val PASSPHRASE = stringPreferencesKey("backup_passphrase_enc")
    }
}
