package io.github.origami019.meallens.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.origami019.meallens.data.ai.OpenAiModelValidator
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiUsageSummary
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import io.github.origami019.meallens.data.repository.ModelDiagnosticsRepository
import io.github.origami019.meallens.data.repository.ProviderStatus
import io.github.origami019.meallens.domain.ai.ModelCatalog
import io.github.origami019.meallens.domain.ai.ModelValidationException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ModelSettingsUiState(
    val isLoading: Boolean = true,
    val selectedProvider: AiProvider = AiProvider.QWEN,
    val providers: List<ProviderStatus> = emptyList(),
    val editingProvider: AiProvider? = null,
    val modelIdInput: String = "",
    val keyInput: String = "",
    val isKeyVisible: Boolean = false,
    val isSaving: Boolean = false,
    val isTestingProvider: AiProvider? = null,
    val error: String? = null,
    val message: String? = null,
    val testMessage: String? = null,
    val usage: AiUsageSummary? = null,
    val pendingClear: AiProvider? = null,
)

@HiltViewModel
class ModelSettingsViewModel @Inject constructor(
    private val repository: AiSettingsRepository,
    private val validator: OpenAiModelValidator,
    private val diagnostics: ModelDiagnosticsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ModelSettingsUiState())
    val state: StateFlow<ModelSettingsUiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val snapshot = repository.load()
                val usage = diagnostics.usageThisMonth()
                _state.update {
                    it.copy(
                        isLoading = false,
                        selectedProvider = snapshot.selectedProvider,
                        providers = snapshot.providers,
                        usage = usage,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, error = "读取模型配置失败，请重试")
                }
            }
        }
    }

    fun startEditing(provider: AiProvider) {
        val card = _state.value.providers.firstOrNull { it.catalog.provider == provider }
        _state.update {
            it.copy(
                editingProvider = provider,
                modelIdInput = card?.modelId ?: ModelCatalog.fromProvider(provider).defaultModelId,
                keyInput = "",
                isKeyVisible = false,
                error = null,
                message = null,
                testMessage = null,
            )
        }
    }

    fun cancelEditing() {
        _state.update {
            it.copy(
                editingProvider = null,
                modelIdInput = "",
                keyInput = "",
                isKeyVisible = false,
            )
        }
    }

    fun onModelIdChange(value: String) {
        _state.update { it.copy(modelIdInput = value, error = null) }
    }

    fun onKeyInputChange(value: String) {
        _state.update { it.copy(keyInput = value, error = null) }
    }

    fun toggleKeyVisibility() {
        _state.update { it.copy(isKeyVisible = !it.isKeyVisible) }
    }

    /**
     * Validation is deliberately the only way to persist a model ID. A failed
     * test must not overwrite a previously working configuration.
     */
    fun validateAndSave() {
        val provider = _state.value.editingProvider ?: return
        val modelId = _state.value.modelIdInput.trim()
        if (modelId.isBlank()) {
            _state.update { it.copy(error = "请填写模型 ID") }
            return
        }

        val card = _state.value.providers.firstOrNull { it.catalog.provider == provider }
        val typedKey = _state.value.keyInput.trim()
        if (typedKey.isBlank() && card?.hasApiKey != true) {
            _state.update { it.copy(error = "请先填写 API Key") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                val effectiveKey = typedKey.ifBlank {
                    repository.getApiKey(provider)
                        ?: throw ModelValidationException("已保存的 API Key 读取失败，请重新填写")
                }
                val catalog = ModelCatalog.fromProvider(provider)
                val result = validator.validate(catalog, effectiveKey, modelId)

                repository.saveValidatedModel(
                    provider = provider,
                    modelId = modelId,
                    apiKey = typedKey.ifBlank { null },
                )
                repository.selectProvider(provider)
                val snapshot = repository.load()
                val usage = diagnostics.usageThisMonth()
                _state.update {
                    it.copy(
                        isSaving = false,
                        editingProvider = null,
                        modelIdInput = "",
                        keyInput = "",
                        isKeyVisible = false,
                        selectedProvider = snapshot.selectedProvider,
                        providers = snapshot.providers,
                        usage = usage,
                        message = "连接成功（${result.latencyMs} ms），已设为当前模型",
                        testMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ModelValidationException) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = e.message ?: "校验失败，请检查 Key、模型 ID 和网络",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isSaving = false, error = "校验失败，请检查 Key、模型 ID 和网络")
                }
            }
        }
    }

    fun testProvider(provider: AiProvider) {
        if (_state.value.isSaving || _state.value.isTestingProvider != null) return
        if (_state.value.editingProvider != null) return
        val card = _state.value.providers.firstOrNull { it.catalog.provider == provider }
        if (card?.hasApiKey != true) {
            _state.update { it.copy(error = "请先配置 API Key，再测试连接") }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isTestingProvider = provider,
                    error = null,
                    message = null,
                    testMessage = null,
                )
            }
            try {
                val outcome = diagnostics.test(provider)
                val snapshot = repository.load()
                val usage = diagnostics.usageThisMonth()
                _state.update {
                    it.copy(
                        isTestingProvider = null,
                        selectedProvider = snapshot.selectedProvider,
                        providers = snapshot.providers,
                        usage = usage,
                        testMessage = outcome.message,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isTestingProvider = null,
                        error = "测试失败，请稍后重试",
                    )
                }
            }
        }
    }

    fun requestClear(provider: AiProvider) {
        _state.update { it.copy(pendingClear = provider) }
    }

    fun dismissClear() {
        _state.update { it.copy(pendingClear = null) }
    }

    fun confirmClear() {
        val provider = _state.value.pendingClear ?: return
        viewModelScope.launch {
            _state.update { it.copy(pendingClear = null, isSaving = true, error = null) }
            try {
                repository.clearApiKey(provider)
                val snapshot = repository.load()
                _state.update {
                    it.copy(
                        isSaving = false,
                        editingProvider = if (it.editingProvider == provider) null else it.editingProvider,
                        modelIdInput = if (it.editingProvider == provider) "" else it.modelIdInput,
                        keyInput = if (it.editingProvider == provider) "" else it.keyInput,
                        selectedProvider = snapshot.selectedProvider,
                        providers = snapshot.providers,
                        message = "已清除 API Key",
                        testMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(isSaving = false, error = "清除 API Key 失败，请重试")
                }
            }
        }
    }

    fun selectProvider(provider: AiProvider) {
        val card = _state.value.providers.firstOrNull { it.catalog.provider == provider }
        if (card?.hasApiKey != true) {
            _state.update { it.copy(error = "请先配置可用的模型，再设为当前") }
            return
        }

        viewModelScope.launch {
            try {
                repository.selectProvider(provider)
                val snapshot = repository.load()
                _state.update {
                    it.copy(
                        selectedProvider = snapshot.selectedProvider,
                        providers = snapshot.providers,
                        message = "已切换当前模型",
                        testMessage = null,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "切换模型失败，请重试") }
            }
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }
}
