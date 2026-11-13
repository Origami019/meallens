package io.github.origami019.meallens.ui.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.R
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.domain.review.WeeklyReview
import io.github.origami019.meallens.domain.review.WeeklyReviewStatus
import io.github.origami019.meallens.domain.settings.WeightUnit
import io.github.origami019.meallens.ui.components.CalorieRing
import io.github.origami019.meallens.ui.components.MacroBar
import io.github.origami019.meallens.ui.settings.LocalWeightUnit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayRoute(
    onAddMeal: () -> Unit,
    onEditMeal: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenTrend: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val reviewMessage by viewModel.reviewMessage.collectAsState()
    TodayScreen(
        state = state,
        reviewMessage = reviewMessage,
        onAddMeal = onAddMeal,
        onEditMeal = onEditMeal,
        onDeleteMeal = viewModel::deleteEntry,
        onSaveWeight = viewModel::saveWeight,
        onOpenOnboarding = onOpenOnboarding,
        onOpenTrend = onOpenTrend,
        onApplyReview = viewModel::applyWeeklyReview,
        onDismissReviewMessage = viewModel::dismissReviewMessage,
    )
}

@Composable
private fun TodayScreen(
    state: TodayUiState,
    reviewMessage: String?,
    onAddMeal: () -> Unit,
    onEditMeal: (String) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onSaveWeight: (Double) -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenTrend: () -> Unit,
    onApplyReview: () -> Unit,
    onDismissReviewMessage: () -> Unit,
) {
    val weightUnit = LocalWeightUnit.current
    val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
    var pendingDelete by remember { mutableStateOf<MealEntryEntity?>(null) }
    var showWeightDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "今天 · ${formatDate(state.date)}",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                    )
                    Text(
                        text = formatWeekday(state.date),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                if (state.targetKcal != null) {
                    SummaryCard(state)
                } else {
                    TargetMissingCard(
                        state = state,
                        onOpenOnboarding = onOpenOnboarding,
                    )
                }
            }

            item {
                WeightCard(
                    state = state,
                    unit = weightUnit,
                    onRecord = { showWeightDialog = true },
                )
            }

            item {
                WeightTrendCard(
                    state = state,
                    unit = weightUnit,
                    onOpenTrend = onOpenTrend,
                )
            }

            state.weeklyReview?.let { review ->
                item {
                    WeeklyReviewCard(
                        review = review,
                        unit = weightUnit,
                        message = reviewMessage,
                        onApply = onApplyReview,
                        onDismissMessage = onDismissReviewMessage,
                    )
                }
            }

            item {
                Button(
                    onClick = onAddMeal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isCompactWidth) Modifier.padding(end = 72.dp) else Modifier),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(
                        text = stringResource(R.string.today_add_manual),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            if (state.entries.isEmpty()) {
                item { EmptyCard() }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.today_entry_count, state.entries.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(items = state.entries, key = { it.id }) { entry ->
                    MealEntryRow(
                        entry = entry,
                        onEdit = { onEditMeal(entry.id) },
                        onDelete = { pendingDelete = entry },
                    )
                }
            }
        }

        pendingDelete?.let { entry ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(stringResource(R.string.delete_title)) },
                text = { Text(stringResource(R.string.delete_body, entry.title)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteMeal(entry.id)
                            pendingDelete = null
                        },
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }

        if (showWeightDialog) {
            WeightDialog(
                initialWeight = state.weightTodayKg,
                unit = weightUnit,
                onDismiss = { showWeightDialog = false },
                onSave = { weight ->
                    onSaveWeight(weight)
                    showWeightDialog = false
                },
            )
        }
    }
}

@Composable
private fun WeightTrendCard(
    state: TodayUiState,
    unit: WeightUnit,
    onOpenTrend: () -> Unit,
) {
    val values = state.weightTrend.mapNotNull { it.weightKg }
    val minValue = values.minOrNull() ?: 0.0
    val maxValue = values.maxOrNull() ?: 0.0
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTrend),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("一周体重", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (values.isEmpty()) "记录体重后显示趋势" else "最近 7 天 · 点看详情",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "详情",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (values.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 56.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.weightTrend.forEach { point ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val value = point.weightKg
                            if (value != null) {
                                Text(
                                    formatWeightValue(value, unit),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                                val fraction = if (maxValue - minValue < 0.01) {
                                    0.5
                                } else {
                                    ((value - minValue) / (maxValue - minValue)).coerceIn(0.0, 1.0)
                                }
                                Box(
                                    Modifier
                                        .width(18.dp)
                                        .height((10 + 52 * fraction).dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(4.dp),
                                        ),
                                )
                            } else {
                                Spacer(Modifier.height(16.dp))
                                Box(
                                    Modifier
                                        .width(18.dp)
                                        .height(4.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(2.dp),
                                        ),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                dayLabel(point.date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun dayLabel(date: LocalDate): String =
    "一二三四五六日"[date.dayOfWeek.value - 1].toString()


@Composable
private fun WeeklyReviewCard(
    review: WeeklyReview,
    unit: WeightUnit,
    message: String?,
    onApply: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }
    val statusLabel = when (review.status) {
        WeeklyReviewStatus.INSUFFICIENT_DATA -> "数据不足"
        WeeklyReviewStatus.RECORD_MORE -> "先补记录"
        WeeklyReviewStatus.TOO_FAST -> "掉得过快"
        WeeklyReviewStatus.PLATEAU_WATCH -> "先观察"
        WeeklyReviewStatus.PLATEAU -> "平台期"
        WeeklyReviewStatus.ON_TRACK -> "按计划"
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("本周复盘", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(review.message, style = MaterialTheme.typography.bodyMedium)
            review.averageWeightKg?.let { current ->
                Spacer(Modifier.height(6.dp))
                val previous = review.previousAverageWeightKg
                val delta = review.deltaKg
                Text(
                    buildString {
                        append("本周均重 ${formatWeight(current, unit)}")
                        if (previous != null) append(" · 上周 ${formatWeight(previous, unit)}")
                        if (delta != null) {
                            val converted = unit.fromKg(delta)
                            append(" · ")
                            append(String.format(Locale.CHINA, "%+.1f %s", converted, unit.symbol))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "记录 ${review.loggingDays}/7 天 · 完整度 ${String.format(Locale.CHINA, "%.0f%%", review.adherence * 100)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (review.suggestedDeltaKcal != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (review.suggestedDeltaKcal > 0) "建议每天 +100–150 kcal" else "建议每天 -100–150 kcal",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { showConfirm = true }) {
                        Text("调整目标")
                    }
                }
            }
            if (message != null) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        message,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onDismissMessage) {
                        Text("知道了")
                    }
                }
            }
        }
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("调整目标？") },
            text = { Text("从明天起按建议调整每日目标，今天的目标不变。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        onApply()
                    },
                ) {
                    Text("确认调整")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("保持")
                }
            },
        )
    }
}

@Composable
private fun WeightCard(
    state: TodayUiState,
    unit: WeightUnit,
    onRecord: () -> Unit,
) {
    val todayLabel = state.weightTodayKg?.let { formatWeight(it, unit) }
    val latestLabel = state.weightLatestKg?.let { formatWeight(it, unit) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRecord),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.MonitorWeight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.weight_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = todayLabel?.let { stringResource(R.string.weight_today, it) }
                        ?: stringResource(R.string.weight_not_today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (todayLabel == null && latestLabel != null) {
                    Text(
                        text = stringResource(R.string.weight_latest, latestLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onRecord) {
                Text(
                    if (state.weightTodayKg != null) {
                        stringResource(R.string.weight_edit)
                    } else {
                        stringResource(R.string.weight_record)
                    },
                )
            }
        }
    }
}

@Composable
private fun WeightDialog(
    initialWeight: Double?,
    unit: WeightUnit,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    var input by remember(initialWeight, unit) {
        mutableStateOf(initialWeight?.let { formatWeightValue(it, unit) } ?: "")
    }
    var error by remember { mutableStateOf<String?>(null) }
    val range = unit.inputRange()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weight_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                    },
                    label = {
                        Text(stringResource(R.string.weight_dialog_label, unit.symbol))
                    },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(
                    text = error ?: stringResource(R.string.weight_dialog_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = input.trim().toDoubleOrNull()
                    if (value == null || value < range.start || value > range.endInclusive) {
                        error = "请输入 ${range.start.toInt()}–${range.endInclusive.toInt()} ${unit.symbol}"
                    } else {
                        onSave(unit.toKg(value))
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun formatWeightValue(valueKg: Double, unit: WeightUnit): String =
    String.format(Locale.CHINA, "%.1f", unit.fromKg(valueKg))

private fun formatWeight(valueKg: Double, unit: WeightUnit): String =
    "${formatWeightValue(valueKg, unit)} ${unit.symbol}"

@Composable
private fun SummaryCard(state: TodayUiState) {
    val targetKcal = state.targetKcal ?: return
    val targetProtein = state.targetProteinG ?: 0
    val targetFat = state.targetFatG ?: 0
    val targetCarb = state.targetCarbG ?: 0

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CalorieRing(
                consumedKcal = state.totalKcal,
                targetKcal = targetKcal,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.today_target_source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MacroBar(
                    label = stringResource(R.string.today_protein),
                    valueG = state.totalProtein,
                    targetG = targetProtein,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                MacroBar(
                    label = stringResource(R.string.today_fat),
                    valueG = state.totalFat,
                    targetG = targetFat,
                    color = MaterialTheme.colorScheme.secondary,
                )
                MacroBar(
                    label = stringResource(R.string.today_carb),
                    valueG = state.totalCarb,
                    targetG = targetCarb,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TargetMissingCard(
    state: TodayUiState,
    onOpenOnboarding: () -> Unit,
) {
    val title = when {
        state.isLoading -> stringResource(R.string.today_target_loading)
        !state.hasProfile -> stringResource(R.string.today_no_profile_title)
        else -> stringResource(R.string.today_target_unavailable_title)
    }
    val body = when {
        state.isLoading -> "请稍候"
        !state.hasProfile -> stringResource(R.string.today_no_profile_body)
        else -> stringResource(R.string.today_target_unavailable_body)
    }
    val action = if (state.hasProfile) {
        stringResource(R.string.today_check_onboarding)
    } else {
        stringResource(R.string.today_open_onboarding)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!state.isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenOnboarding) {
                    Text(action)
                }
            }
        }
    }
}

@Composable
private fun EmptyCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.today_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.today_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MealEntryRow(
    entry: MealEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${mealLabel(entry.mealType)} · ${formatTime(entry.eatenAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "蛋白 ${entry.proteinG.toInt()}g · 脂肪 ${entry.fatG.toInt()}g · 碳水 ${entry.carbG.toInt()}g",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.kcal} kcal",
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_meal),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun mealLabel(type: MealType): String = stringResource(
    when (type) {
        MealType.BREAKFAST -> R.string.meal_breakfast
        MealType.LUNCH -> R.string.meal_lunch
        MealType.DINNER -> R.string.meal_dinner
        MealType.SNACK -> R.string.meal_snack
    },
)

private fun formatDate(date: String): String =
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))

private fun formatWeekday(date: String): String =
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE", Locale.CHINA))

private fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
