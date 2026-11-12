package io.github.origami019.meallens.ui.feature.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.origami019.meallens.domain.backup.WebDavStep
import io.github.origami019.meallens.domain.backup.WebDavStepResult
import io.github.origami019.meallens.domain.backup.WebDavStepStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRoute(onBack: () -> Unit, viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("同步与备份") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("WebDAV", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "数据加密后同步到你的 WebDAV。打开 App 会自动合并；只新增和更新，不会删除本地记录。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = state.url,
                            onValueChange = viewModel::onUrlChange,
                            label = { Text("WebDAV 地址") },
                            placeholder = { Text("https://example.com/dav") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.username,
                            onValueChange = viewModel::onUsernameChange,
                            label = { Text("用户名") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.password,
                            onValueChange = viewModel::onPasswordChange,
                            label = { Text(if (state.password.isBlank()) "应用密码（已保存可留空）" else "应用密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "同步目录：MealLensSync（固定）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("同步选项", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        ToggleRow("包含照片", "备份餐食照片和缩略图", state.includePhotos, viewModel::onIncludePhotosChange)
                        ToggleRow("自动同步", "打开 App 时同步；每天 Wi-Fi 兜底一次", state.autoEnabled, viewModel::onAutoChange)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.saveConfig() }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                                Text("保存配置")
                            }
                            OutlinedButton(onClick = viewModel::testConnection, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                                Text("测试连接")
                            }
                        }
                        Button(onClick = viewModel::syncNow, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
                            if (state.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("同步中…")
                            } else {
                                Text("立即同步")
                            }
                        }
                        state.lastBackupAt?.let {
                            Text(
                                "最近同步：${formatTime(it)} · ${state.lastStatus.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (state.steps.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("连接检查", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            state.steps.forEach { StepRow(it) }
                        }
                    }
                }
            }
            state.message?.let { message ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Text(message, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            state.error?.let { error ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(error, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            item {
                Text(
                    "同步不会保存 API Key、AI 调用历史或 WebDAV 密码。恢复只会在本地为空时自动导入云端快照。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StepRow(step: WebDavStepResult) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            when (step.status) {
                WebDavStepStatus.OK -> "✓"
                WebDavStepStatus.WARN -> "!"
                WebDavStepStatus.FAILED -> "✕"
            },
            color = when (step.status) {
                WebDavStepStatus.OK -> MaterialTheme.colorScheme.primary
                WebDavStepStatus.WARN -> MaterialTheme.colorScheme.tertiary
                WebDavStepStatus.FAILED -> MaterialTheme.colorScheme.error
            },
        )
        Text(stepName(step.step), style = MaterialTheme.typography.bodyMedium)
        Text(
            step.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        step.httpCode?.let { Text("$it", style = MaterialTheme.typography.labelSmall) }
    }
}

private fun stepName(step: WebDavStep): String = when (step) {
    WebDavStep.CONNECT -> "连接"
    WebDavStep.ENSURE_DIRECTORIES -> "目录"
    WebDavStep.WRITE -> "写入"
    WebDavStep.READ -> "读取"
    WebDavStep.DELETE -> "清理"
}

private fun formatTime(value: Long): String =
    DateTimeFormatter.ofPattern("MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(value))
