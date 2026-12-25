package com.rupayflow.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.RecurringFrequency
import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["utrRef"]),
        Index(value = ["categoryId"]),
        Index(value = ["accountId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amountPaise: Long,
    val type: TransactionType,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val accountLast4: String? = null,
    val merchant: String,
    val upiId: String? = null,
    val utrRef: String? = null,
    val sourceApp: String? = null,
    val note: String = "",
    val tags: String = "",
    val timestamp: Long,
    val isCategorized: Boolean = false,
    val isIgnored: Boolean = false,
    val isRecurringMatch: Boolean = false,
    val sourceType: TransactionSource = TransactionSource.MANUAL,
    val rawPreview: String = ""
)

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconEmoji: String,
    val colorHex: Long,
    val type: CategoryType = CategoryType.EXPENSE,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
@Entity(
    tableName = "accounts",
    indices = [Index(value = ["last4Digits"])]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val last4Digits: String? = null,
    val bankName: String = "",
    val type: AccountType = AccountType.BANK,
    val openingBalancePaise: Long = 0L,
    val colorHex: Long = 0xFF10B981
)

@Serializable
@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["merchantPattern"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val merchantPattern: String,
    val categoryId: Long,
    val autoSave: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "budgets",
    indices = [Index(value = ["monthKey", "categoryId"])]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val categoryId: Long? = null, // null = overall monthly budget
    val monthKey: String,         // YYYY-MM
    val limitPaise: Long,
    val alertThresholdPercent: Int = 80
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconEmoji: String = "🎯",
    val targetPaise: Long,
    val savedPaise: Long = 0L,
    val targetDateMillis: Long? = null,
    val colorHex: Long = 0xFF10B981
)

@Serializable
@Entity(tableName = "recurring_bills")
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val amountPaise: Long,
    val categoryId: Long? = null,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val dayOfMonth: Int = 1,
    val merchantPattern: String = "",
    val isActive: Boolean = true,
    val lastPaidTimestamp: Long? = null
)

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long,
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val accounts: List<AccountEntity>,
    val merchantRules: List<MerchantRuleEntity>,
    val budgets: List<BudgetEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val recurringBills: List<RecurringBillEntity>,
    val selfUpiIds: List<String> = emptyList()
)
