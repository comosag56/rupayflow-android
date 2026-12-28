package com.rupayflow.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCategorizeSheet(
    queue: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    onSave: (txnId: Long, categoryId: Long, note: String, saveRule: Boolean, autoSave: Boolean) -> Unit,
    onTransfer: (txnId: Long) -> Unit,
    onIgnore: (txnId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val current = queue.firstOrNull()
    if (current == null) {
        onDismiss()
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCatId by remember(current.id) { mutableStateOf(current.categoryId ?: categories.firstOrNull()?.id) }
    var note by remember(current.id) { mutableStateOf(current.note) }
    var saveRule by remember(current.id) { mutableStateOf(false) }
    var autoSaveRule by remember(current.id) { mutableStateOf(false) }

    val accent = if (current.type == TransactionType.CREDIT) RupayTheme.extra.income else RupayTheme.extra.expense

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
                Text("Categorize payment", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${queue.size} left",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(current.merchant, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = DateFormatter.formatFull(current.timestamp),
                        style = MaterialTheme.typography.bodySmall,
                        color = RupayTheme.extra.subtleText
                    )
                }
                Text(
                    text = CurrencyFormatter.formatInr(current.amountPaise),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }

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

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = saveRule, onCheckedChange = {
                    saveRule = it
                    if (!it) autoSaveRule = false
                })
                Text("Remember category for ${current.merchant.take(24)}", style = MaterialTheme.typography.bodySmall)
            }
            if (saveRule) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autoSaveRule, onCheckedChange = { autoSaveRule = it })
                    Text("Auto-tag silently next time", style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onTransfer(current.id) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Transfer")
                }
                Button(
                    onClick = {
                        selectedCatId?.let { catId ->
                            onSave(current.id, catId, note.trim(), saveRule, autoSaveRule)
                        }
                    },
                    enabled = selectedCatId != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.5f)
                ) {
                    Text("Save")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onIgnore(current.id) }) {
                    Text("Hide", color = RupayTheme.extra.subtleText)
                }
                TextButton(onClick = onDismiss) {
                    Text("Later", color = RupayTheme.extra.subtleText)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
