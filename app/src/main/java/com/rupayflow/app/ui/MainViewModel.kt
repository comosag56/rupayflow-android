package com.rupayflow.app.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.local.AccountEntity
import com.rupayflow.app.data.local.BudgetEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.MerchantRuleEntity
import com.rupayflow.app.data.local.RecurringBillEntity
import com.rupayflow.app.data.local.SavingsGoalEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.data.preferences.UserPrefsState
import com.rupayflow.app.data.repository.BackfillSummary
import com.rupayflow.app.domain.logic.AnalyticsCalculator
import com.rupayflow.app.domain.logic.AnalyticsTxn
import com.rupayflow.app.domain.logic.InsightsSummary
import com.rupayflow.app.domain.logic.MonthlyCashFlow
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.RecurringFrequency
import com.rupayflow.app.domain.model.ThemeMode
import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.email.EmailCredentialsStore
import com.rupayflow.app.email.EmailProviderPreset
import com.rupayflow.app.email.EmailSyncEngine
import com.rupayflow.app.email.EmailSyncSettings
import com.rupayflow.app.email.ImapClient
import com.rupayflow.app.email.ImapConfig
import com.rupayflow.app.util.PermissionStatus
import com.rupayflow.app.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

data class MainUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val transactions: List<TransactionEntity> = emptyList(),
    val uncategorized: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val merchantRules: List<MerchantRuleEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val recurringBills: List<RecurringBillEntity> = emptyList(),
    val prefs: UserPrefsState = UserPrefsState(),
    val permissions: PermissionStatus = PermissionStatus(false, false, false, false, false, false),
    val emailSettings: EmailSyncSettings = EmailSyncSettings(),
    val summary: InsightsSummary? = null,
    val monthlySeries: List<MonthlyCashFlow> = emptyList(),
    val statusBanner: String? = null,
    val isBusy: Boolean = false
) {
    val categoryMap: Map<Long, CategoryEntity> get() = categories.associateBy { it.id }
    val accountMap: Map<Long, AccountEntity> get() = accounts.associateBy { it.id }

    fun estimatedAccountBalance(account: AccountEntity): Long {
        val delta = transactions
            .filter { !it.isIgnored && it.accountId == account.id }
            .sumOf {
                when (it.type) {
                    TransactionType.CREDIT -> it.amountPaise
                    TransactionType.DEBIT -> -it.amountPaise
                    TransactionType.SELF_TRANSFER -> 0L
                }
            }
        return account.openingBalancePaise + delta
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RupayFlowApp
    private val repo = app.repository

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val permissions = MutableStateFlow(PermissionUtils.getStatus(application))
    private val emailStore = EmailCredentialsStore(application)
    private val emailSettings = MutableStateFlow(emailStore.readSettings())
    private val statusBanner = MutableStateFlow<String?>(null)
    private val isBusy = MutableStateFlow(false)

    private val coreDataFlow = combine(
        repo.transactions,
        repo.categories,
        repo.accounts,
        repo.merchantRules,
        repo.budgets
    ) { txns, cats, accts, rules, budgets ->
        CoreBundle(txns, cats, accts, rules, budgets)
    }

    private val metaDataFlow = combine(
        repo.savingsGoals,
        repo.recurringBills,
        repo.prefs.state,
        selectedMonth,
        permissions
    ) { goals, bills, prefs, month, perms ->
        MetaBundle(goals, bills, prefs, month, perms)
    }

    private val uiFeedbackFlow = combine(statusBanner, isBusy, emailSettings) { banner, busy, email ->
        FeedbackBundle(banner, busy, email)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        metaDataFlow,
        uiFeedbackFlow
    ) { core, meta, feedback ->
        val analyticsTxns = core.txns.map {
            AnalyticsTxn(
                amountPaise = it.amountPaise,
                type = it.type,
                categoryId = it.categoryId,
                merchant = it.merchant,
                timestamp = it.timestamp,
                isIgnored = it.isIgnored
            )
        }
        val (curStart, curEnd) = AnalyticsCalculator.monthBounds(meta.month)
        val (prevStart, prevEnd) = AnalyticsCalculator.monthBounds(meta.month.minusMonths(1))
        val daysElapsed = AnalyticsCalculator.daysElapsedInMonth(meta.month)

        val summary = AnalyticsCalculator.calculateSummary(
            transactions = analyticsTxns,
            periodStartMs = curStart,
            periodEndMs = curEnd,
            prevPeriodStartMs = prevStart,
            prevPeriodEndMs = prevEnd,
            daysElapsed = daysElapsed
        )
        val monthlySeries = AnalyticsCalculator.calculateMonthlySeries(
            transactions = analyticsTxns,
            monthsBack = 6,
            currentMonth = YearMonth.now()
        )
        val uncat = core.txns.filter { !it.isCategorized && !it.isIgnored }

        MainUiState(
            selectedMonth = meta.month,
            transactions = core.txns,
            uncategorized = uncat,
            categories = core.cats,
            accounts = core.accts,
            merchantRules = core.rules,
            budgets = core.budgets,
            savingsGoals = meta.goals,
            recurringBills = meta.bills,
            prefs = meta.prefs,
            permissions = meta.perms,
            emailSettings = feedback.email,
            summary = summary,
            monthlySeries = monthlySeries,
            statusBanner = feedback.banner,
            isBusy = feedback.busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(permissions = PermissionUtils.getStatus(application))
    )

    fun refreshPermissions() {
        permissions.value = PermissionUtils.getStatus(app)
    }

    fun clearStatusBanner() {
        statusBanner.value = null
    }

    fun selectPreviousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun selectNextMonth() {
        val next = selectedMonth.value.plusMonths(1)
        if (!next.isAfter(YearMonth.now())) {
            selectedMonth.value = next
        }
    }

    fun addManualTransaction(
        amountPaise: Long,
        type: TransactionType,
        merchant: String,
        categoryId: Long?,
        accountId: Long?,
        note: String,
        tags: String
    ) = viewModelScope.launch {
        repo.saveTransaction(
            TransactionEntity(
                amountPaise = amountPaise,
                type = type,
                categoryId = categoryId,
                accountId = accountId,
                merchant = merchant.trim().ifBlank { "Manual entry" },
                note = note.trim(),
                tags = tags.trim(),
                timestamp = System.currentTimeMillis(),
                isCategorized = categoryId != null || type == TransactionType.SELF_TRANSFER,
                sourceType = TransactionSource.MANUAL,
                sourceApp = "Cash & Manual"
            )
        )
        statusBanner.value = "Saved"
    }

    fun updateTransaction(entity: TransactionEntity, saveMerchantRule: Boolean = false, autoSaveRule: Boolean = false) =
        viewModelScope.launch {
            repo.updateTransaction(entity)
            if (saveMerchantRule && entity.categoryId != null) {
                val pattern = entity.upiId?.takeIf { it.isNotBlank() } ?: entity.merchant.trim()
                if (pattern.isNotBlank()) {
                    repo.saveMerchantRule(
                        MerchantRuleEntity(
                            merchantPattern = pattern,
                            categoryId = entity.categoryId,
                            autoSave = autoSaveRule,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            statusBanner.value = "Changes saved"
        }

    fun categorizeQuick(txnId: Long, categoryId: Long, note: String, saveRule: Boolean, autoSave: Boolean) =
        viewModelScope.launch {
            repo.categorizeTransaction(txnId, categoryId, note, saveRule, autoSave)
        }

    fun markTransfer(txnId: Long) = viewModelScope.launch {
        repo.markAsTransfer(txnId)
    }

    fun markIgnored(txnId: Long) = viewModelScope.launch {
        repo.markIgnored(txnId)
    }

    fun deleteTransaction(entity: TransactionEntity) = viewModelScope.launch {
        repo.deleteTransaction(entity)
        statusBanner.value = "Deleted"
    }

    fun addCategory(name: String, colorHex: Long, type: CategoryType) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        repo.saveCategory(
            CategoryEntity(
                name = name.trim(),
                iconEmoji = name.trim().take(1).uppercase(),
                colorHex = colorHex,
                type = type,
                isDefault = false,
                sortOrder = 50
            )
        )
        statusBanner.value = "Added $name"
    }

    fun deleteCategory(entity: CategoryEntity) = viewModelScope.launch {
        repo.deleteCategory(entity)
    }

    fun saveAccount(name: String, bankName: String, last4: String?, type: AccountType, openingBalancePaise: Long) =
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            val palette = listOf(0xFF6B8AFF, 0xFF34C38F, 0xFFF26B6B, 0xFFE8AE4C, 0xFF9E7BFF)
            repo.saveAccount(
                AccountEntity(
                    name = name.trim(),
                    bankName = bankName.trim(),
                    last4Digits = last4?.trim()?.takeIf { it.length == 4 },
                    type = type,
                    openingBalancePaise = openingBalancePaise,
                    colorHex = palette[(name.hashCode() and 0x7FFFFFFF) % palette.size]
                )
            )
            statusBanner.value = "Account added"
        }

    fun deleteAccount(account: AccountEntity) = viewModelScope.launch {
        repo.deleteAccount(account)
    }

    fun deleteMerchantRule(rule: MerchantRuleEntity) = viewModelScope.launch {
        repo.deleteMerchantRule(rule)
    }

    fun saveBudget(categoryId: Long?, monthKey: String, limitPaise: Long, alertThreshold: Int = 80) =
        viewModelScope.launch {
            val existing = uiState.value.budgets.firstOrNull {
                it.monthKey == monthKey && it.categoryId == categoryId
            }
            val entity = existing?.copy(limitPaise = limitPaise, alertThresholdPercent = alertThreshold)
                ?: BudgetEntity(
                    categoryId = categoryId,
                    monthKey = monthKey,
                    limitPaise = limitPaise,
                    alertThresholdPercent = alertThreshold
                )
            repo.saveBudget(entity)
            statusBanner.value = "Budget saved"
        }

    fun deleteBudget(budget: BudgetEntity) = viewModelScope.launch {
        repo.deleteBudget(budget)
    }

    fun addGoal(name: String, targetPaise: Long, savedPaise: Long) = viewModelScope.launch {
        if (name.isBlank() || targetPaise <= 0L) return@launch
        repo.saveGoal(
            SavingsGoalEntity(
                name = name.trim(),
                iconEmoji = "",
                targetPaise = targetPaise,
                savedPaise = savedPaise,
                colorHex = 0xFF34C38F
            )
        )
        statusBanner.value = "Goal created"
    }

    fun contributeToGoal(goal: SavingsGoalEntity, addPaise: Long) = viewModelScope.launch {
        repo.contributeToGoal(goal, addPaise)
    }

    fun deleteGoal(goal: SavingsGoalEntity) = viewModelScope.launch {
        repo.deleteGoal(goal)
    }

    fun addBill(name: String, amountPaise: Long, categoryId: Long?, dayOfMonth: Int, frequency: RecurringFrequency, merchantPattern: String) =
        viewModelScope.launch {
            if (name.isBlank() || amountPaise <= 0L) return@launch
            repo.saveBill(
                RecurringBillEntity(
                    name = name.trim(),
                    amountPaise = amountPaise,
                    categoryId = categoryId,
                    dayOfMonth = dayOfMonth.coerceIn(1, 31),
                    frequency = frequency,
                    merchantPattern = merchantPattern.trim()
                )
            )
            statusBanner.value = "Bill added"
        }

    fun markBillPaid(bill: RecurringBillEntity) = viewModelScope.launch {
        repo.markBillPaid(bill)
        statusBanner.value = "${bill.name} marked paid"
    }

    fun deleteBill(bill: RecurringBillEntity) = viewModelScope.launch {
        repo.deleteBill(bill)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repo.prefs.setThemeMode(mode) }
    fun setOverlayEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setOverlayEnabled(enabled) }
    fun setPromptOnCredit(enabled: Boolean) = viewModelScope.launch { repo.prefs.setPromptOnCredit(enabled) }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAppLockEnabled(enabled) }
    fun addSelfUpiId(upiId: String) = viewModelScope.launch {
        repo.prefs.addSelfUpiId(upiId)
        statusBanner.value = "UPI ID added"
    }
    fun removeSelfUpiId(upiId: String) = viewModelScope.launch { repo.prefs.removeSelfUpiId(upiId) }

    fun importPastBankSms(days: Int) = viewModelScope.launch {
        isBusy.value = true
        val summary: BackfillSummary = runCatching {
            repo.backfillSmsHistory(days)
        }.getOrElse {
            isBusy.value = false
            statusBanner.value = "Could not read SMS messages"
            return@launch
        }
        isBusy.value = false
        statusBanner.value = if (summary.imported == 0) {
            "No new payments found in the last $days days"
        } else {
            "Imported ${summary.imported} payment${if (summary.imported == 1) "" else "s"}"
        }
    }

    fun shareCsvExport() = viewModelScope.launch {
        runCatching {
            val file = repo.exportCsvFile()
            shareFile(file, "text/csv", "Export CSV")
        }.onFailure {
            statusBanner.value = "Export failed"
        }
    }

    fun shareBackupJson() = viewModelScope.launch {
        runCatching {
            val file = repo.exportBackupJsonFile()
            shareFile(file, "application/json", "Save backup")
        }.onFailure {
            statusBanner.value = "Backup failed"
        }
    }

    fun restoreBackupJson(rawJson: String) = viewModelScope.launch {
        val result = repo.restoreFromBackupJson(rawJson)
        statusBanner.value = result.fold(
            onSuccess = { count -> "Restored $count transactions" },
            onFailure = { "Backup file couldn't be read" }
        )
    }

    // Optional IMAP Email Sync
    fun connectEmailAccount(
        provider: EmailProviderPreset,
        host: String,
        port: Int,
        email: String,
        appPassword: String
    ) = viewModelScope.launch {
        val cleanHost = host.trim().ifBlank { provider.host }
        val cleanEmail = email.trim()
        val cleanPass = appPassword.trim()
        if (cleanHost.isBlank() || cleanEmail.isBlank() || cleanPass.isBlank()) {
            statusBanner.value = "Fill in host, email, and app password"
            return@launch
        }

        isBusy.value = true
        val senderDomains = com.rupayflow.app.data.parser.RulesLoader.getParser(app).emailSenderFilters()
        val testResult = withContext(Dispatchers.IO) {
            ImapClient().testConnection(
                ImapConfig(cleanHost, port, cleanEmail, cleanPass),
                senderDomains
            )
        }
        isBusy.value = false

        testResult.fold(
            onSuccess = { matchedCount ->
                emailStore.saveConnection(
                    providerId = provider.id,
                    host = cleanHost,
                    port = port,
                    email = cleanEmail,
                    appPassword = cleanPass,
                    enabled = true
                )
                EmailSyncEngine.schedulePeriodic(app)
                emailSettings.value = emailStore.readSettings()
                statusBanner.value = "Connected ($matchedCount bank alert email${if (matchedCount == 1) "" else "s"} in last 7 days)"
            },
            onFailure = { err ->
                statusBanner.value = err.message ?: "Could not connect to IMAP server"
            }
        )
    }

    fun setEmailSyncEnabled(enabled: Boolean) {
        if (enabled && !emailStore.readSettings().hasPassword) {
            statusBanner.value = "Connect an email account first"
            return
        }
        emailStore.setEnabled(enabled)
        if (enabled) EmailSyncEngine.schedulePeriodic(app) else EmailSyncEngine.cancelPeriodic(app)
        emailSettings.value = emailStore.readSettings()
    }

    fun syncEmailNow() = viewModelScope.launch {
        isBusy.value = true
        val result = EmailSyncEngine.runSync(app, isManual = true)
        isBusy.value = false
        emailSettings.value = emailStore.readSettings()
        statusBanner.value = result.fold(
            onSuccess = { it.message },
            onFailure = { it.message ?: "Email sync failed" }
        )
    }

    fun disconnectEmail() {
        EmailSyncEngine.cancelPeriodic(app)
        emailStore.clear()
        emailSettings.value = emailStore.readSettings()
        statusBanner.value = "Email disconnected"
    }

    private fun shareFile(file: java.io.File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(chooser)
    }

    private data class CoreBundle(
        val txns: List<TransactionEntity>,
        val cats: List<CategoryEntity>,
        val accts: List<AccountEntity>,
        val rules: List<MerchantRuleEntity>,
        val budgets: List<BudgetEntity>
    )

    private data class MetaBundle(
        val goals: List<SavingsGoalEntity>,
        val bills: List<RecurringBillEntity>,
        val prefs: UserPrefsState,
        val month: YearMonth,
        val perms: PermissionStatus
    )

    private data class FeedbackBundle(
        val banner: String?,
        val busy: Boolean,
        val email: EmailSyncSettings
    )
}
