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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupayflow.app.data.local.AccountEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.MerchantRuleEntity
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.ThemeMode
import com.rupayflow.app.domain.parser.TransactionParser
import com.rupayflow.app.email.EmailProviderPreset
import com.rupayflow.app.ui.MainUiState
import com.rupayflow.app.ui.components.SectionHeader
import com.rupayflow.app.ui.components.SurfaceGroup
import com.rupayflow.app.ui.theme.RupayTheme
import com.rupayflow.app.util.CurrencyFormatter
import com.rupayflow.app.util.DateFormatter
import com.rupayflow.app.util.PermissionUtils

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    state: MainUiState,
    onRefreshPermissions: () -> Unit,
    onImportPastSms: (days: Int) -> Unit,
    onConnectEmail: (EmailProviderPreset, String, Int, String, String) -> Unit,
    onSetEmailEnabled: (Boolean) -> Unit,
    onSyncEmailNow: () -> Unit,
    onDisconnectEmail: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetOverlayEnabled: (Boolean) -> Unit,
    onSetPromptOnCredit: (Boolean) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onAddSelfUpiId: (String) -> Unit,
    onRemoveSelfUpiId: (String) -> Unit,
    onSaveAccount: (name: String, bankName: String, last4: String?, type: AccountType, openingBalancePaise: Long) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onAddCategory: (name: String, colorHex: Long, type: CategoryType) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onDeleteRule: (MerchantRuleEntity) -> Unit,
    onShareCsv: () -> Unit,
    onShareBackup: () -> Unit,
    onRestoreBackup: (String) -> Unit
) {
    val context = LocalContext.current

    var showAccountDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showSelfUpiDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showEmailDialog by remember { mutableStateOf(false) }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshPermissions() }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
        }

        // 1. Setup & Permissions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Setup")
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.permissions.notificationListenerGranted) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RupayTheme.extra.warning.copy(alpha = 0.12f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Unlock Notification Access on Android 13+",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RupayTheme.extra.warning
                                )
                                Text(
                                    text = "Open App Info, tap the three-dot menu at the top right, and select Allow restricted settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = { context.startActivity(PermissionUtils.appInfoIntent(context)) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Open App Info")
                                }
                            }
                        }

                        PermissionRow(
                            title = "Bank SMS access",
                            subtitle = "Detect payments from bank alerts",
                            granted = state.permissions.smsReceiveGranted && state.permissions.smsReadGranted,
                            onAction = {
                                smsPermLauncher.launch(
                                    arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                                )
                            }
                        )
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        PermissionRow(
                            title = "Notification access",
                            subtitle = "Read GPay, PhonePe, Paytm, BHIM & bank alerts",
                            granted = state.permissions.notificationListenerGranted,
                            onAction = {
                                context.startActivity(PermissionUtils.notificationListenerSettingsIntent())
                            }
                        )
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        PermissionRow(
                            title = "Display over other apps",
                            subtitle = "Show the quick category popup after payment",
                            granted = state.permissions.overlayGranted,
                            onAction = {
                                context.startActivity(PermissionUtils.overlaySettingsIntent(context))
                            }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            HorizontalDivider(color = RupayTheme.extra.hairline)
                            PermissionRow(
                                title = "Notifications",
                                subtitle = "Reminders and budget limit alerts",
                                granted = state.permissions.postNotificationsGranted,
                                onAction = {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                        }
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        PermissionRow(
                            title = "Unrestricted battery",
                            subtitle = "Keep background detection reliable",
                            granted = state.permissions.batteryUnrestricted,
                            onAction = {
                                context.startActivity(PermissionUtils.batteryOptimizationIntent(context))
                            }
                        )
                    }
                }
            }
        }

        // 2. Optional Email Alerts Engine (IMAP + App Password)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Email alerts (optional)")
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val es = state.emailSettings
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Email,
                                contentDescription = null,
                                tint = if (es.hasPassword && es.enabled) RupayTheme.extra.income else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (es.hasPassword) es.email else "Catch alerts even without SMS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (es.hasPassword) {
                                        val providerLabel = EmailProviderPreset.fromId(es.providerId).label
                                        val status = when {
                                            es.lastSyncSummary.isNotBlank() -> es.lastSyncSummary
                                            es.lastSyncMs > 0L -> "Last checked ${DateFormatter.formatFull(es.lastSyncMs)}"
                                            else -> "Ready to sync"
                                        }
                                        "$providerLabel · $status"
                                    } else {
                                        "Reads bank alert emails directly over TLS using an app password. Leave off to stay offline."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RupayTheme.extra.subtleText
                                )
                            }
                        }

                        if (!es.hasPassword) {
                            Button(
                                onClick = { showEmailDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Connect email")
                            }
                        } else {
                            ToggleRow(
                                title = "Background sync",
                                subtitle = "Check for new bank alerts every 15 minutes",
                                checked = es.enabled,
                                onCheckedChange = onSetEmailEnabled
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onSyncEmailNow,
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (state.isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync now")
                                }
                                OutlinedButton(
                                    onClick = onDisconnectEmail,
                                    enabled = !state.isBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Disconnect", color = RupayTheme.extra.expense)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Accounts & Own UPI IDs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Accounts & wallets",
                    actionText = "Add",
                    onActionClick = { showAccountDialog = true }
                )
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.accounts.forEachIndexed { idx, acct ->
                            val estBal = state.estimatedAccountBalance(acct)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(acct.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = Color(acct.colorHex),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acct.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = acct.last4Digits?.let { "Ending in $it" } ?: acct.type.name.lowercase().replaceFirstChar { c -> c.uppercase() },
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
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp), tint = RupayTheme.extra.tertiaryText)
                                    }
                                }
                            }
                            if (idx < state.accounts.lastIndex) {
                                HorizontalDivider(color = RupayTheme.extra.hairline)
                            }
                        }
                    }
                }
            }
        }

        // 3. Your own UPI IDs (self-transfers)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Your UPI IDs",
                    actionText = "Add",
                    onActionClick = { showSelfUpiDialog = true }
                )
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Transfers to your own UPI IDs won't count as spending.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RupayTheme.extra.subtleText
                        )
                        if (state.prefs.selfUpiIds.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.prefs.selfUpiIds.forEach { upi ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { onRemoveSelfUpiId(upi) },
                                        label = { Text("$upi  ×") },
                                        shape = RoundedCornerShape(100.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Categories & Auto-tag rules
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Categories",
                    actionText = "Add",
                    onActionClick = { showCategoryDialog = true }
                )
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.categories.forEach { cat ->
                                FilterChip(
                                    selected = false,
                                    onClick = { if (!cat.isDefault) onDeleteCategory(cat) },
                                    label = { Text(if (cat.isDefault) cat.name else "${cat.name}  ×") },
                                    shape = RoundedCornerShape(100.dp)
                                )
                            }
                        }
                        if (state.merchantRules.isNotEmpty()) {
                            HorizontalDivider(color = RupayTheme.extra.hairline)
                            Text("Auto-tag rules", style = MaterialTheme.typography.titleSmall)
                            state.merchantRules.forEach { rule ->
                                val cat = state.categoryMap[rule.categoryId]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.merchantPattern, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "${cat?.name ?: "Category"} · ${if (rule.autoSave) "Auto-save" else "Suggested"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RupayTheme.extra.subtleText
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRule(rule) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp), tint = RupayTheme.extra.tertiaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Preferences
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Preferences")
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToggleRow(
                            title = "Floating popup",
                            subtitle = "Ask for category right after a payment",
                            checked = state.prefs.overlayEnabled,
                            onCheckedChange = onSetOverlayEnabled
                        )
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        ToggleRow(
                            title = "Prompt on money received",
                            subtitle = "Also show popup for credits and refunds",
                            checked = state.prefs.promptOnCredit,
                            onCheckedChange = onSetPromptOnCredit
                        )
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        ToggleRow(
                            title = "App lock",
                            subtitle = "Require fingerprint, face, or screen lock",
                            checked = state.prefs.appLockEnabled,
                            onCheckedChange = onSetAppLockEnabled,
                            leadingIcon = Icons.Rounded.Lock
                        )
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        Text("Appearance", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System")
                            modes.forEachIndexed { idx, (mode, label) ->
                                SegmentedButton(
                                    selected = state.prefs.themeMode == mode,
                                    onClick = { onSetTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) { Text(label) }
                            }
                        }
                    }
                }
            }
        }

        // 6. Import & Backup (clean consumer wording)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Import & backup")
                SurfaceGroup(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Import past bank SMS", style = MaterialTheme.typography.titleSmall)
                            if (state.isBusy) {
                                Spacer(Modifier.width(10.dp))
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onImportPastSms(30) }, enabled = !state.isBusy, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Text("30 days")
                            }
                            OutlinedButton(onClick = { onImportPastSms(90) }, enabled = !state.isBusy, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Text("90 days")
                            }
                            OutlinedButton(onClick = { onImportPastSms(365) }, enabled = !state.isBusy, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Text("1 year")
                            }
                        }
                        HorizontalDivider(color = RupayTheme.extra.hairline)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onShareCsv, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(onClick = onShareBackup, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save backup")
                            }
                        }
                        OutlinedButton(onClick = { showRestoreDialog = true }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore from backup")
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
            onSave = { name, color, type ->
                onAddCategory(name, color, type)
                showCategoryDialog = false
            }
        )
    }

    if (showSelfUpiDialog) {
        var upiText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSelfUpiDialog = false },
            title = { Text("Add your UPI ID") },
            text = {
                OutlinedTextField(
                    value = upiText,
                    onValueChange = { upiText = it },
                    placeholder = { Text("name@okhdfcbank") },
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

    if (showEmailDialog) {
        EmailSetupDialog(
            isBusy = state.isBusy,
            onDismiss = { showEmailDialog = false },
            onConnect = { preset, host, port, email, pass ->
                onConnectEmail(preset, host, port, email, pass)
                showEmailDialog = false
            }
        )
    }

    if (showRestoreDialog) {
        var jsonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore backup") },
            text = {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    placeholder = { Text("Paste backup file contents…") },
                    minLines = 5,
                    maxLines = 9,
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
            .clickable(onClick = onAction)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) RupayTheme.extra.income else RupayTheme.extra.tertiaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RupayTheme.extra.subtleText)
        }
        Text(
            text = if (granted) "On" else "Allow",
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
            Icon(leadingIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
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
        title = { Text("Add account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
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
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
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
    onSave: (name: String, colorHex: Long, type: CategoryType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CategoryType.EXPENSE) }
    val palette = listOf(0xFF6B8AFF, 0xFF34C38F, 0xFFE87E4D, 0xFF9E7BFF, 0xFFD96B98, 0xFFE8AE4C, 0xFF3AB5AD)
    var colorHex by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category name") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                onClick = { onSave(name, colorHex, type) },
                enabled = name.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmailSetupDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConnect: (EmailProviderPreset, host: String, port: Int, email: String, appPassword: String) -> Unit
) {
    var preset by remember { mutableStateOf(EmailProviderPreset.GMAIL) }
    var host by remember { mutableStateOf(EmailProviderPreset.GMAIL.host) }
    var portText by remember { mutableStateOf(EmailProviderPreset.GMAIL.port.toString()) }
    var email by remember { mutableStateOf("") }
    var appPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect email (IMAP)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmailProviderPreset.entries.forEach { option ->
                        FilterChip(
                            selected = preset == option,
                            onClick = {
                                preset = option
                                if (option != EmailProviderPreset.CUSTOM) {
                                    host = option.host
                                    portText = option.port.toString()
                                }
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Text(
                    text = preset.appPasswordHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = RupayTheme.extra.subtleText
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
                )
                OutlinedTextField(
                    value = appPassword,
                    onValueChange = { appPassword = it },
                    label = { Text("App password") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp)
                )
                if (preset == EmailProviderPreset.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("IMAP host") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.45f),
                            singleLine = true
                        )
                    }
                }
                Text(
                    text = "Only bank alert senders are queried over TLS. Your password is encrypted in Android Keystore and excluded from backups.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RupayTheme.extra.tertiaryText
                )
            }
        },
        confirmButton = {
            val port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 993
            Button(
                onClick = { onConnect(preset, host, port, email, appPassword) },
                enabled = !isBusy && email.contains("@") && appPassword.isNotBlank() && host.isNotBlank()
            ) { Text("Connect & test") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
