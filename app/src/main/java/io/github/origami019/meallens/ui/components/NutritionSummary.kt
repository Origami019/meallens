package io.github.origami019.meallens.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.origami019.meallens.R

@Composable
fun CalorieRing(
    consumedKcal: Int,
    targetKcal: Int,
    modifier: Modifier = Modifier,
) {
    val fraction = if (targetKcal > 0) {
        (consumedKcal.toFloat() / targetKcal).coerceIn(0f, 1f)
    } else {
        0f
    }
    val over = consumedKcal > targetKcal
    val sweep by animateFloatAsState(
        targetValue = fraction * 360f,
        animationSpec = tween(durationMillis = 600),
        label = "calorieSweep",
    )
    val progressColor = if (over) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val remaining = (targetKcal - consumedKcal).coerceAtLeast(0)
    val description = if (over) {
        stringResource(
            R.string.today_ring_over_desc,
            consumedKcal,
            consumedKcal - targetKcal,
        )
    } else {
        stringResource(
            R.string.today_ring_desc,
            consumedKcal,
            targetKcal,
            remaining,
        )
    }

    Box(
        modifier = modifier
            .size(220.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (sweep > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = consumedKcal.toString(),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "kcal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (over) {
                    stringResource(R.string.today_over, consumedKcal - targetKcal)
                } else {
                    stringResource(R.string.today_remaining, remaining)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun MacroBar(
    label: String,
    valueG: Double,
    targetG: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val fraction = if (targetG > 0) {
        (valueG / targetG).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val over = targetG > 0 && valueG > targetG
    val barColor = if (over) MaterialTheme.colorScheme.error else color
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 600),
        label = "macroBar",
    )
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.today_macro_value,
                    valueG.toInt(),
                    targetG,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
        ) {
            val radius = size.height / 2f
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(radius, radius),
            )
            if (animatedFraction > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(size.width * animatedFraction, size.height),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }
    }
}
