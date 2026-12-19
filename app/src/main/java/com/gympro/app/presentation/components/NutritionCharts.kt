package com.gympro.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gympro.app.presentation.theme.GymColors

/**
 * One bar per value (7 or 30 days), with an optional dashed horizontal [target] line.
 * Days without data are drawn as a thin grey stub. Only the first, middle and last labels are shown so 30 bars stay readable.
 */
@Composable
fun TargetBarChart(
    values: List<Float?>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    target: Float? = null,
    barColor: Color = GymColors.Purple,
    chartHeight: Dp = 160.dp
) {
    val maxValue = maxOf(values.filterNotNull().maxOrNull() ?: 0f, target ?: 0f, 1f) * 1.1f
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val barWidth = (slot * 0.62f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barWidth) / 2f
                if (v == null || v <= 0f) {
                    drawRoundRect(
                        Color.White.copy(alpha = 0.08f), Offset(x, size.height - 4f), Size(barWidth, 4f), CornerRadius(2f, 2f)
                    )
                } else {
                    val h = (v / maxValue) * size.height
                    drawRoundRect(barColor, Offset(x, size.height - h), Size(barWidth, h), CornerRadius(barWidth / 3f, barWidth / 3f))
                }
            }
            if (target != null && target > 0f) {
                val y = size.height - (target / maxValue) * size.height
                drawLine(
                    GymColors.Orange, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )
            }
        }
        if (labels.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(labels.first(), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary, modifier = Modifier.weight(1f))
                if (labels.size > 2) {
                    Text(labels[labels.size / 2], style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                }
                Text(
                    labels.last(), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }
    }
}
