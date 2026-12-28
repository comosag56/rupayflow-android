package com.rupayflow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rupayflow.app.domain.logic.DailySpendPoint
import com.rupayflow.app.domain.logic.MonthlyCashFlow
import com.rupayflow.app.ui.theme.RupayMotion
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.ui.theme.rememberAnimationsEnabled
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class DonutSliceUi(
    val categoryId: Long?,
    val label: String,
    val amountPaise: Long,
    val percentage: Float,
    val count: Int,
    val color: Color
)

/**
 * Interactive cubic Bézier spending curve with:
 * - smooth left-to-right animated draw-in
 * - subtle horizontal gridlines & optional dashed daily budget pace line
 * - press/drag scrubbing with crosshair and live readout
 */
@Composable
fun InteractiveSpendingCurve(
    points: List<DailySpendPoint>,
    monthLabel: String,
    dailyBudgetPacePaise: Long? = null,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val gridColor = RupayTheme.extra.chartGrid
    val subtleText = RupayTheme.extra.subtleText
    val warningColor = RupayTheme.extra.warning
    val surfaceColor = MaterialTheme.colorScheme.surface

    val drawProgress = remember(points.hashCode()) { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(points.hashCode(), animationsEnabled) {
        if (!animationsEnabled) {
            drawProgress.snapTo(1f)
        } else {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(RupayMotion.CHART_DRAW_MS, easing = RupayMotion.EaseOutExpo)
            )
        }
    }

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    val peakPoint = remember(points) { points.maxByOrNull { it.amountPaise } }
    val maxVal = remember(points, dailyBudgetPacePaise) {
        val dataMax = points.maxOfOrNull { it.amountPaise } ?: 0L
        val pace = dailyBudgetPacePaise ?: 0L
        maxOf(dataMax, pace, 100L)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Live scrub readout bar (always reserves height to prevent layout jump)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val active = selectedIndex?.let { points.getOrNull(it) }
            if (active != null) {
                Text(
                    text = "${monthLabel.take(3)} ${active.dayOfMonth}  ·  ${CurrencyFormatter.formatInr(active.amountPaise)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = lineColor,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (peakPoint != null && peakPoint.amountPaise > 0L) {
                Text(
                    text = "Peak ${monthLabel.take(3)} ${peakPoint.dayOfMonth}  ·  ${CurrencyFormatter.formatInr(peakPoint.amountPaise)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = subtleText
                )
            } else {
                Text(
                    text = "Drag along curve to inspect days",
                    style = MaterialTheme.typography.labelSmall,
                    color = subtleText
                )
            }
            if (dailyBudgetPacePaise != null && dailyBudgetPacePaise > 0L) {
                Text(
                    text = "Pace ${CurrencyFormatter.formatCompactInr(dailyBudgetPacePaise)}/d",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = warningColor
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(points) {
                    if (points.size < 2) return@pointerInput
                    detectTapGestures { offset ->
                        val stepX = size.width.toFloat() / (points.size - 1)
                        val idx = (offset.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                }
                .pointerInput(points) {
                    if (points.size < 2) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = { },
                        onDragCancel = { selectedIndex = null }
                    ) { change, _ ->
                        val stepX = size.width.toFloat() / (points.size - 1)
                        selectedIndex = (change.position.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val padTop = 14f
            val padBottom = 10f
            val usableH = h - padTop - padBottom

            // Quiet horizontal gridlines
            for (i in 0..2) {
                val y = padTop + usableH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f
                )
            }

            // Optional dashed budget pace line
            if (dailyBudgetPacePaise != null && dailyBudgetPacePaise > 0L) {
                val paceRatio = (dailyBudgetPacePaise.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val paceY = padTop + usableH * (1f - paceRatio)
                drawLine(
                    color = warningColor.copy(alpha = 0.65f),
                    start = Offset(0f, paceY),
                    end = Offset(w, paceY),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            }

            if (points.size < 2) return@Canvas
            val stepX = w / (points.size - 1).coerceAtLeast(1)
            val coords = points.mapIndexed { idx, pt ->
                val ratio = (pt.amountPaise.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                Offset(idx * stepX, padTop + usableH * (1f - ratio))
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.lastIndex) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h - padBottom)
                lineTo(coords.first().x, h - padBottom)
                close()
            }

            clipRect(right = w * drawProgress.value) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0.0f)),
                        startY = padTop,
                        endY = h
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Crosshair + focus ring when scrubbing
            val focusIdx = selectedIndex ?: coords.lastIndex
            if (drawProgress.value > 0.92f || selectedIndex != null) {
                val pt = coords[focusIdx]
                if (selectedIndex != null) {
                    drawLine(
                        color = lineColor.copy(alpha = 0.35f),
                        start = Offset(pt.x, padTop),
                        end = Offset(pt.x, h - padBottom),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
                drawCircle(color = lineColor.copy(alpha = 0.22f), radius = if (selectedIndex != null) 14f else 10f, center = pt)
                drawCircle(color = surfaceColor, radius = 6.5f, center = pt)
                drawCircle(color = lineColor, radius = 4.5f, center = pt)
            }
        }

        // Day axis markers
        if (points.size >= 3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1", style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.tertiaryText)
                Text("${points.size / 2}", style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.tertiaryText)
                Text("${points.last().dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.tertiaryText)
            }
        }
    }
}

/**
 * Interactive Category Donut Chart:
 * - animated radial sweep-in on load/month change
 * - tap any slice (or legend row via callback) to focus it with smooth center crossfade
 */
@Composable
fun InteractiveDonutChart(
    slices: List<DonutSliceUi>,
    totalPaise: Long,
    selectedCategoryId: Long?,
    onSelectSlice: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    chartSize: Dp = 204.dp,
    strokeWidth: Dp = 22.dp
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val trackColor = RupayTheme.extra.chartGrid

    val sweepProgress = remember(slices.hashCode(), totalPaise) { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(slices.hashCode(), totalPaise, animationsEnabled) {
        if (!animationsEnabled) {
            sweepProgress.snapTo(1f)
        } else {
            sweepProgress.snapTo(0f)
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(700, easing = RupayMotion.EaseOutExpo)
            )
        }
    }

    val selectedSlice = slices.firstOrNull { it.categoryId == selectedCategoryId }

    Box(
        modifier = modifier.size(chartSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(chartSize)
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty() || totalPaise <= 0L) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        if (dist < size.width * 0.24f) {
                            onSelectSlice(null)
                            return@detectTapGestures
                        }
                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (angle < 0f) angle += 360f
                        var acc = 0f
                        for (s in slices) {
                            val sweep = s.percentage * 360f
                            if (angle in acc..(acc + sweep)) {
                                onSelectSlice(if (selectedCategoryId == s.categoryId) null else s.categoryId)
                                return@detectTapGestures
                            }
                            acc += sweep
                        }
                    }
                }
        ) {
            val baseStroke = strokeWidth.toPx()
            val maxExtra = 10f
            val baseInset = baseStroke / 2f + maxExtra

            if (slices.isEmpty() || totalPaise <= 0L) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(baseInset, baseInset),
                    size = Size(size.width - baseInset * 2, size.height - baseInset * 2),
                    style = Stroke(width = baseStroke, cap = StrokeCap.Round)
                )
                return@Canvas
            }

            var startAngle = -90f
            val totalSweepBudget = 360f * sweepProgress.value
            val gap = if (slices.size > 1) 2.5f else 0f

            slices.forEach { slice ->
                val rawSweep = (slice.percentage * 360f).coerceAtLeast(2f)
                val visibleStart = startAngle - (-90f)
                val remaining = (totalSweepBudget - visibleStart).coerceAtLeast(0f)
                val drawSweep = minOf(rawSweep - gap, remaining).coerceAtLeast(0f)
                val isSelected = selectedCategoryId != null && selectedCategoryId == slice.categoryId
                val isDimmed = selectedCategoryId != null && !isSelected

                if (drawSweep > 0.5f) {
                    val activeStroke = if (isSelected) baseStroke + 8f else baseStroke
                    val offsetOut = if (isSelected) 5f else 0f
                    val midRad = ((startAngle + drawSweep / 2f) * PI / 180.0)
                    val shift = Offset(
                        (cos(midRad) * offsetOut).toFloat(),
                        (sin(midRad) * offsetOut).toFloat()
                    )
                    drawArc(
                        color = slice.color.copy(alpha = if (isDimmed) 0.30f else 1f),
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = Offset(baseInset + shift.x, baseInset + shift.y),
                        size = Size(size.width - baseInset * 2, size.height - baseInset * 2),
                        style = Stroke(width = activeStroke, cap = StrokeCap.Butt)
                    )
                }
                startAngle += rawSweep
            }
        }

        // Smooth center readout crossfade
        AnimatedContent(
            targetState = selectedSlice,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.94f)) togetherWith
                    fadeOut(tween(120))
            },
            label = "donut_center"
        ) { focused ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                if (focused != null) {
                    Text(
                        text = focused.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = focused.color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatCompactInr(focused.amountPaise),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(focused.percentage * 100).roundToInt()}% · ${focused.count} txn${if (focused.count == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = RupayTheme.extra.subtleText
                    )
                } else {
                    Text(
                        text = "Total spent",
                        style = MaterialTheme.typography.labelSmall,
                        color = RupayTheme.extra.subtleText
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.formatCompactInr(totalPaise),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (slices.isNotEmpty()) {
                        Text(
                            text = "Tap slice to focus",
                            style = MaterialTheme.typography.labelSmall,
                            color = RupayTheme.extra.tertiaryText
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive 6-Month Cash Flow chart with grouped animated bars, net line overlay,
 * horizontal gridlines, and tap-to-inspect monthly summary.
 */
@Composable
fun InteractiveCashFlowChart(
    data: List<MonthlyCashFlow>,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val incomeColor = RupayTheme.extra.income
    val expenseColor = RupayTheme.extra.expense
    val netColor = MaterialTheme.colorScheme.primary
    val gridColor = RupayTheme.extra.chartGrid

    val rise = remember(data.hashCode()) { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(data.hashCode(), animationsEnabled) {
        if (!animationsEnabled) {
            rise.snapTo(1f)
        } else {
            rise.snapTo(0f)
            rise.animateTo(1f, animationSpec = tween(580, easing = RupayMotion.EaseOutExpo))
        }
    }

    var selectedIdx by remember(data) { mutableIntStateOf(data.lastIndex.coerceAtLeast(0)) }
    val active = data.getOrNull(selectedIdx)
    val maxVal = data.maxOfOrNull { maxOf(it.incomePaise, it.expensePaise) }?.coerceAtLeast(100L) ?: 100L

    Column(modifier = modifier.fillMaxWidth()) {
        if (active != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RupayTheme.extra.elevatedSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = DateFormatter.formatShortMonth(active.monthKey),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "+${CurrencyFormatter.formatCompactInr(active.incomePaise)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = incomeColor,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "-${CurrencyFormatter.formatCompactInr(active.expensePaise)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = expenseColor,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Net ${CurrencyFormatter.formatCompactInr(active.netPaise)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = netColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .pointerInput(data) {
                    detectTapGestures { offset ->
                        if (data.isEmpty()) return@detectTapGestures
                        val groupW = size.width.toFloat() / data.size
                        selectedIdx = (offset.x / groupW).toInt().coerceIn(0, data.lastIndex)
                    }
                }
        ) {
            if (data.isEmpty()) return@Canvas
            val padTop = 10f
            val padBottom = 6f
            val usableH = size.height - padTop - padBottom

            for (i in 0..2) {
                val y = padTop + usableH * (i / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
            }

            val groupW = size.width / data.size
            val barW = (groupW * 0.25f).coerceAtMost(26f)
            val gap = 6f
            val netPoints = mutableListOf<Offset>()

            data.forEachIndexed { idx, m ->
                val centerX = idx * groupW + groupW / 2f
                val isSelected = idx == selectedIdx
                val barAlpha = if (isSelected) 1f else 0.55f

                if (isSelected) {
                    drawRoundRect(
                        color = netColor.copy(alpha = 0.08f),
                        topLeft = Offset(idx * groupW + 6f, 0f),
                        size = Size(groupW - 12f, size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }

                val incH = ((m.incomePaise.toFloat() / maxVal.toFloat()) * usableH * rise.value)
                    .coerceAtLeast(if (m.incomePaise > 0L) 6f else 2f)
                val expH = ((m.expensePaise.toFloat() / maxVal.toFloat()) * usableH * rise.value)
                    .coerceAtLeast(if (m.expensePaise > 0L) 6f else 2f)

                drawRoundRect(
                    color = incomeColor.copy(alpha = barAlpha),
                    topLeft = Offset(centerX - barW - gap / 2f, size.height - padBottom - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = expenseColor.copy(alpha = barAlpha),
                    topLeft = Offset(centerX + gap / 2f, size.height - padBottom - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(6f, 6f)
                )

                val netNorm = ((m.netPaise.toFloat() / maxVal.toFloat()) * 0.5f + 0.5f).coerceIn(0.08f, 0.92f)
                netPoints += Offset(centerX, padTop + usableH * (1f - netNorm))
            }

            if (netPoints.size >= 2 && rise.value > 0.3f) {
                val path = Path().apply {
                    moveTo(netPoints.first().x, netPoints.first().y)
                    for (i in 0 until netPoints.lastIndex) {
                        val p0 = netPoints[i]
                        val p1 = netPoints[i + 1]
                        val mx = (p0.x + p1.x) / 2f
                        cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
                    }
                }
                drawPath(
                    path = path,
                    color = netColor.copy(alpha = 0.85f * rise.value),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
                netPoints.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = netColor,
                        radius = if (idx == selectedIdx) 6f else 3.5f,
                        center = pt
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            data.forEachIndexed { idx, m ->
                Text(
                    text = DateFormatter.formatShortMonth(m.monthKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == selectedIdx) MaterialTheme.colorScheme.onSurface else RupayTheme.extra.tertiaryText,
                    fontWeight = if (idx == selectedIdx) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = incomeColor, label = "Income")
            Spacer(Modifier.width(14.dp))
            LegendDot(color = expenseColor, label = "Spent")
            Spacer(Modifier.width(14.dp))
            LegendDot(color = netColor, label = "Net line")
        }
    }
}

/**
 * Animated Daily Spending Bars with dashed average daily spend reference line
 * and tap-to-inspect day readout.
 */
@Composable
fun InteractiveDailyBarsChart(
    points: List<DailySpendPoint>,
    avgDailyPaise: Long,
    monthLabel: String,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val barColor = MaterialTheme.colorScheme.primary
    val expenseColor = RupayTheme.extra.expense
    val emptyColor = RupayTheme.extra.chartGrid
    val warningColor = RupayTheme.extra.warning

    val rise = remember(points.hashCode()) { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(points.hashCode(), animationsEnabled) {
        if (!animationsEnabled) {
            rise.snapTo(1f)
        } else {
            rise.snapTo(0f)
            rise.animateTo(1f, animationSpec = tween(550, easing = RupayMotion.EaseOutExpo))
        }
    }

    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }
    val maxVal = maxOf(points.maxOfOrNull { it.amountPaise } ?: 0L, avgDailyPaise, 100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val active = selectedIdx?.let { points.getOrNull(it) }
            Text(
                text = if (active != null) {
                    "${monthLabel.take(3)} ${active.dayOfMonth}: ${CurrencyFormatter.formatInr(active.amountPaise)}"
                } else {
                    "Tap any bar to see that day"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (active != null) barColor else RupayTheme.extra.subtleText,
                fontWeight = if (active != null) FontWeight.SemiBold else FontWeight.Normal
            )
            if (avgDailyPaise > 0L) {
                Text(
                    text = "Avg ${CurrencyFormatter.formatCompactInr(avgDailyPaise)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = warningColor
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val slotW = size.width.toFloat() / points.size
                        val idx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                        selectedIdx = if (selectedIdx == idx) null else idx
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val slotW = size.width / points.size
            val barW = (slotW * 0.62f).coerceAtLeast(3f)

            points.forEachIndexed { idx, pt ->
                val isSelected = selectedIdx == idx
                val baseH = if (pt.amountPaise <= 0L) 3f else ((pt.amountPaise.toFloat() / maxVal.toFloat()) * size.height * rise.value).coerceAtLeast(6f)
                val x = idx * slotW + (slotW - barW) / 2f
                val alpha = when {
                    pt.amountPaise <= 0L -> 1f
                    selectedIdx == null || isSelected -> 1f
                    else -> 0.42f
                }
                drawRoundRect(
                    color = if (pt.amountPaise > 0L) {
                        if (avgDailyPaise > 0L && pt.amountPaise > avgDailyPaise * 2) expenseColor.copy(alpha = alpha)
                        else barColor.copy(alpha = alpha)
                    } else emptyColor,
                    topLeft = Offset(x, size.height - baseH),
                    size = Size(barW, baseH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            if (avgDailyPaise > 0L) {
                val avgY = size.height - (avgDailyPaise.toFloat() / maxVal.toFloat()) * size.height
                drawLine(
                    color = warningColor.copy(alpha = 0.72f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }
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
