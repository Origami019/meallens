package io.github.origami019.meallens.ui.feature.reminder

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.origami019.meallens.domain.reminder.ReminderEntry
import io.github.origami019.meallens.domain.reminder.ReminderType

@Composable
fun ReminderSection(
    viewModel: ReminderViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var pendingEnable by remember { mutableStateOf<ReminderType?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val type = pendingEnable
        pendingEnable = null
        if (type != null) viewModel.setEnabled(type, granted)
        viewModel.refreshPermission()
    }

    LaunchedEffect(Unit) { viewModel.refreshPermission() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermission()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("提醒", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "每天早/午/晚本地提醒，不联网；只在设定时间发通知。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))

            ReminderType.entries.forEachIndexed { index, type ->
                val entry: ReminderEntry = settings.entry(type)
                ReminderRow(
                    type = type,
                    entry = entry,
                    onTimeClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute -> viewModel.setTime(type, hour, minute) },
                            entry.time.hour,
                            entry.time.minute,
                            true,
                        ).show()
                    },
                    onToggle = { enabled ->
                        if (enabled && !viewModel.hasNotificationPermission) {
                            pendingEnable = type
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setEnabled(type, enabled)
                        }
                    },
                )
                if (index != ReminderType.entries.lastIndex) {
                    HorizontalDivider()
                }
            }

            if (!viewModel.hasNotificationPermission) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "系统通知权限未开启，提醒不会显示。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            },
                        )
                    },
                ) {
                    Text("打开通知设置")
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(
    type: ReminderType,
    entry: ReminderEntry,
    onTimeClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(type.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (entry.enabled) "已开启" else "未开启",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onTimeClick) {
            Text(entry.time.formatted())
        }
        Switch(checked = entry.enabled, onCheckedChange = onToggle)
    }
}
