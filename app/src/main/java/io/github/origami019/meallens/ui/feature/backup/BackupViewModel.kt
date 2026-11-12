package io.github.origami019.meallens.ui.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.backup.BackupManager
import io.github.origami019.meallens.data.backup.SyncManager
import io.github.origami019.meallens.data.backup.WebDavClient
import io.github.origami019.meallens.data.backup.BackupScheduler
import io.github.origami019.meallens.data.repository.BackupConfigRepository
import io.github.origami019.meallens.data.repository.BackupSettingsInput
import io.github.origami019.meallens.domain.backup.WebDavConfig
import io.github.origami019.meallens.domain.backup.WebDavStepResult
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val remotePath: String = "MealLensSync",
    val includePhotos: Boolean = false,
    val autoEnabled: Boolean = false,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val steps: List<WebDavStepResult> = emptyList(),
    val message: String? = null,
    val error: String? = null,
    val lastBackupAt: Long? = null,
    val lastStatus: String? = null,
    val lastError: String? = null,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val configRepository: BackupConfigRepository,
    private val manager: BackupManager,
    private val syncManager: SyncManager,
    private val webDavClient: WebDavClient,
    private val scheduler: BackupScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = runCatching { configRepository.load() }.getOrNull()
            _state.update {
                it.copy(
                    url = settings?.url.orEmpty(),
                    username = settings?.username.orEmpty(),
                    password = settings?.password.orEmpty(),
                    remotePath = "MealLensSync",
                    includePhotos = settings?.includePhotos ?: false,
                    autoEnabled = settings?.autoEnabled ?: false,
                    lastBackupAt = settings?.lastBackupAt,
                    lastStatus = settings?.lastStatus,
                    lastError = settings?.lastError,
                    isLoading = false,
                )
            }
        }
    }

    fun onUrlChange(value: String) = _state.update { it.copy(url = value, error = null) }
    fun onUsernameChange(value: String) = _state.update { it.copy(username = value, error = null) }
    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, error = null) }
    fun onIncludePhotosChange(value: Boolean) = _state.update { it.copy(includePhotos = value, error = null) }
    fun onAutoChange(value: Boolean) = _state.update { it.copy(autoEnabled = value, error = null) }
    fun dismissMessage() = _state.update { it.copy(message = null, error = null) }

    fun saveConfig(onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val current = _state.value
            _state.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching {
                configRepository.save(
                    BackupSettingsInput(
                        url = current.url,
                        username = current.username,
                        password = current.password.ifBlank { null },
                        remotePath = "MealLensSync",
                        includePhotos = current.includePhotos,
                        autoEnabled = current.autoEnabled,
                    ),
                )
                scheduler.sync(current.autoEnabled)
            }.onSuccess {
                _state.update { it.copy(isBusy = false, message = "已保存配置") }
                onSaved()
            }.onFailure { throwable ->
                _state.update { it.copy(isBusy = false, error = throwable.message ?: "保存失败") }
            }
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            val current = _state.value
            _state.update { it.copy(isBusy = true, error = null, message = null, steps = emptyList()) }
            runCatching { webDavClient.testConnection(current.toConfig()) }
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            steps = result.steps,
                            message = if (result.success) "连接成功" else null,
                            error = result.failure?.message,
                        )
                    }
                }
                .onFailure { throwable ->
                    _state.update { it.copy(isBusy = false, error = throwable.message ?: "连接失败") }
                }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null, message = null) }
            val result = syncManager.syncNow(force = true)
            _state.update {
                it.copy(
                    isBusy = false,
                    message = result.message,
                    error = if (result.status == "ERROR") result.message else null,
                    lastStatus = result.status,
                    lastBackupAt = if (result.status == "MERGED" || result.status == "UPLOADED") {
                        System.currentTimeMillis()
                    } else {
                        it.lastBackupAt
                    },
                )
            }
        }
    }

    fun backupNow() {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { manager.backupNow() }
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            message = "同步完成：${result.fileName}",
                            lastStatus = "OK",
                            lastBackupAt = System.currentTimeMillis(),
                        )
                    }
                }
                .onFailure { throwable ->
                    _state.update { it.copy(isBusy = false, error = throwable.message ?: "同步失败") }
                }
        }
    }

    private fun BackupUiState.toConfig(): WebDavConfig = WebDavConfig(
        url = url.trim(),
        username = username.trim(),
        password = password,
        remotePath = "MealLensSync",
    )
}
