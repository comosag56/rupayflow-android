package com.rupayflow.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.BudgetEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.RecurringBillEntity
import com.rupayflow.app.data.local.SavingsGoalEntity
import com.rupayflow.app.domain.model.RecurringFrequency
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.domain.parser.TransactionParser
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.EmptyStateCard
import com.rupayflow.app.ui.components.RupayCard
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
    onAddGoal: (name: String, emoji: String, targetPaise: Long, savedPaise: Long) -> Unit,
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
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add item")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Plan", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf("Budgets", "Goals", "Bills")
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size)
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            when (selectedTab) {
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
            onSave = { name, emoji, target, saved ->
                onAddGoal(name, emoji, target, saved)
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (budgets.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "📊",
                    title = "No budgets for ${DateFormatter.formatMonth(YearMonth.parse(monthKey))}",
                    subtitle = "Tap + to set an overall monthly limit or per-category budgets with 80%/100% alerts."
                )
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
                    else -> RupayTheme.extra.income
                }

                RupayCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (cat == null) "🎯 Overall Monthly Budget" else "${cat.iconEmoji} ${cat.name}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            IconButton(onClick = { onDelete(budget) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete budget", tint = RupayTheme.extra.subtleText)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatInr(spent)} / ${CurrencyFormatter.formatInr(budget.limitPaise)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = barColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(6.dp))
                        val remaining = budget.limitPaise - spent
                        Text(
                            text = if (remaining >= 0) "${CurrencyFormatter.formatInr(remaining)} left · Alert at ${budget.alertThresholdPercent}%"
                            else "${CurrencyFormatter.formatInr(-remaining)} over budget",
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (goals.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🎯",
                    title = "No savings goals yet",
                    subtitle = "Tap + to track an emergency fund, gadget, or trip goal."
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val ratio = if (goal.targetPaise > 0L) goal.savedPaise.toFloat() / goal.targetPaise.toFloat() else 0f
                val pct = (ratio * 100).toInt().coerceAtMost(100)
                RupayCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${goal.iconEmoji} ${goal.name}", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { onDelete(goal) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete goal", tint = RupayTheme.extra.subtleText)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.formatInr(goal.savedPaise)} saved of ${CurrencyFormatter.formatInr(goal.targetPaise)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = RupayTheme.extra.subtleText
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = RupayTheme.extra.income,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = RupayTheme.extra.income,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onContribute(goal, 50_000L) }) { Text("+ ₹500") }
                            OutlinedButton(onClick = { onContribute(goal, 100_000L) }) { Text("+ ₹1,000") }
                            OutlinedButton(onClick = { onContribute(goal, 500_000L) }) { Text("+ ₹5,000") }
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bills.isEmpty()) {
            item {
                EmptyStateCard(
                    emoji = "🔁",
                    title = "No recurring bills yet",
                    subtitle = "Tap + to add rent, SIPs, EMIs, or subscriptions. Incoming UPI payments auto-match them."
                )
            }
        } else {
            items(bills, key = { it.id }) { bill ->
                val cat = bill.categoryId?.let { categoryMap[it] }
                RupayCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cat?.iconEmoji ?: "📅"} ${bill.name}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${CurrencyFormatter.formatInr(bill.amountPaise)} · ${bill.frequency.name.lowercase().replaceFirstChar { it.uppercase() }} on day ${bill.dayOfMonth}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = RupayTheme.extra.subtleText
                            )
                            bill.lastPaidTimestamp?.let {
                                Text(
                                    text = "Last paid: ${DateFormatter.formatDayHeader(it)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RupayTheme.extra.income
                                )
                            }
                        }
                        IconButton(onClick = { onMarkPaid(bill) }) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark paid", tint = RupayTheme.extra.income)
                        }
                        IconButton(onClick = { onDelete(bill) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete bill", tint = RupayTheme.extra.subtleText)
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
        title = { Text("Set Budget ($monthKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Scope", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedCatId == null,
                        onClick = { selectedCatId = null },
                        label = { Text("Overall") }
                    )
                    categories.take(8).forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text("${cat.iconEmoji} ${cat.name.substringBefore(" &")}") }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monthly Limit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Alert threshold (%)") },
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
    onSave: (name: String, emoji: String, targetPaise: Long, savedPaise: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🎯") }
    var target by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(2) },
                        label = { Text("Icon") },
                        modifier = Modifier.weight(0.35f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Goal name") },
                        modifier = Modifier.weight(0.65f),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                        singleLine = true
                    )
                }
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
                    label = { Text("Already saved (₹)") },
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
                onClick = { if (t != null && t > 0L) onSave(name, emoji, t, s) },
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
        title = { Text("Add Recurring Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bill name (e.g., Netflix, Rent)") },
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
                        label = { Text("Due day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Auto-match merchant keyword") },
                    placeholder = { Text("e.g., netflix") },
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
                            label = { Text(cat.iconEmoji) }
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
