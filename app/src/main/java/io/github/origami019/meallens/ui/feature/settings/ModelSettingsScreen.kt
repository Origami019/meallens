package io.github.origami019.meallens.ui.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.R
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.repository.ProviderStatus
import io.github.origami019.meallens.domain.ai.ModelCatalog
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ModelSettingsRoute(
    onBack: () -> Unit,
    viewModel: ModelSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(2_500)
            viewModel.dismissMessage()
        }
    }

    ModelSettingsScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::reload,
        onStartEditing = viewModel::startEditing,
        onCancelEditing = viewModel::cancelEditing,
        onModelIdChange = viewModel::onModelIdChange,
        onKeyChange = viewModel::onKeyInputChange,
        onToggleVisibility = viewModel::toggleKeyVisibility,
        onValidateAndSave = viewModel::validateAndSave,
        onRequestClear = viewModel::requestClear,
        onDismissClear = viewModel::dismissClear,
        onConfirmClear = viewModel::confirmClear,
        onSelect = viewModel::selectProvider,
        onTest = viewModel::testProvider,
        onDismissError = viewModel::dismissError,
    )
}

@Composable
internal fun ModelSettingsScreen(
    state: ModelSettingsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onStartEditing: (AiProvider) -> Unit,
    onCancelEditing: () -> Unit,
    onModelIdChange: (String) -> Unit,
    onKeyChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onValidateAndSave: () -> Unit,
    onRequestClear: (AiProvider) -> Unit,
    onDismissClear: () -> Unit,
    onConfirmClear: () -> Unit,
    onSelect: (AiProvider) -> Unit,
    onTest: (AiProvider) -> Unit,
    onDismissError: () -> Unit,
) {
    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Text(
                    text = stringResource(R.string.model_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.model_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onDismissError) {
                    Text(
                        text = state.error,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (state.message != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (state.providers.isEmpty()) {
                Text(
                    text = stringResource(R.string.model_load_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onRetry) {
                    Text(stringResource(R.string.model_retry))
                }
            } else {
                state.providers.forEach { provider ->
                    ModelProviderCard(
                        provider = provider,
                        isEditing = state.editingProvider == provider.catalog.provider,
                        modelIdInput = state.modelIdInput,
                        keyInput = state.keyInput,
                        isKeyVisible = state.isKeyVisible,
                        isSaving = state.isSaving,
                        isTesting = state.isTestingProvider == provider.catalog.provider,
                        onStartEditing = { onStartEditing(provider.catalog.provider) },
                        onCancelEditing = onCancelEditing,
                        onModelIdChange = onModelIdChange,
                        onKeyChange = onKeyChange,
                        onToggleVisibility = onToggleVisibility,
                        onValidateAndSave = onValidateAndSave,
                        onRequestClear = { onRequestClear(provider.catalog.provider) },
                        onSelect = { onSelect(provider.catalog.provider) },
                        onTest = { onTest(provider.catalog.provider) },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (state.testMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Text(
                        text = state.testMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.model_usage_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            val usage = state.usage
            Text(
                text = if (usage == null || usage.calls == 0) {
                    stringResource(R.string.model_usage_empty)
                } else {
                    stringResource(
                        R.string.model_usage,
                        usage.calls,
                        formatTokens(usage.tokensIn),
                        formatTokens(usage.tokensOut),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.model_test_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }

    val pendingClear = state.pendingClear
    if (pendingClear != null) {
        AlertDialog(
            onDismissRequest = onDismissClear,
            title = { Text(stringResource(R.string.model_key_clear_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.model_key_clear_body,
                        ModelCatalog.fromProvider(pendingClear).displayName,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmClear) {
                    Text(
                        text = stringResource(R.string.model_action_clear),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClear) {
                    Text(stringResource(R.string.model_action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ModelProviderCard(
    provider: ProviderStatus,
    isEditing: Boolean,
    modelIdInput: String,
    keyInput: String,
    isKeyVisible: Boolean,
    isSaving: Boolean,
    isTesting: Boolean,
    onStartEditing: () -> Unit,
    onCancelEditing: () -> Unit,
    onModelIdChange: (String) -> Unit,
    onKeyChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onValidateAndSave: () -> Unit,
    onRequestClear: () -> Unit,
    onSelect: () -> Unit,
    onTest: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(provider.catalog.providerIconRes()),
                    contentDescription = provider.catalog.displayName,
                    modifier = Modifier.size(40.dp),
                    contentScale = ContentScale.Fit,
                )
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = provider.catalog.displayName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${stringResource(R.string.model_model_id)}: ${provider.modelId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    ProviderTestStatus(provider)
                }
                KeyStatusChip(hasKey = provider.hasApiKey)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.model_config_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (provider.isSelected) {
                    Text(
                        text = stringResource(R.string.model_current),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (isEditing) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = modelIdInput,
                    onValueChange = onModelIdChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.model_model_id)) },
                    placeholder = { Text(stringResource(R.string.model_model_id_hint)) },
                    supportingText = {
                        Text(
                            text = stringResource(R.string.model_model_id_note),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = onKeyChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            stringResource(
                                if (provider.hasApiKey) {
                                    R.string.model_key_label_replace
                                } else {
                                    R.string.model_key_label
                                },
                            ),
                        )
                    },
                    placeholder = {
                        Text(
                            stringResource(
                                if (provider.hasApiKey) {
                                    R.string.model_key_hint_replace
                                } else {
                                    R.string.model_key_hint
                                },
                            ),
                        )
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    visualTransformation = if (isKeyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = onToggleVisibility) {
                            Icon(
                                imageVector = if (isKeyVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = stringResource(
                                    if (isKeyVisible) R.string.model_hide_key else R.string.model_show_key,
                                ),
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onValidateAndSave,
                        enabled = !isSaving,
                    ) {
                        Text(
                            if (isSaving) {
                                stringResource(R.string.model_validating)
                            } else {
                                stringResource(R.string.model_action_validate)
                            },
                        )
                    }
                    TextButton(onClick = onCancelEditing, enabled = !isSaving) {
                        Text(stringResource(R.string.model_action_cancel))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = onStartEditing, enabled = !isSaving) {
                        Text(stringResource(R.string.model_action_edit))
                    }
                    if (provider.hasApiKey) {
                        TextButton(onClick = onRequestClear, enabled = !isSaving) {
                            Text(
                                text = stringResource(R.string.model_action_clear),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (!provider.isSelected) {
                        OutlinedButton(
                            onClick = onSelect,
                            enabled = provider.hasApiKey && !isSaving,
                        ) {
                            Text(stringResource(R.string.model_action_select))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onTest,
                    enabled = provider.hasApiKey && !isSaving && !isTesting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(R.string.model_testing))
                    } else {
                        Text(stringResource(R.string.model_test_connection))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.model_key_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProviderTestStatus(provider: ProviderStatus) {
    val (textRes, color) = when {
        !provider.hasApiKey -> R.string.model_status_untested to MaterialTheme.colorScheme.onSurfaceVariant
        provider.lastTestStatus == "OK" -> R.string.model_status_camera to MaterialTheme.colorScheme.primary
        provider.lastTestStatus == "TEXT_ONLY" -> R.string.model_status_text_only to MaterialTheme.colorScheme.tertiary
        provider.lastTestStatus == "AUTH" -> R.string.model_status_auth to MaterialTheme.colorScheme.error
        provider.lastTestStatus == "BALANCE" -> R.string.model_status_balance to MaterialTheme.colorScheme.error
        provider.lastTestStatus == "MODEL_NOT_FOUND" -> R.string.model_status_model_missing to MaterialTheme.colorScheme.error
        provider.lastTestStatus == "NETWORK" -> R.string.model_status_network to MaterialTheme.colorScheme.error
        provider.lastTestStatus == "ERROR" -> R.string.model_status_error to MaterialTheme.colorScheme.error
        else -> R.string.model_status_untested to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

@Composable
private fun KeyStatusChip(hasKey: Boolean) {
    val container = if (hasKey) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = if (hasKey) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = container,
        contentColor = content,
        shape = CircleShape,
    ) {
        Text(
            text = stringResource(
                if (hasKey) R.string.model_key_saved else R.string.model_key_missing,
            ),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun formatTokens(value: Long): String =
    if (value >= 1_000) String.format(Locale.US, "%.1fk", value / 1_000.0) else value.toString()

private fun io.github.origami019.meallens.domain.ai.ModelCatalog.providerIconRes(): Int = when (provider) {
    AiProvider.QWEN -> R.drawable.ic_provider_qwen
    AiProvider.DEEPSEEK -> R.drawable.ic_provider_deepseek
}
