package com.rupayflow.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType {
    DEBIT,
    CREDIT,
    SELF_TRANSFER
}

@Serializable
enum class TransactionSource {
    SMS,
    NOTIFICATION,
    EMAIL,
    MANUAL,
    IMPORT
}

@Serializable
enum class CategoryType {
    EXPENSE,
    INCOME,
    BOTH
}

@Serializable
enum class AccountType {
    BANK,
    CASH,
    CARD,
    WALLET
}

@Serializable
enum class RecurringFrequency {
    WEEKLY,
    MONTHLY,
    YEARLY
}

@Serializable
enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

data class ParsedTransaction(
    val amountPaise: Long,
    val type: TransactionType,
    val merchant: String,
    val upiId: String?,
    val accountLast4: String?,
    val bankName: String?,
    val utrRef: String?,
    val sourceApp: String?,
    val sourceType: TransactionSource,
    val timestamp: Long,
    val rawPreview: String
)
