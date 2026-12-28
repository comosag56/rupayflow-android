package com.rupayflow.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        AccountEntity::class,
        MerchantRuleEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        RecurringBillEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class RupayFlowDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun recurringBillDao(): RecurringBillDao

    suspend fun ensureSeedData() {
        if (categoryDao().count() == 0) {
            categoryDao().insertAll(defaultCategories())
        }
        if (accountDao().count() == 0) {
            accountDao().insert(
                AccountEntity(
                    name = "Cash Wallet",
                    last4Digits = null,
                    bankName = "Physical Cash",
                    type = AccountType.CASH,
                    openingBalancePaise = 0L,
                    colorHex = 0xFFF59E0B
                )
            )
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: RupayFlowDatabase? = null

        fun getInstance(context: Context): RupayFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RupayFlowDatabase::class.java,
                    "rupayflow.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food & Dining", iconEmoji = "", colorHex = 0xFFE87E4D, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 1),
            CategoryEntity(name = "Groceries", iconEmoji = "", colorHex = 0xFF34C38F, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 2),
            CategoryEntity(name = "Transport", iconEmoji = "", colorHex = 0xFF569CD6, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 3),
            CategoryEntity(name = "Shopping", iconEmoji = "", colorHex = 0xFF9E7BFF, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 4),
            CategoryEntity(name = "Bills & Utilities", iconEmoji = "", colorHex = 0xFFE8AE4C, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 5),
            CategoryEntity(name = "Subscriptions", iconEmoji = "", colorHex = 0xFFD96B98, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 6),
            CategoryEntity(name = "Entertainment", iconEmoji = "", colorHex = 0xFFF26B6B, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 7),
            CategoryEntity(name = "Health", iconEmoji = "", colorHex = 0xFF3AB5AD, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 8),
            CategoryEntity(name = "Rent", iconEmoji = "", colorHex = 0xFF6B8AFF, type = CategoryType.EXPENSE, isDefault = true, sortOrder = 9),
            CategoryEntity(name = "Transfer", iconEmoji = "", colorHex = 0xFF7B879B, type = CategoryType.BOTH, isDefault = true, sortOrder = 10),
            CategoryEntity(name = "Salary", iconEmoji = "", colorHex = 0xFF2EA97A, type = CategoryType.INCOME, isDefault = true, sortOrder = 11),
            CategoryEntity(name = "Freelance", iconEmoji = "", colorHex = 0xFF4CA8D8, type = CategoryType.INCOME, isDefault = true, sortOrder = 12),
            CategoryEntity(name = "Refund", iconEmoji = "", colorHex = 0xFF7EB86A, type = CategoryType.INCOME, isDefault = true, sortOrder = 13),
            CategoryEntity(name = "Other", iconEmoji = "", colorHex = 0xFF8B929E, type = CategoryType.BOTH, isDefault = true, sortOrder = 14)
        )
    }
}
