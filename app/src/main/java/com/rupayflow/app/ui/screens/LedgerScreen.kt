package com.rupayflow.app.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.AccountEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.domain.parser.TransactionParser
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.EmptyStateBlock
import com.rupayflow.app.ui.components.SurfaceGroup
import com.rupayflow.app.ui.components.TransactionRow
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import java.util.Locale

private enum class LedgerFilter(val label: String) {
    ALL("All"),
    DEBIT("Spent"),
    CREDIT("Income"),
    TRANSFER("Transfers"),
    UNCATEGORIZED("Unsorted"),
    IGNORED("Hidden")
}

@Composable
fun LedgerScreen(
    state: MainUiState,
    onAddManual: (amountPaise: Long, type: TransactionType, merchant: String, categoryId: Long?, accountId: Long?, note: String, tags: String) -> Unit,
    onUpdateTransaction: (TransactionEntity, saveRule: Boolean, autoSave: Boolean) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LedgerFilter.ALL) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTxn by remember { mutableStateOf<TransactionEntity?>(null) }

    val filtered = remember(state.transactions, query, activeFilter, state.categories) {
        val q = query.trim().lowercase()
        state.transactions.filter { txn ->
            val filterOk = when (activeFilter) {
                LedgerFilter.ALL -> !txn.isIgnored
                LedgerFilter.DEBIT -> !txn.isIgnored && txn.type == TransactionType.DEBIT
                LedgerFilter.CREDIT -> !txn.isIgnored && txn.type == TransactionType.CREDIT
                LedgerFilter.TRANSFER -> !txn.isIgnored && txn.type == TransactionType.SELF_TRANSFER
                LedgerFilter.UNCATEGORIZED -> !txn.isIgnored && !txn.isCategorized
                LedgerFilter.IGNORED -> txn.isIgnored
            }
            if (!filterOk) return@filter false
            if (q.isEmpty()) return@filter true
            val catName = state.categoryMap[txn.categoryId]?.name.orEmpty()
            txn.merchant.lowercase().contains(q) ||
                txn.note.lowercase().contains(q) ||
                txn.tags.lowercase().contains(q) ||
                txn.upiId.orEmpty().lowercase().contains(q) ||
                catName.lowercase().contains(q) ||
                (txn.amountPaise / 100L).toString().contains(q)
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { DateFormatter.dayKey(it.timestamp) }
            .entries
            .sortedByDescending { it.key }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add entry")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Ledger", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search merchant, note, tag, or amount…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = RupayTheme.extra.hairline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LedgerFilter.entries) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            shape = RoundedCornerShape(100.dp)
                        )
                    }
                }
            }

            if (grouped.isEmpty()) {
                SurfaceGroup(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    EmptyStateBlock(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Nothing matches",
                        subtitle = "Clear your filter or tap + to add a cash or card payment."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .animateContentSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(grouped, key = { it.key.toString() }) { (_, dayTxns) ->
                        val dayNetDebit = dayTxns
                            .filter { !it.isIgnored && it.type == TransactionType.DEBIT }
                            .sumOf { it.amountPaise }
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = DateFormatter.formatDayHeader(dayTxns.first().timestamp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RupayTheme.extra.subtleText,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (dayNetDebit > 0L) {
                                    Text(
                                        text = CurrencyFormatter.formatInr(dayNetDebit),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = RupayTheme.extra.tertiaryText
                                    )
                                }
                            }
                            SurfaceGroup {
                                dayTxns.forEachIndexed { idx, txn ->
                                    TransactionRow(
                                        txn = txn,
                                        category = state.categoryMap[txn.categoryId],
                                        accountName = state.accountMap[txn.accountId]?.name,
                                        onClick = { editingTxn = txn }
                                    )
                                    if (idx < dayTxns.lastIndex) {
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
    }

    if (showAddSheet) {
        TransactionEditorSheet(
            title = "New entry",
            initialTxn = null,
            categories = state.categories,
            accounts = state.accounts,
            onDismiss = { showAddSheet = false },
            onSave = { amount, type, merchant, catId, acctId, note, tags, _, _, _ ->
                onAddManual(amount, type, merchant, catId, acctId, note, tags)
                showAddSheet = false
            },
            onDelete = null
        )
    }

    editingTxn?.let { txn ->
        TransactionEditorSheet(
            title = "Edit entry",
            initialTxn = txn,
            categories = state.categories,
            accounts = state.accounts,
            onDismiss = { editingTxn = null },
            onSave = { amount, type, merchant, catId, acctId, note, tags, isIgnored, saveRule, autoSave ->
                onUpdateTransaction(
                    txn.copy(
                        amountPaise = amount,
                        type = type,
                        merchant = merchant,
                        categoryId = catId,
                        accountId = acctId,
                        note = note,
                        tags = tags,
                        isIgnored = isIgnored,
                        isCategorized = catId != null || type == TransactionType.SELF_TRANSFER || isIgnored
                    ),
                    saveRule,
                    autoSave
                )
                editingTxn = null
            },
            onDelete = {
                onDeleteTransaction(txn)
                editingTxn = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditorSheet(
    title: String,
    initialTxn: TransactionEntity?,
    categories: List<CategoryEntity>,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSave: (
        amountPaise: Long,
        type: TransactionType,
        merchant: String,
        categoryId: Long?,
        accountId: Long?,
        note: String,
        tags: String,
        isIgnored: Boolean,
        saveRule: Boolean,
        autoSave: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember {
        mutableStateOf(
            initialTxn?.let {
                if (it.amountPaise % 100L == 0L) (it.amountPaise / 100L).toString()
                else String.format(Locale.US, "%.2f", it.amountPaise / 100.0)
            }.orEmpty()
        )
    }
    var type by remember { mutableStateOf(initialTxn?.type ?: TransactionType.DEBIT) }
    var merchant by remember { mutableStateOf(initialTxn?.merchant.orEmpty()) }
    var selectedCatId by remember { mutableStateOf(initialTxn?.categoryId) }
    var selectedAcctId by remember { mutableStateOf(initialTxn?.accountId ?: accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf(initialTxn?.note.orEmpty()) }
    var tags by remember { mutableStateOf(initialTxn?.tags.orEmpty()) }
    var isIgnored by remember { mutableStateOf(initialTxn?.isIgnored ?: false) }
    var saveRule by remember { mutableStateOf(false) }
    var autoSaveRule by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = RupayTheme.extra.expense)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    TransactionType.DEBIT to "Spent",
                    TransactionType.CREDIT to "Income",
                    TransactionType.SELF_TRANSFER to "Transfer"
                )
                options.forEachIndexed { idx, (opt, label) ->
                    SegmentedButton(
                        selected = type == opt,
                        onClick = { type = opt },
                        shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) { Text(label) }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Paid to / Received from") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Category", style = MaterialTheme.typography.labelMedium, color = RupayTheme.extra.subtleText)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCatId == cat.id,
                        onClick = { selectedCatId = cat.id },
                        label = { Text(cat.name) },
                        shape = RoundedCornerShape(100.dp)
                    )
                }
            }

            if (accounts.isNotEmpty()) {
                Text("Account", style = MaterialTheme.typography.labelMedium, color = RupayTheme.extra.subtleText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { acct ->
                        FilterChip(
                            selected = selectedAcctId == acct.id,
                            onClick = { selectedAcctId = acct.id },
                            label = { Text(acct.name) },
                            shape = RoundedCornerShape(100.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tags") },
                placeholder = { Text("work, trip, reimbursed") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth()
            )

            if (initialTxn != null) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isIgnored, onCheckedChange = { isIgnored = it })
                        Text("Hide from totals", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = saveRule,
                            onCheckedChange = {
                                saveRule = it
                                if (!it) autoSaveRule = false
                            }
                        )
                        Text("Always suggest this category for merchant", style = MaterialTheme.typography.bodySmall)
                    }
                    if (saveRule) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = autoSaveRule, onCheckedChange = { autoSaveRule = it })
                            Text("Auto-tag silently next time", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Clean human-readable receipt metadata (no raw debug dumps)
                val details = buildList {
                    initialTxn.sourceApp?.takeIf { it.isNotBlank() }?.let { add("Via $it") }
                    initialTxn.utrRef?.takeIf { it.isNotBlank() }?.let { add("Ref $it") }
                    initialTxn.upiId?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (details.isNotEmpty()) {
                    Text(
                        text = details.joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = RupayTheme.extra.tertiaryText
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                val parsedAmount = TransactionParser.parseRupeesToPaise(amountText)
                Button(
                    onClick = {
                        if (parsedAmount != null && parsedAmount > 0L) {
                            onSave(
                                parsedAmount,
                                type,
                                merchant.trim().ifBlank { "Payment" },
                                selectedCatId,
                                selectedAcctId,
                                note.trim(),
                                tags.trim(),
                                isIgnored,
                                saveRule,
                                autoSaveRule
                            )
                        }
                    },
                    enabled = parsedAmount != null && parsedAmount > 0L,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text("Save changes")
                }
            }
        }
    }
}
