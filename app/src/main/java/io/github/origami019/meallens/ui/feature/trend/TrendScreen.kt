package io.github.origami019.meallens.ui.feature.trend

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.origami019.meallens.domain.trend.TrendData
import io.github.origami019.meallens.domain.trend.TrendDay
import io.github.origami019.meallens.domain.trend.TrendWindow
import io.github.origami019.meallens.ui.settings.LocalWeightUnit
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun TrendRoute(
    onBack: () -> Unit,
    viewModel: TrendViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrendScreen(state = state, onBack = onBack, onWindow = viewModel::setWindow)
}

@Composable
fun TrendScreen(
    state: TrendData,
    onBack: () -> Unit,
    onWindow: (TrendWindow) -> Unit,
) {
    val unit = LocalWeightUnit.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Text("趋势", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "体重和饮食随时间的变化",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrendWindow.entries.forEach { window ->
                FilterChip(
                    selected = state.window == window,
                    onClick = { onWindow(window) },
                    label = { Text(window.label) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(
                title = "体重变化",
                value = state.weightChangeKg?.let { formatChange(it, unit) } ?: "--",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "平均摄入",
                value = state.averageKcal?.let { "$it kcal" } ?: "--",
                modifier = Modifier.weight(1f),
            )
            MetricCard(
                title = "蛋白达标",
                value = if (state.targetProteinG == null) "--" else "${state.proteinHitDays}/${state.recordedDays} 天",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))
        ChartCard(
            title = "体重趋势",
            subtitle = when {
                !state.hasAnyWeight -> "还没有体重记录"
                state.weightChangeKg == null -> "至少记录两天才能看变化"
                else -> "窗口内 ${state.days.count { it.weightKg != null }} 条记录"
            },
        ) {
            if (state.hasAnyWeight) {
                WeightLineChart(state.days, unit)
            } else {
                EmptyChart("在今日页记录体重后，这里会出现折线。")
            }
        }
        Spacer(Modifier.height(16.dp))
        ChartCard(
            title = "每日摄入",
            subtitle = if (state.targetKcal == null) {
                "暂无每日目标"
            } else {
                "目标 ${state.targetKcal} kcal · 有记录 ${state.recordedDays} 天"
            },
        ) {
            if (state.hasAnyMeals) {
                CalorieBarChart(state.days, state.targetKcal)
            } else {
                EmptyChart("记录一餐后，这里会出现每日热量柱状图。")
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "趋势只用于观察变化；体重受饮水、盐分和测量时间影响，单日波动不必过度解读。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun EmptyChart(message: String) {
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeightLineChart(days: List<TrendDay>, unit: io.github.origami019.meallens.domain.settings.WeightUnit) {
    val values = days.mapNotNull { it.weightKg }
    val minValue = values.minOrNull() ?: return
    val maxValue = values.maxOrNull() ?: return
    val span = max(0.5, (maxValue - minValue) * 1.2)
    val low = (minValue + maxValue) / 2 - span / 2
    val high = (minValue + maxValue) / 2 + span / 2
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val pointColor = MaterialTheme.colorScheme.tertiary

    Canvas(Modifier.fillMaxWidth().height(190.dp)) {
        val top = 10.dp.toPx()
        val bottom = size.height - 10.dp.toPx()
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val width = right - left
        val height = bottom - top
        for (i in 0..2) {
            val y = top + height * i / 2f
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
        }
        val points = days.mapIndexedNotNull { index, day ->
            day.weightKg?.let { value ->
                val x = if (days.size <= 1) left + width / 2 else left + width * index / (days.size - 1)
                val y = top + height * ((high - value) / (high - low)).toFloat()
                Offset(x, y)
            }
        }
        if (points.size == 1) {
            drawCircle(lineColor, radius = 4.dp.toPx(), center = points.first())
        } else if (points.size > 1) {
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx()))
            points.forEach { drawCircle(pointColor, radius = 3.5.dp.toPx(), center = it) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            formatDate(days.firstOrNull()?.date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "${formatWeight(low, unit)} - ${formatWeight(high, unit)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            formatDate(days.lastOrNull()?.date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CalorieBarChart(days: List<TrendDay>, targetKcal: Int?) {
    val maxKcal = max(
        targetKcal ?: 0,
        days.maxOfOrNull { it.kcal } ?: 0,
    ).coerceAtLeast(1) * 1.15f
    val barColor = MaterialTheme.colorScheme.primary
    val targetColor = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val top = 8.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        val height = bottom - top
        val step = size.width / days.size.coerceAtLeast(1)
        val barWidth = (step * 0.58f).coerceAtLeast(2.dp.toPx())
        days.forEachIndexed { index, day ->
            if (day.kcal > 0) {
                val barHeight = height * (day.kcal / maxKcal).coerceIn(0f, 1f)
                val x = step * index + (step - barWidth) / 2
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, bottom - barHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                )
            }
        }
        if (targetKcal != null) {
            val y = bottom - height * (targetKcal / maxKcal).coerceIn(0f, 1f)
            drawLine(targetColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            formatDate(days.firstOrNull()?.date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (targetKcal != null) {
            Text(
                "目标线 $targetKcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            formatDate(days.lastOrNull()?.date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatDate(date: java.time.LocalDate?): String =
    date?.format(DateTimeFormatter.ofPattern("MM/dd")) ?: "--"

private fun formatWeight(kg: Double, unit: io.github.origami019.meallens.domain.settings.WeightUnit): String =
    String.format(Locale.CHINA, "%.1f %s", unit.fromKg(kg), unit.symbol)

private fun formatChange(kg: Double, unit: io.github.origami019.meallens.domain.settings.WeightUnit): String {
    val value = unit.fromKg(kg)
    val sign = if (value > 0) "+" else ""
    return String.format(Locale.CHINA, "%s%.1f %s", sign, value, unit.symbol)
}
