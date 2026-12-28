package com.rupayflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.AnimatedProgressBar
import com.rupayflow.app.ui.components.CategoryIcons
import com.rupayflow.app.ui.components.DonutSliceUi
import com.rupayflow.app.ui.components.EmptyStateBlock
import com.rupayflow.app.ui.components.InteractiveCashFlowChart
import com.rupayflow.app.ui.components.InteractiveDailyBarsChart
import com.rupayflow.app.ui.components.InteractiveDonutChart
import com.rupayflow.app.ui.components.MonthSelector
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.components.SurfaceGroup
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    state: MainUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val summary = state.summary
    var selectedCatId by remember(state.selectedMonth) { mutableStateOf<Long?>(null) }

    val slices = summary?.categoryBreakdown?.map { slice ->
        val cat = state.categoryMap[slice.categoryId]
        DonutSliceUi(
            categoryId = slice.categoryId,
            label = cat?.name ?: "Uncategorized",
            amountPaise = slice.amountPaise,
            percentage = slice.percentage,
            count = slice.count,
            color = cat?.let { Color(it.colorHex) } ?: RupayTheme.extra.subtleText
        )
    }.orEmpty()

    val monthLabel = DateFormatter.formatMonth(state.selectedMonth)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Insights", style = MaterialTheme.typography.headlineMedium)
                MonthSelector(
                    selectedMonth = state.selectedMonth,
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth
                )
            }
        }

        // Open stat strip directly on canvas
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OpenStat(
                    label = "Daily average",
                    value = CurrencyFormatter.formatCompactInr(summary?.avgDailyExpensePaise ?: 0L)
                )
                OpenStat(
                    label = "Largest payment",
                    value = CurrencyFormatter.formatCompactInr(summary?.biggestExpensePaise ?: 0L)
                )
                val delta = summary?.momDeltaPercent
                OpenStat(
                    label = "vs last month",
                    value = when {
                        delta == null -> "—"
                        delta >= 0f -> "+${String.format(Locale.US, "%.0f", delta)}%"
                        else -> "${String.format(Locale.US, "%.0f", delta)}%"
                    },
                    valueColor = when {
                        delta == null -> MaterialTheme.colorScheme.onBackground
                        delta > 0f -> RupayTheme.extra.expense
                        else -> RupayTheme.extra.income
                    }
                )
            }
        }

        // Interactive Category Donut
        item {
            SurfaceGroup(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(
                        title = "By category",
                        actionText = if (selectedCatId != null) "Reset" else null,
                        onActionClick = { selectedCatId = null }
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        InteractiveDonutChart(
                            slices = slices,
                            totalPaise = summary?.totalExpensePaise ?: 0L,
                            selectedCategoryId = selectedCatId,
                            onSelectSlice = { selectedCatId = it }
                        )
                    }
                    if (slices.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        slices.forEachIndexed { idx, slice ->
                            val isSelected = selectedCatId == slice.categoryId
                            val cat = state.categoryMap[slice.categoryId]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) slice.color.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .clickable {
                                        selectedCatId = if (isSelected) null else slice.categoryId
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(slice.color.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIcons.forCategory(cat),
                                        contentDescription = null,
                                        tint = slice.color,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = slice.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(slice.percentage * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = RupayTheme.extra.subtleText,
                                    modifier = Modifier.width(36.dp)
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(slice.amountPaise),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (idx < slices.lastIndex && !isSelected) {
                                HorizontalDivider(
                                    color = RupayTheme.extra.hairline,
                                    modifier = Modifier.padding(start = 46.dp, end = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6-Month Cash Flow with Net Line
        item {
            SurfaceGroup(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(title = "6-month cash flow")
                    Spacer(Modifier.height(12.dp))
                    InteractiveCashFlowChart(data = state.monthlySeries)
                }
            }
        }

        // Daily Spending Bars with Average Line
        item {
            SurfaceGroup(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp)) {
                    SectionHeader(title = "Daily spending")
                    Spacer(Modifier.height(10.dp))
                    InteractiveDailyBarsChart(
                        points = summary?.dailySeries ?: emptyList(),
                        avgDailyPaise = summary?.avgDailyExpensePaise ?: 0L,
                        monthLabel = monthLabel
                    )
                }
            }
        }

        // Top Merchants Leaderboard
        val topMerchants = summary?.topMerchants.orEmpty()
        item {
            SurfaceGroup(cornerRadius = 22.dp) {
                if (topMerchants.isEmpty()) {
                    EmptyStateBlock(
                        icon = Icons.Rounded.Storefront,
                        title = "No merchant stats yet",
                        subtitle = "Your most frequent spending spots will show up here."
                    )
                } else {
                    Column(modifier = Modifier.padding(18.dp)) {
                        SectionHeader(title = "Top merchants")
                        Spacer(Modifier.height(12.dp))
                        val maxMerchant = topMerchants.maxOf { it.amountPaise }.coerceAtLeast(1L)
                        topMerchants.forEach { m ->
                            Column(modifier = Modifier.padding(vertical = 7.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${m.merchant}  ·  ${m.count}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(m.amountPaise),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                AnimatedProgressBar(
                                    progress = m.amountPaise.toFloat() / maxMerchant.toFloat(),
                                    color = MaterialTheme.colorScheme.primary,
                                    height = 5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun OpenStat(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.subtleText)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
