package com.rupayflow.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.AnimatedCurrencyText
import com.rupayflow.app.ui.components.AnimatedProgressBar
import com.rupayflow.app.ui.components.CategoryIcons
import com.rupayflow.app.ui.components.EmptyStateBlock
import com.rupayflow.app.ui.components.InteractiveSpendingCurve
import com.rupayflow.app.ui.components.MonthSelector
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.components.SurfaceGroup
import com.rupayflow.app.ui.components.TransactionRow
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.ui.theme.pressScale
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter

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
    val dailyPacePaise = overallBudget?.let {
        if (it.limitPaise > 0L) it.limitPaise / state.selectedMonth.lengthOfMonth() else null
    }
    val monthShortName = DateFormatter.formatMonth(state.selectedMonth)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header + Month Picker directly on canvas
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                MonthSelector(
                    selectedMonth = state.selectedMonth,
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth
                )
            }
        }

        // Action banners (Setup / Uncategorized queue)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = !state.permissions.coreReady,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    CompactBanner(
                        icon = Icons.Rounded.Tune,
                        tint = RupayTheme.extra.warning,
                        title = "Finish setup to catch payments automatically",
                        subtitle = "Allow SMS or notification access and floating popup",
                        onClick = onOpenPermissions
                    )
                }

                AnimatedVisibility(
                    visible = state.uncategorized.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val count = state.uncategorized.size
                    CompactBanner(
                        icon = Icons.Rounded.Label,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "$count payment${if (count == 1) "" else "s"} to categorize",
                        subtitle = "Tap to sort them quickly",
                        onClick = onOpenUncategorized
                    )
                }
            }
        }

        // Open balance + income/expense split directly on canvas (no boxy hero card)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = "Net cash flow",
                    style = MaterialTheme.typography.bodySmall,
                    color = RupayTheme.extra.subtleText
                )
                Spacer(Modifier.height(4.dp))
                AnimatedCurrencyText(
                    paise = net,
                    signed = true,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    FlowMetric(
                        label = "Spent",
                        paise = expense,
                        color = RupayTheme.extra.expense,
                        isIncome = false
                    )
                    FlowMetric(
                        label = "Income",
                        paise = income,
                        color = RupayTheme.extra.income,
                        isIncome = true
                    )
                    FlowMetric(
                        label = "Per day",
                        paise = summary?.avgDailyExpensePaise ?: 0L,
                        color = RupayTheme.extra.subtleText,
                        isIncome = null
                    )
                }

                if (overallBudget != null && overallBudget.limitPaise > 0L) {
                    Spacer(Modifier.height(18.dp))
                    val ratio = expense.toFloat() / overallBudget.limitPaise.toFloat()
                    val remaining = overallBudget.limitPaise - expense
                    val barColor = when {
                        expense > overallBudget.limitPaise -> RupayTheme.extra.expense
                        ratio * 100f >= overallBudget.alertThresholdPercent -> RupayTheme.extra.warning
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monthly budget",
                            style = MaterialTheme.typography.labelSmall,
                            color = RupayTheme.extra.subtleText
                        )
                        Text(
                            text = if (remaining >= 0) "${CurrencyFormatter.formatInr(remaining)} left"
                            else "${CurrencyFormatter.formatInr(-remaining)} over",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = barColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedProgressBar(progress = ratio, color = barColor, height = 6.dp)
                }
            }
        }

        // Hero Interactive Spending Curve
        item {
            SurfaceGroup(
                modifier = Modifier.padding(horizontal = 20.dp),
                cornerRadius = 22.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Spending rhythm",
                        actionText = "Insights",
                        onActionClick = onOpenInsights
                    )
                    Spacer(Modifier.height(8.dp))
                    InteractiveSpendingCurve(
                        points = summary?.dailySeries ?: emptyList(),
                        monthLabel = monthShortName,
                        dailyBudgetPacePaise = dailyPacePaise,
                        lineColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Horizontal Top Categories Strip
        val topCats = summary?.categoryBreakdown?.take(6).orEmpty()
        if (topCats.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Where it went",
                        actionText = "See all",
                        onActionClick = onOpenInsights,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        topCats.forEach { slice ->
                            val cat = state.categoryMap[slice.categoryId]
                            val color = cat?.let { Color(it.colorHex) } ?: RupayTheme.extra.subtleText
                            Column(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .clickable(onClick = onOpenInsights)
                                    .padding(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(color.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIcons.forCategory(cat),
                                        contentDescription = null,
                                        tint = color,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = (cat?.name ?: "Uncategorized").substringBefore(" &"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RupayTheme.extra.subtleText,
                                    maxLines = 1
                                )
                                Text(
                                    text = CurrencyFormatter.formatInr(slice.amountPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                                AnimatedProgressBar(progress = slice.percentage, color = color, height = 4.dp)
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions directly inside one clean tonal sheet
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Recent activity",
                    actionText = if (state.transactions.isNotEmpty()) "All entries" else null,
                    onActionClick = onOpenLedger,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                if (state.transactions.isEmpty()) {
                    SurfaceGroup(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateBlock(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No payments recorded yet",
                            subtitle = "New UPI payments appear here automatically, or import past bank SMS from Settings."
                        )
                    }
                } else {
                    SurfaceGroup(modifier = Modifier.padding(horizontal = 20.dp)) {
                        val recent = state.transactions.take(7)
                        recent.forEachIndexed { idx, txn ->
                            TransactionRow(
                                txn = txn,
                                category = state.categoryMap[txn.categoryId],
                                accountName = state.accountMap[txn.accountId]?.name,
                                onClick = { onTransactionClick(txn) }
                            )
                            if (idx < recent.lastIndex) {
                                HorizontalDivider(
                                    color = RupayTheme.extra.hairline,
                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowMetric(
    label: String,
    paise: Long,
    color: Color,
    isIncome: Boolean?
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isIncome != null) {
                Icon(
                    imageVector = if (isIncome) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = RupayTheme.extra.subtleText
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = CurrencyFormatter.formatCompactInr(paise),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun CompactBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource, pressedScale = 0.985f)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.12f))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = RupayTheme.extra.subtleText)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tint)
    }
}
