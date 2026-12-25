package com.rupayflow.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.CategoryDonutChart
import com.rupayflow.app.ui.components.DailyBarsChart
import com.rupayflow.app.ui.components.DonutSliceUi
import com.rupayflow.app.ui.components.EmptyStateCard
import com.rupayflow.app.ui.components.IncomeExpenseBarChart
import com.rupayflow.app.ui.components.MonthSelector
import com.rupayflow.app.ui.components.RupayCard
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import java.util.Locale

@Composable
fun InsightsScreen(
    state: MainUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val summary = state.summary
    val slices = summary?.categoryBreakdown?.map { slice ->
        val cat = state.categoryMap[slice.categoryId]
        DonutSliceUi(
            label = cat?.name ?: "Uncategorized",
            emoji = cat?.iconEmoji ?: "❓",
            amountPaise = slice.amountPaise,
            percentage = slice.percentage,
            color = cat?.let { Color(it.colorHex) } ?: RupayTheme.extra.subtleText
        )
    }.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

        // Key metrics row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    label = "Avg / day",
                    value = CurrencyFormatter.formatCompactInr(summary?.avgDailyExpensePaise ?: 0L),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    label = "Biggest",
                    value = CurrencyFormatter.formatCompactInr(summary?.biggestExpensePaise ?: 0L),
                    modifier = Modifier.weight(1f)
                )
                val delta = summary?.momDeltaPercent
                StatCard(
                    label = "vs Last Mo",
                    value = when {
                        delta == null -> "—"
                        delta >= 0f -> "+${String.format(Locale.US, "%.0f", delta)}%"
                        else -> "${String.format(Locale.US, "%.0f", delta)}%"
                    },
                    valueColor = when {
                        delta == null -> MaterialTheme.colorScheme.onSurface
                        delta > 0f -> RupayTheme.extra.expense
                        else -> RupayTheme.extra.income
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Donut Breakdown
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = "Category Breakdown")
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CategoryDonutChart(
                            slices = slices,
                            totalPaise = summary?.totalExpensePaise ?: 0L
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    if (slices.isEmpty()) {
                        Text(
                            text = "No expenses recorded for this month yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RupayTheme.extra.subtleText
                        )
                    } else {
                        slices.forEach { slice ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(slice.color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text = "${slice.emoji} ${slice.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    text = "${(slice.percentage * 100).toInt()}%",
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
                        }
                    }
                }
            }
        }

        // 6-Month Income vs Expense
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = "6-Month Cash Flow")
                    Spacer(Modifier.height(14.dp))
                    IncomeExpenseBarChart(data = state.monthlySeries)
                }
            }
        }

        // Daily Spending Bars
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = "Daily Spend Rhythm")
                    Spacer(Modifier.height(12.dp))
                    DailyBarsChart(points = summary?.dailySeries ?: emptyList())
                }
            }
        }

        // Top Merchants Leaderboard
        val topMerchants = summary?.topMerchants.orEmpty()
        item {
            if (topMerchants.isEmpty()) {
                EmptyStateCard(
                    emoji = "🏪",
                    title = "No merchant insights yet",
                    subtitle = "Once transactions are logged, your top spending spots appear here."
                )
            } else {
                RupayCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Top Merchants")
                        Spacer(Modifier.height(10.dp))
                        val maxMerchant = topMerchants.maxOf { it.amountPaise }.coerceAtLeast(1L)
                        topMerchants.forEach { m ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${m.merchant} (${m.count})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatInr(m.amountPaise),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (m.amountPaise.toFloat() / maxMerchant.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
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
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    RupayCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.subtleText)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontSize = 15.sp),
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
