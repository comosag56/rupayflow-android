package com.rupayflow.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rupayflow.app.domain.logic.DailySpendPoint
import com.rupayflow.app.domain.logic.MonthlyCashFlow
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter

data class DonutSliceUi(
    val label: String,
    val emoji: String,
    val amountPaise: Long,
    val percentage: Float,
    val color: Color
)

@Composable
fun SpendingAreaChart(
    points: List<DailySpendPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = RupayTheme.extra.income
) {
    val maxVal = (points.maxOfOrNull { it.amountPaise } ?: 0L).coerceAtLeast(1L)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        if (points.size < 2) return@Canvas
        val w = size.width
        val h = size.height
        val padTop = 10f
        val padBottom = 10f
        val usableH = h - padTop - padBottom
        val stepX = w / (points.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        points.forEachIndexed { idx, pt ->
            val x = idx * stepX
            val ratio = pt.amountPaise.toFloat() / maxVal.toFloat()
            val y = padTop + usableH * (1f - ratio)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f)),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Subtle highlight dot on the last point
        val last = points.last()
        val lastY = padTop + usableH * (1f - (last.amountPaise.toFloat() / maxVal.toFloat()))
        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 12f, center = Offset(w, lastY))
        drawCircle(color = lineColor, radius = 5f, center = Offset(w, lastY))
    }
}

@Composable
fun CategoryDonutChart(
    slices: List<DonutSliceUi>,
    totalPaise: Long,
    modifier: Modifier = Modifier,
    chartSize: Dp = 180.dp,
    strokeWidth: Dp = 24.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier.size(chartSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(chartSize)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)

            if (slices.isEmpty() || totalPaise <= 0L) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                return@Canvas
            }

            var startAngle = -90f
            val gap = if (slices.size > 1) 2.5f else 0f
            slices.forEach { slice ->
                val sweep = (slice.percentage * 360f).coerceAtLeast(2f)
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = (sweep - gap).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "TOTAL SPENT",
                style = MaterialTheme.typography.labelSmall,
                color = RupayTheme.extra.subtleText
            )
            Text(
                text = CurrencyFormatter.formatCompactInr(totalPaise),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun IncomeExpenseBarChart(
    data: List<MonthlyCashFlow>,
    modifier: Modifier = Modifier
) {
    val incomeColor = RupayTheme.extra.income
    val expenseColor = RupayTheme.extra.expense
    val maxVal = data.maxOfOrNull { maxOf(it.incomePaise, it.expensePaise) }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (data.isEmpty()) return@Canvas
            val groupW = size.width / data.size
            val barW = (groupW * 0.28f).coerceAtMost(32f)
            val gap = 6f
            val usableH = size.height - 8f

            data.forEachIndexed { idx, m ->
                val centerX = idx * groupW + groupW / 2f
                val incH = (m.incomePaise.toFloat() / maxVal.toFloat()) * usableH
                val expH = (m.expensePaise.toFloat() / maxVal.toFloat()) * usableH

                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX - barW - gap / 2f, size.height - incH),
                    size = Size(barW, incH.coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX + gap / 2f, size.height - expH),
                    size = Size(barW, expH.coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            data.forEach { m ->
                Text(
                    text = DateFormatter.formatShortMonth(m.monthKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = RupayTheme.extra.subtleText
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = incomeColor, label = "Income")
            Spacer(Modifier.width(16.dp))
            LegendDot(color = expenseColor, label = "Expense")
        }
    }
}

@Composable
fun DailyBarsChart(
    points: List<DailySpendPoint>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val maxVal = (points.maxOfOrNull { it.amountPaise } ?: 0L).coerceAtLeast(1L)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        if (points.isEmpty()) return@Canvas
        val slotW = size.width / points.size
        val barW = (slotW * 0.62f).coerceAtLeast(3f)

        points.forEachIndexed { idx, pt ->
            val h = if (pt.amountPaise <= 0L) 3f else ((pt.amountPaise.toFloat() / maxVal.toFloat()) * size.height).coerceAtLeast(6f)
            val x = idx * slotW + (slotW - barW) / 2f
            drawRoundRect(
                color = if (pt.amountPaise > 0L) barColor else barColor.copy(alpha = 0.14f),
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RupayTheme.extra.subtleText
        )
    }
}
