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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.EmptyStateCard
import com.rupayflow.app.ui.components.MonthSelector
import com.rupayflow.app.ui.components.RupayCard
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.components.SpendingAreaChart
import com.rupayflow.app.ui.components.TransactionRow
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter

@Composable
fun HomeScreen(
    state: MainUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenUncategorized: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenPermissions: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit
) {
    val summary = state.summary
    val income = summary?.totalIncomePaise ?: 0L
    val expense = summary?.totalExpensePaise ?: 0L
    val net = summary?.netCashFlowPaise ?: 0L
    val monthKey = state.selectedMonth.toString()
    val overallBudget = state.budgets.firstOrNull { it.monthKey == monthKey && it.categoryId == null }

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
                Column {
                    Text(
                        text = "RupayFlow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Auto UPI Money Manager",
                        style = MaterialTheme.typography.bodySmall,
                        color = RupayTheme.extra.subtleText
                    )
                }
                MonthSelector(
                    selectedMonth = state.selectedMonth,
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth
                )
            }
        }

        // Permission setup banner if core permissions missing
        if (!state.permissions.coreReady) {
            item {
                RupayCard(onClick = onOpenPermissions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(RupayTheme.extra.warning.copy(alpha = 0.08f))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(RupayTheme.extra.warning.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = RupayTheme.extra.warning
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Finish Auto-Detection Setup",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Enable SMS/Notifications & Floating Popup",
                                style = MaterialTheme.typography.bodySmall,
                                color = RupayTheme.extra.subtleText
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = RupayTheme.extra.subtleText
                        )
                    }
                }
            }
        }

        // Uncategorized Queue Banner
        if (state.uncategorized.isNotEmpty()) {
            item {
                RupayCard(onClick = onOpenUncategorized) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.uncategorized.size} uncategorized payment${if (state.uncategorized.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Tap to tag them in one quick flow",
                                style = MaterialTheme.typography.bodySmall,
                                color = RupayTheme.extra.subtleText
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Hero Net Cash Flow Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0E2B22), Color(0xFF121F1B))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "NET CASH FLOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF86EFAC),
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.formatInr(net, signed = true),
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CashFlowStatPill(
                            label = "Spent",
                            amount = CurrencyFormatter.formatInr(expense),
                            color = Color(0xFFFB7185),
                            isInflow = false,
                            modifier = Modifier.weight(1f)
                        )
                        CashFlowStatPill(
                            label = "Income",
                            amount = CurrencyFormatter.formatInr(income),
                            color = Color(0xFF34D399),
                            isInflow = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (overallBudget != null && overallBudget.limitPaise > 0L) {
                        Spacer(Modifier.height(16.dp))
                        val progress = (expense.toFloat() / overallBudget.limitPaise.toFloat()).coerceIn(0f, 1f)
                        val remaining = overallBudget.limitPaise - expense
                        val barColor = when {
                            expense > overallBudget.limitPaise -> Color(0xFFFB7185)
                            progress * 100f >= overallBudget.alertThresholdPercent -> Color(0xFFFBBF24)
                            else -> Color(0xFF34D399)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Monthly Budget",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB7CCC3)
                            )
                            Text(
                                text = if (remaining >= 0) "${CurrencyFormatter.formatInr(remaining)} left" else "${CurrencyFormatter.formatInr(-remaining)} over",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = barColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = barColor,
                            trackColor = Color(0xFF1F3830),
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        // Daily spending trend chart
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Spending Trend",
                        actionText = "Insights",
                        onActionClick = onOpenInsights
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Avg ${CurrencyFormatter.formatInr(summary?.avgDailyExpensePaise ?: 0L)} / day",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = RupayTheme.extra.subtleText
                    )
                    Spacer(Modifier.height(10.dp))
                    SpendingAreaChart(
                        points = summary?.dailySeries ?: emptyList(),
                        lineColor = RupayTheme.extra.expense
                    )
                }
            }
        }

        // Top Categories Preview
        val topCats = summary?.categoryBreakdown?.take(4).orEmpty()
        if (topCats.isNotEmpty()) {
            item {
                RupayCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Top Categories",
                            actionText = "See all",
                            onActionClick = onOpenInsights
                        )
                        Spacer(Modifier.height(10.dp))
                        topCats.forEachIndexed { idx, slice ->
                            val cat = state.categoryMap[slice.categoryId]
                            val color = cat?.let { Color(it.colorHex) } ?: RupayTheme.extra.subtleText
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = cat?.iconEmoji ?: "❓", fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = cat?.name ?: "Uncategorized",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = CurrencyFormatter.formatInr(slice.amountPaise),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { slice.percentage.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = color,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                            if (idx < topCats.lastIndex) Spacer(Modifier.height(2.dp))
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Activity",
                actionText = if (state.transactions.isNotEmpty()) "View ledger" else null,
                onActionClick = onOpenLedger
            )
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "⚡",
                    title = "No transactions yet",
                    subtitle = "Go to More → Simulate UPI Payment or run SMS Backfill to see RupayFlow in action."
                )
            }
        } else {
            item {
                RupayCard {
                    Column {
                        val recent = state.transactions.take(6)
                        recent.forEachIndexed { idx, txn ->
                            TransactionRow(
                                txn = txn,
                                category = state.categoryMap[txn.categoryId],
                                accountName = state.accountMap[txn.accountId]?.name,
                                onClick = { onTransactionClick(txn) }
                            )
                            if (idx < recent.lastIndex) {
                                HorizontalDivider(
                                    color = RupayTheme.extra.cardBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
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
private fun CashFlowStatPill(
    label: String,
    amount: String,
    color: Color,
    isInflow: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF172C25))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isInflow) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9FB4AC))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
