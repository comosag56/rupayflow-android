package com.rupayflow.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.AccountEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.MerchantRuleEntity
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.ThemeMode
import com.rupayflow.app.domain.parser.TransactionParser
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.RupayCard
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.PermissionUtils

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: MainUiState,
    onRefreshPermissions: () -> Unit,
    onSimulateUpi: () -> Unit,
    onRunBackfill: (days: Int) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetOverlayEnabled: (Boolean) -> Unit,
    onSetPromptOnCredit: (Boolean) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onAddSelfUpiId: (String) -> Unit,
    onRemoveSelfUpiId: (String) -> Unit,
    onSaveAccount: (name: String, bankName: String, last4: String?, type: AccountType, openingBalancePaise: Long) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onAddCategory: (name: String, emoji: String, colorHex: Long, type: CategoryType) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onDeleteRule: (MerchantRuleEntity) -> Unit,
    onShareCsv: () -> Unit,
    onShareBackup: () -> Unit,
    onRestoreBackup: (String) -> Unit,
    activeParserRulesJson: () -> String,
    hasCustomRules: () -> Boolean,
    onSaveCustomRules: (String) -> Unit,
    onResetRules: () -> Unit
) {
    val context = LocalContext.current

    var showAccountDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showSelfUpiDialog by remember { mutableStateOf(false) }
    var showRulesEditor by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("More", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Setup, accounts, tools & backups",
                    style = MaterialTheme.typography.bodySmall,
                    color = RupayTheme.extra.subtleText
                )
            }
        }

        // 1. Permission Setup Wizard (with Android 13+ Restricted Settings first!)
        item {
            RupayCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Permission Setup Wizard")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(RupayTheme.extra.warning.copy(alpha = 0.12f))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Step 1 (Android 13+ sideloaded APK)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RupayTheme.extra.warning
                                )
                                Text(
                                    text = "Open App Info → tap ⋮ (top right) → Allow restricted settings. Otherwise Android grays out Notification Access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = { context.startActivity(PermissionUtils.appInfoIntent(context)) }
                                ) {
                                    Text("Open App Info")
                                }
                            }
                        }
                    }

                    PermissionRow(
                        title = "SMS Read & Receive",
                        subtitle = "Auto-detect bank UPI debit/credit SMS & backfill",
                        granted = state.permissions.smsReceiveGranted && state.permissions.smsReadGranted,
                        onAction = {
                            smsPermLauncher.launch(
                                arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                            )
                        }
                    )
                    PermissionRow(
                        title = "Notification Access",
                        subtitle = "Listen to GPay, PhonePe, Paytm, BHIM, Amazon Pay, CRED",
                        granted = state.permissions.notificationListenerGranted,
                        onAction = {
                            context.startActivity(PermissionUtils.notificationListenerSettingsIntent())
                        }
                    )
                    PermissionRow(
                        title = "Display Over Other Apps",
                        subtitle = "Required for the floating category popup",
                        granted = state.permissions.overlayGranted,
                        onAction = {
                            context.startActivity(PermissionUtils.overlaySettingsIntent(context))
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionRow(
                            title = "Notifications",
                            subtitle = "Fallback prompt & budget limit alerts",
                            granted = state.permissions.postNotificationsGranted,
                            onAction = {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        )
                    }
                    PermissionRow(
                        title = "Unrestricted Battery",
                        subtitle = "Prevents Android from killing background detection",
                        granted = state.permissions.batteryUnrestricted,
                        onAction = {
                            context.startActivity(PermissionUtils.batteryOptimizationIntent(context))
                        }
                    )
                }
            }
        }

        // 2. Test Simulator & SMS Backfill
        item {
            RupayCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Detection Tools")
                    Button(
                        onClick = onSimulateUpi,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Simulate UPI Payment (Test Popup)")
                    }
                    HorizontalDivider(color = RupayTheme.extra.cardBorder)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Historical SMS Backfill", style = MaterialTheme.typography.titleSmall)
                        if (state.isBusy) {
                            Spacer(Modifier.width(10.dp))
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                    Text(
                        text = "Scan past SMS messages and import UPI payments with duplicate protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RupayTheme.extra.subtleText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRunBackfill(30) }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                            Text("30 Days")
                        }
                        OutlinedButton(onClick = { onRunBackfill(90) }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                            Text("90 Days")
                        }
                        OutlinedButton(onClick = { onRunBackfill(365) }, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                            Text("1 Year")
                        }
                    }
                }
            }
        }

        // 3. Accounts & Wallets
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Accounts & Wallets",
                        actionText = "+ Add",
                        onActionClick = { showAccountDialog = true }
                    )
                    state.accounts.forEach { acct ->
                        val estBal = state.estimatedAccountBalance(acct)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(acct.colorHex))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acct.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${acct.type.name}${acct.last4Digits?.let { " · ••$it" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RupayTheme.extra.subtleText
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatInr(estBal),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold
                            )
                            if (acct.type != AccountType.CASH) {
                                IconButton(onClick = { onDeleteAccount(acct) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete account", modifier = Modifier.size(18.dp), tint = RupayTheme.extra.subtleText)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Self UPI IDs (for Self-Transfer detection)
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Self UPI IDs",
                        actionText = "+ Add",
                        onActionClick = { showSelfUpiDialog = true }
                    )
                    Text(
                        text = "Transfers to your own UPI IDs (or paired debit/credit across accounts within 5 min) auto-tag as Self Transfer so spending isn't inflated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RupayTheme.extra.subtleText
                    )
                    if (state.prefs.selfUpiIds.isEmpty()) {
                        Text(
                            text = "No self UPI IDs configured yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RupayTheme.extra.subtleText
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.prefs.selfUpiIds.forEach { upi ->
                                FilterChip(
                                    selected = true,
                                    onClick = { onRemoveSelfUpiId(upi) },
                                    label = { Text("$upi  ×") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Categories & Merchant Auto-Rules
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Categories (${state.categories.size})",
                        actionText = "+ Add",
                        onActionClick = { showCategoryDialog = true }
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.categories.forEach { cat ->
                            FilterChip(
                                selected = false,
                                onClick = { if (!cat.isDefault) onDeleteCategory(cat) },
                                label = {
                                    Text(if (cat.isDefault) "${cat.iconEmoji} ${cat.name}" else "${cat.iconEmoji} ${cat.name} ×")
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = RupayTheme.extra.cardBorder)
                    Text("Merchant Auto-Rules (${state.merchantRules.size})", style = MaterialTheme.typography.titleSmall)
                    if (state.merchantRules.isEmpty()) {
                        Text(
                            text = "Check \"Remember\" in the popup to create auto-rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RupayTheme.extra.subtleText
                        )
                    } else {
                        state.merchantRules.forEach { rule ->
                            val cat = state.categoryMap[rule.categoryId]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.merchantPattern, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "${cat?.iconEmoji ?: ""} ${cat?.name ?: "Category"} · ${if (rule.autoSave) "Silent auto-tag" else "Pre-select"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RupayTheme.extra.subtleText
                                    )
                                }
                                IconButton(onClick = { onDeleteRule(rule) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", modifier = Modifier.size(18.dp), tint = RupayTheme.extra.subtleText)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Parser Rules, Export, Backup & Preferences
        item {
            RupayCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Preferences & Data")

                    ToggleRow(
                        title = "Floating Popup Overlay",
                        subtitle = "Show floating card after UPI payments",
                        checked = state.prefs.overlayEnabled,
                        onCheckedChange = onSetOverlayEnabled
                    )
                    ToggleRow(
                        title = "Prompt on Credits / Refunds",
                        subtitle = "Pop up when money is received",
                        checked = state.prefs.promptOnCredit,
                        onCheckedChange = onSetPromptOnCredit
                    )
                    ToggleRow(
                        title = "Biometric / PIN App Lock",
                        subtitle = "Require unlock when opening RupayFlow",
                        checked = state.prefs.appLockEnabled,
                        onCheckedChange = onSetAppLockEnabled,
                        leadingIcon = Icons.Rounded.Lock
                    )

                    Text("Theme", style = MaterialTheme.typography.labelMedium, color = RupayTheme.extra.subtleText)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val modes = listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System")
                        modes.forEachIndexed { idx, (mode, label) ->
                            SegmentedButton(
                                selected = state.prefs.themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                            ) { Text(label) }
                        }
                    }

                    HorizontalDivider(color = RupayTheme.extra.cardBorder)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onShareCsv, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV Export")
                        }
                        OutlinedButton(onClick = onShareBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON Backup")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showRestoreDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore JSON")
                        }
                        OutlinedButton(onClick = { showRulesEditor = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasCustomRules()) "Rules *" else "Parser Rules")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAccountDialog) {
        AddAccountDialog(
            onDismiss = { showAccountDialog = false },
            onSave = { name, bank, last4, type, bal ->
                onSaveAccount(name, bank, last4, type, bal)
                showAccountDialog = false
            }
        )
    }

    if (showCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showCategoryDialog = false },
            onSave = { name, emoji, color, type ->
                onAddCategory(name, emoji, color, type)
                showCategoryDialog = false
            }
        )
    }

    if (showSelfUpiDialog) {
        var upiText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSelfUpiDialog = false },
            title = { Text("Add Self UPI ID") },
            text = {
                OutlinedTextField(
                    value = upiText,
                    onValueChange = { upiText = it },
                    placeholder = { Text("yourname@okhdfcbank") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSelfUpiId(upiText)
                        showSelfUpiDialog = false
                    },
                    enabled = upiText.contains("@")
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showSelfUpiDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRestoreDialog) {
        var jsonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Backup JSON") },
            text = {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    placeholder = { Text("Paste rupayflow_backup.json contents…") },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackup(jsonText)
                        showRestoreDialog = false
                    },
                    enabled = jsonText.isNotBlank()
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRulesEditor) {
        var rulesText by remember { mutableStateOf(activeParserRulesJson()) }
        AlertDialog(
            onDismissRequest = { showRulesEditor = false },
            title = { Text("parser_rules.json") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Patch bank regex templates directly without rebuilding the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RupayTheme.extra.subtleText
                    )
                    OutlinedTextField(
                        value = rulesText,
                        onValueChange = { rulesText = it },
                        minLines = 8,
                        maxLines = 14,
                        textStyle = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCustomRules(rulesText)
                    showRulesEditor = false
                }) { Text("Save Override") }
            },
            dismissButton = {
                Row {
                    if (hasCustomRules()) {
                        TextButton(onClick = {
                            onResetRules()
                            showRulesEditor = false
                        }) { Text("Reset") }
                    }
                    TextButton(onClick = { showRulesEditor = false }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onAction)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) RupayTheme.extra.income else RupayTheme.extra.subtleText
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.subtleText)
        }
        Text(
            text = if (granted) "OK" else "Grant",
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) RupayTheme.extra.income else MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.subtleText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddAccountDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, bank: String, last4: String?, type: AccountType, balancePaise: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("0") }
    var type by remember { mutableStateOf(AccountType.BANK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Account / Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account name") }, singleLine = true)
                OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Bank (optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = last4,
                        onValueChange = { last4 = it.filter(Char::isDigit).take(4) },
                        label = { Text("Last 4 digits") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = balance,
                        onValueChange = { balance = it },
                        label = { Text("Opening ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = TransactionParser.parseRupeesToPaise(balance) ?: 0L
                    onSave(name, bank, last4.takeIf { it.length == 4 }, type, bal)
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, colorHex: Long, type: CategoryType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("☕") }
    var type by remember { mutableStateOf(CategoryType.EXPENSE) }
    val palette = listOf(0xFF10B981, 0xFF38BDF8, 0xFFF97316, 0xFFA855F7, 0xFFEC4899, 0xFFEAB308, 0xFF14B8A6)
    var colorHex by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(2) }, label = { Text("Emoji") }, modifier = Modifier.weight(0.35f), singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.weight(0.65f), singleLine = true)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(if (colorHex == hex) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, emoji, colorHex, type) },
                enabled = name.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
