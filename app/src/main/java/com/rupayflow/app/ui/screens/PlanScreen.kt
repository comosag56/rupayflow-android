package com.rupayflow.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.BudgetEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.RecurringBillEntity
import com.rupayflow.app.data.local.SavingsGoalEntity
import com.rupayflow.app.domain.model.RecurringFrequency
import com.rupayflow.app.domain.parser.TransactionParser
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.AnimatedProgressBar
import com.rupayflow.app.ui.components.CategoryIcons
import com.rupayflow.app.ui.components.EmptyStateBlock
import com.rupayflow.app.ui.components.SurfaceGroup
import com.rupayflow.app.ui.theme.RupayMotion
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    state: MainUiState,
    onSaveBudget: (categoryId: Long?, monthKey: String, limitPaise: Long, threshold: Int) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onAddGoal: (name: String, targetPaise: Long, savedPaise: Long) -> Unit,
    onContributeGoal: (SavingsGoalEntity, addPaise: Long) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onAddBill: (name: String, amountPaise: Long, categoryId: Long?, dayOfMonth: Int, freq: RecurringFrequency, merchantPattern: String) -> Unit,
    onMarkBillPaid: (RecurringBillEntity) -> Unit,
    onDeleteBill: (RecurringBillEntity) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showBillDialog by remember { mutableStateOf(false) }

    val monthKey = state.selectedMonth.toString()
    val monthBudgets = state.budgets.filter { it.monthKey == monthKey }
    val monthExpensesByCat = state.summary?.categoryBreakdown?.associate { it.categoryId to it.amountPaise }.orEmpty()
    val monthTotalExpense = state.summary?.totalExpensePaise ?: 0L

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showBudgetDialog = true
                        1 -> showGoalDialog = true
                        else -> showBillDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Plan", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf("Budgets", "Goals", "Bills")
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(220, easing = RupayMotion.EaseOutExpo)) +
                        slideInHorizontally(tween(240, easing = RupayMotion.EaseOutExpo)) {
                            if (forward) it / 8 else -it / 8
                        }) togetherWith
                        (fadeOut(tween(130)) +
                            slideOutHorizontally(tween(150)) {
                                if (forward) -it / 10 else it / 10
                            })
                },
                label = "plan_tabs"
            ) { tab ->
                when (tab) {
                    0 -> BudgetsTab(
                        monthKey = monthKey,
                        budgets = monthBudgets,
                        categoryMap = state.categoryMap,
                        monthTotalExpense = monthTotalExpense,
                        monthExpensesByCat = monthExpensesByCat,
                        onDelete = onDeleteBudget
                    )
                    1 -> GoalsTab(
                        goals = state.savingsGoals,
                        onContribute = onContributeGoal,
                        onDelete = onDeleteGoal
                    )
                    else -> BillsTab(
                        bills = state.recurringBills,
                        categoryMap = state.categoryMap,
                        onMarkPaid = onMarkBillPaid,
                        onDelete = onDeleteBill
                    )
                }
            }
        }
    }

    if (showBudgetDialog) {
        AddBudgetDialog(
            monthKey = monthKey,
            categories = state.categories,
            onDismiss = { showBudgetDialog = false },
            onSave = { catId, limit, threshold ->
                onSaveBudget(catId, monthKey, limit, threshold)
                showBudgetDialog = false
            }
        )
    }

    if (showGoalDialog) {
        AddGoalDialog(
            onDismiss = { showGoalDialog = false },
            onSave = { name, target, saved ->
                onAddGoal(name, target, saved)
                showGoalDialog = false
            }
        )
    }

    if (showBillDialog) {
        AddBillDialog(
            categories = state.categories,
            onDismiss = { showBillDialog = false },
            onSave = { name, amount, catId, day, freq, pattern ->
                onAddBill(name, amount, catId, day, freq, pattern)
                showBillDialog = false
            }
        )
    }
}

@Composable
private fun BudgetsTab(
    monthKey: String,
    budgets: List<BudgetEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    monthTotalExpense: Long,
    monthExpensesByCat: Map<Long?, Long>,
    onDelete: (BudgetEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (budgets.isEmpty()) {
            item {
                SurfaceGroup {
                    EmptyStateBlock(
                        icon = Icons.Rounded.PieChartOutline,
                        title = "No budgets for ${DateFormatter.formatMonth(YearMonth.parse(monthKey))}",
                        subtitle = "Tap + to set a monthly limit or category cap with alerts."
                    )
                }
            }
        } else {
            items(budgets, key = { it.id }) { budget ->
                val cat = budget.categoryId?.let { categoryMap[it] }
                val spent = if (budget.categoryId == null) monthTotalExpense else (monthExpensesByCat[budget.categoryId] ?: 0L)
                val ratio = if (budget.limitPaise > 0L) spent.toFloat() / budget.limitPaise.toFloat() else 0f
                val pct = (ratio * 100).toInt()
                val barColor = when {
                    pct >= 100 -> RupayTheme.extra.expense
                    pct >= budget.alertThresholdPercent -> RupayTheme.extra.warning
                    else -> MaterialTheme.colorScheme.primary
                }

                SurfaceGroup {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(barColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (cat == null) Icons.Rounded.PieChartOutline else CategoryIcons.forCategory(cat),
                                        contentDescription = null,
                                        tint = barColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = cat?.name ?: "Monthly total",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            IconButton(onClick = { onDelete(budget) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = RupayTheme.extra.tertiaryText)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatInr(spent)} of ${CurrencyFormatter.formatInr(budget.limitPaise)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = barColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AnimatedProgressBar(progress = ratio, color = barColor, height = 7.dp)
                        Spacer(Modifier.height(6.dp))
                        val remaining = budget.limitPaise - spent
                        Text(
                            text = if (remaining >= 0) "${CurrencyFormatter.formatInr(remaining)} left · alerts at ${budget.alertThresholdPercent}%"
                            else "${CurrencyFormatter.formatInr(-remaining)} over limit",
                            style = MaterialTheme.typography.labelSmall,
                            color = RupayTheme.extra.subtleText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsTab(
    goals: List<SavingsGoalEntity>,
    onContribute: (SavingsGoalEntity, Long) -> Unit,
    onDelete: (SavingsGoalEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (goals.isEmpty()) {
            item {
                SurfaceGroup {
                    EmptyStateBlock(
                        icon = Icons.Rounded.Flag,
                        title = "No savings goals yet",
                        subtitle = "Tap + to track an emergency fund, trip, or big purchase."
                    )
                }
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val ratio = if (goal.targetPaise > 0L) goal.savedPaise.toFloat() / goal.targetPaise.toFloat() else 0f
                val pct = (ratio * 100).toInt().coerceAtMost(100)
                val accent = Color(goal.colorHex)
                SurfaceGroup {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { onDelete(goal) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = RupayTheme.extra.tertiaryText)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatInr(goal.savedPaise)} of ${CurrencyFormatter.formatInr(goal.targetPaise)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = RupayTheme.extra.subtleText
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AnimatedProgressBar(progress = ratio, color = accent, height = 7.dp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onContribute(goal, 50_000L) }, shape = RoundedCornerShape(10.dp)) { Text("+ ₹500") }
                            OutlinedButton(onClick = { onContribute(goal, 100_000L) }, shape = RoundedCornerShape(10.dp)) { Text("+ ₹1,000") }
                            OutlinedButton(onClick = { onContribute(goal, 500_000L) }, shape = RoundedCornerShape(10.dp)) { Text("+ ₹5,000") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillsTab(
    bills: List<RecurringBillEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    onMarkPaid: (RecurringBillEntity) -> Unit,
    onDelete: (RecurringBillEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bills.isEmpty()) {
            item {
                SurfaceGroup {
                    EmptyStateBlock(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No recurring bills yet",
                        subtitle = "Add rent, SIPs, EMIs, or subscriptions so matching payments track automatically."
                    )
                }
            }
        } else {
            items(bills, key = { it.id }) { bill ->
                val cat = bill.categoryId?.let { categoryMap[it] }
                val accent = cat?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
                SurfaceGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIcons.forCategory(cat),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${CurrencyFormatter.formatInr(bill.amountPaise)} · ${bill.frequency.name.lowercase().replaceFirstChar { it.uppercase() }} on day ${bill.dayOfMonth}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = RupayTheme.extra.subtleText
                            )
                            bill.lastPaidTimestamp?.let {
                                Text(
                                    text = "Last paid ${DateFormatter.formatDayHeader(it)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RupayTheme.extra.income
                                )
                            }
                        }
                        IconButton(onClick = { onMarkPaid(bill) }) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark paid", tint = RupayTheme.extra.income)
                        }
                        IconButton(onClick = { onDelete(bill) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = RupayTheme.extra.tertiaryText)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBudgetDialog(
    monthKey: String,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long?, limitPaise: Long, threshold: Int) -> Unit
) {
    var selectedCatId by remember { mutableStateOf<Long?>(null) }
    var amountText by remember { mutableStateOf("") }
    var thresholdText by remember { mutableStateOf("80") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set budget ($monthKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Applies to", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedCatId == null,
                        onClick = { selectedCatId = null },
                        label = { Text("Monthly total") }
                    )
                    categories.take(8).forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.name.substringBefore(" &")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Limit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Alert at (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val limit = TransactionParser.parseRupeesToPaise(amountText)
            Button(
                onClick = {
                    if (limit != null && limit > 0L) {
                        onSave(selectedCatId, limit, thresholdText.toIntOrNull()?.coerceIn(10, 100) ?: 80)
                    }
                },
                enabled = limit != null && limit > 0L
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddGoalDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, targetPaise: Long, savedPaise: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New savings goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal name") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Target (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = saved,
                    onValueChange = { saved = it },
                    label = { Text("Saved so far (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val t = TransactionParser.parseRupeesToPaise(target)
            val s = TransactionParser.parseRupeesToPaise(saved) ?: 0L
            Button(
                onClick = { if (t != null && t > 0L) onSave(name, t, s) },
                enabled = name.isNotBlank() && t != null && t > 0L
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBillDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (name: String, amountPaise: Long, categoryId: Long?, dayOfMonth: Int, freq: RecurringFrequency, pattern: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("1") }
    var pattern by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf(categories.firstOrNull { it.name == "Subscriptions" }?.id) }
    var frequency by remember { mutableStateOf(RecurringFrequency.MONTHLY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add recurring bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it },
                        label = { Text("Day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.55f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Merchant keyword (optional)") },
                    placeholder = { Text("netflix") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecurringFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(6).forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.name.substringBefore(" &")) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            val amt = TransactionParser.parseRupeesToPaise(amount)
            Button(
                onClick = {
                    if (amt != null && amt > 0L) {
                        onSave(name, amt, selectedCatId, day.toIntOrNull() ?: 1, frequency, pattern)
                    }
                },
                enabled = name.isNotBlank() && amt != null && amt > 0L
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
