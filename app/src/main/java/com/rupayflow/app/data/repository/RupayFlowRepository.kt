package com.rupayflow.app.data.repository

import android.content.Context
import android.provider.Telephony
import com.rupayflow.app.data.local.AccountEntity
import com.rupayflow.app.data.local.BackupPayload
import com.rupayflow.app.data.local.BudgetEntity
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.MerchantRuleEntity
import com.rupayflow.app.data.local.RecurringBillEntity
import com.rupayflow.app.data.local.RupayFlowDatabase
import com.rupayflow.app.data.local.SavingsGoalEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.data.parser.RulesLoader
import com.rupayflow.app.data.preferences.UserPreferences
import com.rupayflow.app.domain.logic.AnalyticsCalculator
import com.rupayflow.app.domain.logic.DedupCandidate
import com.rupayflow.app.domain.logic.DedupIncoming
import com.rupayflow.app.domain.logic.MerchantRuleMatcher
import com.rupayflow.app.domain.logic.RuleEntry
import com.rupayflow.app.domain.logic.SelfTransferDetector
import com.rupayflow.app.domain.logic.TransactionDeduplicator
import com.rupayflow.app.domain.logic.TransferRecord
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.ParsedTransaction
import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.notifications.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class IngestResult(
    val transaction: TransactionEntity,
    val wasDuplicate: Boolean,
    val shouldPromptUser: Boolean,
    val suggestedCategoryId: Long?,
    val budgetAlertMessage: String? = null
)

data class BackfillSummary(
    val scanned: Int,
    val imported: Int,
    val duplicatesSkipped: Int
)

class RupayFlowRepository(
    private val context: Context,
    private val db: RupayFlowDatabase,
    val prefs: UserPreferences
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    // Reactive streams
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val uncategorized: Flow<List<TransactionEntity>> = db.transactionDao().observeUncategorized()
    val uncategorizedCount: Flow<Int> = db.transactionDao().observeUncategorizedCount()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val accounts: Flow<List<AccountEntity>> = db.accountDao().observeAll()
    val merchantRules: Flow<List<MerchantRuleEntity>> = db.merchantRuleDao().observeAll()
    val budgets: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = db.savingsGoalDao().observeAll()
    val recurringBills: Flow<List<RecurringBillEntity>> = db.recurringBillDao().observeAll()

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        db.ensureSeedData()
    }

    suspend fun getTransactionById(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        db.transactionDao().getById(id)
    }

    /**
     * Full ingestion pipeline:
     * 1. Deduplicate (exact UTR or cross-source-only fuzzy ±120s)
     * 2. Auto-resolve or auto-create bank AccountEntity from last 4 digits
     * 3. Run SelfTransferDetector (self UPI IDs + paired debit/credit ±5 min across accounts)
     * 4. Match MerchantRuleEntity (auto-categorize if autoSave enabled, else pre-select)
     * 5. Match active RecurringBillEntity
     * 6. Persist to Room before prompting so nothing is ever lost
     * 7. Check budget thresholds for alerts
     */
    suspend fun ingestParsedTransaction(
        parsed: ParsedTransaction,
        suppressPrompt: Boolean = false
    ): IngestResult = withContext(Dispatchers.IO) {
        db.ensureSeedData()
        val windowStart = parsed.timestamp - SelfTransferDetector.PAIR_WINDOW_MS
        val windowEnd = parsed.timestamp + SelfTransferDetector.PAIR_WINDOW_MS
        val nearby = db.transactionDao().getInWindow(windowStart, windowEnd)

        // Exact UTR check even outside ±5 min window (important for backfill)
        val utrMatch = parsed.utrRef?.takeIf { it.isNotBlank() }?.let { db.transactionDao().findByUtr(it) }
        val pool = if (utrMatch != null && nearby.none { it.id == utrMatch.id }) {
            nearby + utrMatch
        } else {
            nearby
        }

        val duplicateCandidate = TransactionDeduplicator.findDuplicate(
            incoming = DedupIncoming(
                amountPaise = parsed.amountPaise,
                type = parsed.type,
                utrRef = parsed.utrRef,
                sourceType = parsed.sourceType,
                timestamp = parsed.timestamp
            ),
            existing = pool.map {
                DedupCandidate(
                    id = it.id,
                    amountPaise = it.amountPaise,
                    type = it.type,
                    utrRef = it.utrRef,
                    sourceType = it.sourceType,
                    timestamp = it.timestamp,
                    merchant = it.merchant,
                    upiId = it.upiId,
                    accountLast4 = it.accountLast4
                )
            }
        )

        if (duplicateCandidate != null) {
            val existing = pool.first { it.id == duplicateCandidate.id }
            val enrichedAccountId = existing.accountId ?: resolveOrCreateAccountId(parsed.accountLast4, parsed.bankName)
            val enriched = existing.copy(
                merchant = TransactionDeduplicator.pickBetterMerchant(existing.merchant, parsed.merchant),
                upiId = existing.upiId ?: parsed.upiId,
                utrRef = existing.utrRef ?: parsed.utrRef,
                accountLast4 = existing.accountLast4 ?: parsed.accountLast4,
                accountId = enrichedAccountId,
                sourceApp = listOfNotNull(existing.sourceApp, parsed.sourceApp)
                    .distinct()
                    .joinToString(" · ")
                    .take(36)
            )
            db.transactionDao().update(enriched)
            return@withContext IngestResult(
                transaction = enriched,
                wasDuplicate = true,
                shouldPromptUser = false,
                suggestedCategoryId = enriched.categoryId
            )
        }

        val accountId = resolveOrCreateAccountId(parsed.accountLast4, parsed.bankName)
        val allAccounts = db.accountDao().getAll()
        val trackedLast4s = allAccounts.mapNotNull { it.last4Digits }.toSet()
        val userPrefs = prefs.current()

        var effectiveType = parsed.type
        val isSelfByIdentity = SelfTransferDetector.isSelfTransferByIdentity(
            upiId = parsed.upiId,
            merchant = parsed.merchant,
            accountLast4 = parsed.accountLast4,
            selfUpiIds = userPrefs.selfUpiIds,
            trackedAccountLast4s = trackedLast4s
        )
        if (isSelfByIdentity) {
            effectiveType = TransactionType.SELF_TRANSFER
        }

        // Merchant auto-rule matching
        val rules = db.merchantRuleDao().getAll().map {
            RuleEntry(it.id, it.merchantPattern, it.categoryId, it.autoSave, it.updatedAt)
        }
        val matchedRule = MerchantRuleMatcher.findBestMatch(parsed.merchant, parsed.upiId, rules)
        val transferCategoryId = db.categoryDao().getAll()
            .firstOrNull { it.name.equals("Transfer", ignoreCase = true) }?.id

        var categoryId: Long? = when {
            effectiveType == TransactionType.SELF_TRANSFER -> transferCategoryId
            matchedRule != null -> matchedRule.categoryId
            else -> null
        }
        var isCategorized = when {
            effectiveType == TransactionType.SELF_TRANSFER -> true
            matchedRule != null && matchedRule.autoSave -> true
            else -> false
        }

        // Match recurring bills silently
        val matchedBill = db.recurringBillDao().getAll().firstOrNull { bill ->
            bill.isActive && bill.merchantPattern.isNotBlank() &&
                parsed.merchant.contains(bill.merchantPattern, ignoreCase = true) &&
                kotlin.math.abs(bill.amountPaise - parsed.amountPaise) <= bill.amountPaise / 10L + 100L
        }
        if (matchedBill != null && categoryId == null) {
            categoryId = matchedBill.categoryId
        }

        val initialEntity = TransactionEntity(
            amountPaise = parsed.amountPaise,
            type = effectiveType,
            categoryId = categoryId,
            accountId = accountId,
            accountLast4 = parsed.accountLast4,
            merchant = parsed.merchant,
            upiId = parsed.upiId,
            utrRef = parsed.utrRef,
            sourceApp = parsed.sourceApp,
            timestamp = parsed.timestamp,
            isCategorized = isCategorized,
            isRecurringMatch = matchedBill != null,
            sourceType = parsed.sourceType,
            rawPreview = parsed.rawPreview
        )
        val insertedId = db.transactionDao().insert(initialEntity)
        var saved = initialEntity.copy(id = insertedId)

        if (matchedBill != null) {
            db.recurringBillDao().update(matchedBill.copy(lastPaidTimestamp = parsed.timestamp))
        }

        // Paired debit/credit self-transfer detection across two different accounts
        if (saved.type != TransactionType.SELF_TRANSFER) {
            val counterpart = SelfTransferDetector.findMatchingCounterpart(
                current = TransferRecord(
                    id = saved.id,
                    amountPaise = saved.amountPaise,
                    type = saved.type,
                    upiId = saved.upiId,
                    merchant = saved.merchant,
                    accountId = saved.accountId,
                    accountLast4 = saved.accountLast4,
                    timestamp = saved.timestamp
                ),
                recentTransactions = nearby.map {
                    TransferRecord(
                        id = it.id,
                        amountPaise = it.amountPaise,
                        type = it.type,
                        upiId = it.upiId,
                        merchant = it.merchant,
                        accountId = it.accountId,
                        accountLast4 = it.accountLast4,
                        timestamp = it.timestamp
                    )
                }
            )
            if (counterpart != null) {
                saved = saved.copy(
                    type = TransactionType.SELF_TRANSFER,
                    categoryId = transferCategoryId,
                    isCategorized = true
                )
                db.transactionDao().update(saved)

                val existingCounterpart = nearby.firstOrNull { it.id == counterpart.id }
                if (existingCounterpart != null) {
                    db.transactionDao().update(
                        existingCounterpart.copy(
                            type = TransactionType.SELF_TRANSFER,
                            categoryId = transferCategoryId,
                            isCategorized = true
                        )
                    )
                }
            }
        }

        val budgetAlert = if (!suppressPrompt && saved.type == TransactionType.DEBIT) {
            checkBudgetAlert(saved)
        } else {
            null
        }

        val shouldPrompt = !suppressPrompt &&
            !saved.isCategorized &&
            saved.type != TransactionType.SELF_TRANSFER &&
            (saved.type == TransactionType.DEBIT || userPrefs.promptOnCredit)

        IngestResult(
            transaction = saved,
            wasDuplicate = false,
            shouldPromptUser = shouldPrompt,
            suggestedCategoryId = categoryId,
            budgetAlertMessage = budgetAlert
        )
    }

    private suspend fun resolveOrCreateAccountId(last4: String?, bankName: String?): Long? {
        if (last4.isNullOrBlank()) return null
        val existing = db.accountDao().findByLast4(last4)
        if (existing != null) return existing.id

        val label = if (!bankName.isNullOrBlank()) "$bankName ••$last4" else "Bank ••$last4"
        val palette = listOf(0xFF10B981, 0xFF38BDF8, 0xFFA855F7, 0xFFF59E0B, 0xFFEC4899, 0xFF14B8A6)
        val color = palette[(last4.hashCode() and 0x7FFFFFFF) % palette.size]
        return db.accountDao().insert(
            AccountEntity(
                name = label,
                last4Digits = last4,
                bankName = bankName.orEmpty(),
                type = AccountType.BANK,
                openingBalancePaise = 0L,
                colorHex = color
            )
        )
    }

    private suspend fun checkBudgetAlert(txn: TransactionEntity): String? {
        val monthKey = YearMonth.from(Instant.ofEpochMilli(txn.timestamp).atZone(ZoneId.systemDefault())).toString()
        val budgets = db.budgetDao().getForMonth(monthKey)
        if (budgets.isEmpty()) return null

        val (startMs, endMs) = AnalyticsCalculator.monthBounds(YearMonth.parse(monthKey))
        val monthTxns = db.transactionDao().getInWindow(startMs, endMs)
            .filter { !it.isIgnored && it.type == TransactionType.DEBIT }

        for (budget in budgets) {
            if (budget.limitPaise <= 0L) continue
            val spent = if (budget.categoryId == null) {
                monthTxns.sumOf { it.amountPaise }
            } else if (budget.categoryId == txn.categoryId) {
                monthTxns.filter { it.categoryId == budget.categoryId }.sumOf { it.amountPaise }
            } else {
                continue
            }

            val pct = ((spent * 100L) / budget.limitPaise).toInt()
            val tier = when {
                pct >= 100 -> 100
                pct >= budget.alertThresholdPercent -> budget.alertThresholdPercent
                else -> continue
            }
            val alertKey = "${monthKey}_${budget.categoryId ?: "all"}_$tier"
            if (prefs.shouldSendBudgetAlert(alertKey)) {
                prefs.markBudgetAlertSent(alertKey)
                val scopeName = if (budget.categoryId == null) {
                    "Overall monthly budget"
                } else {
                    db.categoryDao().getAll().firstOrNull { it.id == budget.categoryId }?.name ?: "Category budget"
                }
                val msg = if (tier >= 100) {
                    "$scopeName exceeded ($pct% used)"
                } else {
                    "$scopeName reached $pct% of limit"
                }
                NotificationHelper.showBudgetAlert(context, msg)
                return msg
            }
        }
        return null
    }

    suspend fun categorizeTransaction(
        txnId: Long,
        categoryId: Long,
        note: String? = null,
        saveRule: Boolean = false,
        autoSaveRule: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val txn = db.transactionDao().getById(txnId) ?: return@withContext
        val updated = txn.copy(
            categoryId = categoryId,
            note = note ?: txn.note,
            isCategorized = true,
            isIgnored = false
        )
        db.transactionDao().update(updated)

        if (saveRule) {
            val pattern = txn.upiId?.takeIf { it.isNotBlank() } ?: txn.merchant.trim()
            if (pattern.isNotBlank() && !pattern.equals("Unknown Merchant", ignoreCase = true)) {
                db.merchantRuleDao().upsert(
                    MerchantRuleEntity(
                        merchantPattern = pattern,
                        categoryId = categoryId,
                        autoSave = autoSaveRule,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        checkBudgetAlert(updated)
    }

    suspend fun markAsTransfer(txnId: Long) = withContext(Dispatchers.IO) {
        val txn = db.transactionDao().getById(txnId) ?: return@withContext
        val transferCatId = db.categoryDao().getAll()
            .firstOrNull { it.name.equals("Transfer", ignoreCase = true) }?.id
        db.transactionDao().update(
            txn.copy(
                type = TransactionType.SELF_TRANSFER,
                categoryId = transferCatId,
                isCategorized = true,
                isIgnored = false
            )
        )
    }

    suspend fun markIgnored(txnId: Long) = withContext(Dispatchers.IO) {
        val txn = db.transactionDao().getById(txnId) ?: return@withContext
        db.transactionDao().update(txn.copy(isIgnored = true, isCategorized = true))
    }

    suspend fun saveTransaction(entity: TransactionEntity): Long = withContext(Dispatchers.IO) {
        db.transactionDao().insert(entity)
    }

    suspend fun updateTransaction(entity: TransactionEntity) = withContext(Dispatchers.IO) {
        db.transactionDao().update(entity)
    }

    suspend fun deleteTransaction(entity: TransactionEntity) = withContext(Dispatchers.IO) {
        db.transactionDao().delete(entity)
    }

    suspend fun saveCategory(entity: CategoryEntity) = withContext(Dispatchers.IO) {
        db.categoryDao().insert(entity)
    }

    suspend fun deleteCategory(entity: CategoryEntity) = withContext(Dispatchers.IO) {
        db.categoryDao().delete(entity)
    }

    suspend fun saveAccount(entity: AccountEntity) = withContext(Dispatchers.IO) {
        db.accountDao().insert(entity)
    }

    suspend fun deleteAccount(entity: AccountEntity) = withContext(Dispatchers.IO) {
        db.accountDao().delete(entity)
    }

    suspend fun saveMerchantRule(entity: MerchantRuleEntity) = withContext(Dispatchers.IO) {
        db.merchantRuleDao().upsert(entity)
    }

    suspend fun deleteMerchantRule(entity: MerchantRuleEntity) = withContext(Dispatchers.IO) {
        db.merchantRuleDao().delete(entity)
    }

    suspend fun saveBudget(entity: BudgetEntity) = withContext(Dispatchers.IO) {
        db.budgetDao().insert(entity)
    }

    suspend fun deleteBudget(entity: BudgetEntity) = withContext(Dispatchers.IO) {
        db.budgetDao().delete(entity)
    }

    suspend fun saveGoal(entity: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        db.savingsGoalDao().insert(entity)
    }

    suspend fun contributeToGoal(goal: SavingsGoalEntity, addPaise: Long) = withContext(Dispatchers.IO) {
        db.savingsGoalDao().update(goal.copy(savedPaise = (goal.savedPaise + addPaise).coerceAtLeast(0L)))
    }

    suspend fun deleteGoal(entity: SavingsGoalEntity) = withContext(Dispatchers.IO) {
        db.savingsGoalDao().delete(entity)
    }

    suspend fun saveBill(entity: RecurringBillEntity) = withContext(Dispatchers.IO) {
        db.recurringBillDao().insert(entity)
    }

    suspend fun markBillPaid(bill: RecurringBillEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.recurringBillDao().update(bill.copy(lastPaidTimestamp = now))
        db.transactionDao().insert(
            TransactionEntity(
                amountPaise = bill.amountPaise,
                type = TransactionType.DEBIT,
                categoryId = bill.categoryId,
                merchant = bill.name,
                note = "Recurring bill",
                timestamp = now,
                isCategorized = bill.categoryId != null,
                isRecurringMatch = true,
                sourceType = TransactionSource.MANUAL,
                sourceApp = "Bills"
            )
        )
    }

    suspend fun deleteBill(entity: RecurringBillEntity) = withContext(Dispatchers.IO) {
        db.recurringBillDao().delete(entity)
    }

    /**
     * Scans past SMS inbox messages for the last [days] days and imports UPI/bank transactions
     * using the data-driven parser rules + deduplicator.
     */
    suspend fun backfillSmsHistory(days: Int): BackfillSummary = withContext(Dispatchers.IO) {
        val parser = RulesLoader.getParser(context)
        val sinceMs = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
        var scanned = 0
        var imported = 0
        var skipped = 0

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(sinceMs.toString())

        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${Telephony.Sms.DATE} ASC"
        )

        cursor?.use { c ->
            val addrIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)

            while (c.moveToNext()) {
                scanned++
                val sender = if (addrIdx >= 0) c.getString(addrIdx).orEmpty() else ""
                val body = if (bodyIdx >= 0) c.getString(bodyIdx).orEmpty() else ""
                val dateMs = if (dateIdx >= 0) c.getLong(dateIdx) else System.currentTimeMillis()

                val parsed = parser.parseSms(
                    sender = sender,
                    body = body,
                    timestamp = dateMs,
                    sourceType = TransactionSource.IMPORT
                ) ?: continue

                val result = ingestParsedTransaction(parsed, suppressPrompt = true)
                if (result.wasDuplicate) skipped++ else imported++
            }
        }

        BackfillSummary(scanned = scanned, imported = imported, duplicatesSkipped = skipped)
    }

    suspend fun exportCsvFile(): File = withContext(Dispatchers.IO) {
        val categories = db.categoryDao().getAll().associateBy { it.id }
        val accounts = db.accountDao().getAll().associateBy { it.id }
        val txns = db.transactionDao().getAll()

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "rupayflow_transactions.csv")

        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount (INR),Merchant,Category,Account,UPI ID,UTR Ref,Source,Note,Tags,Ignored")
        for (t in txns) {
            val catName = categories[t.categoryId]?.name ?: "Uncategorized"
            val acctName = accounts[t.accountId]?.name ?: t.accountLast4.orEmpty()
            val amount = String.format(java.util.Locale.US, "%.2f", t.amountPaise / 100.0)
            val dateStr = Instant.ofEpochMilli(t.timestamp).atZone(ZoneId.systemDefault()).toLocalDateTime().toString()
            sb.appendLine(
                listOf(
                    dateStr,
                    t.type.name,
                    amount,
                    csvEscape(t.merchant),
                    csvEscape(catName),
                    csvEscape(acctName),
                    csvEscape(t.upiId.orEmpty()),
                    csvEscape(t.utrRef.orEmpty()),
                    t.sourceType.name,
                    csvEscape(t.note),
                    csvEscape(t.tags),
                    t.isIgnored.toString()
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString())
        file
    }

    suspend fun exportBackupJsonFile(): File = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            transactions = db.transactionDao().getAll(),
            categories = db.categoryDao().getAll(),
            accounts = db.accountDao().getAll(),
            merchantRules = db.merchantRuleDao().getAll(),
            budgets = db.budgetDao().getAll(),
            savingsGoals = db.savingsGoalDao().getAll(),
            recurringBills = db.recurringBillDao().getAll(),
            selfUpiIds = prefs.current().selfUpiIds.toList()
        )
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "rupayflow_backup.json")
        file.writeText(json.encodeToString(payload))
        file
    }

    suspend fun restoreFromBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<BackupPayload>(rawJson)
            db.transactionDao().clearAll()
            db.categoryDao().clearAll()
            db.accountDao().clearAll()
            db.merchantRuleDao().clearAll()
            db.budgetDao().clearAll()
            db.savingsGoalDao().clearAll()
            db.recurringBillDao().clearAll()

            if (payload.categories.isNotEmpty()) db.categoryDao().insertAll(payload.categories)
            if (payload.accounts.isNotEmpty()) db.accountDao().insertAll(payload.accounts)
            if (payload.merchantRules.isNotEmpty()) db.merchantRuleDao().insertAll(payload.merchantRules)
            if (payload.budgets.isNotEmpty()) db.budgetDao().insertAll(payload.budgets)
            if (payload.savingsGoals.isNotEmpty()) db.savingsGoalDao().insertAll(payload.savingsGoals)
            if (payload.recurringBills.isNotEmpty()) db.recurringBillDao().insertAll(payload.recurringBills)
            if (payload.transactions.isNotEmpty()) db.transactionDao().insertAll(payload.transactions)
            prefs.replaceSelfUpiIds(payload.selfUpiIds.toSet())
            db.ensureSeedData()
            payload.transactions.size
        }
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
