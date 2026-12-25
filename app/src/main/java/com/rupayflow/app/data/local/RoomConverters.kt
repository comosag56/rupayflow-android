package com.rupayflow.app.data.local

import androidx.room.TypeConverter
import com.rupayflow.app.domain.model.AccountType
import com.rupayflow.app.domain.model.CategoryType
import com.rupayflow.app.domain.model.RecurringFrequency
import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType

class RoomConverters {
    @TypeConverter
    fun fromTransactionType(v: TransactionType): String = v.name

    @TypeConverter
    fun toTransactionType(v: String): TransactionType = runCatching {
        TransactionType.valueOf(v)
    }.getOrDefault(TransactionType.DEBIT)

    @TypeConverter
    fun fromTransactionSource(v: TransactionSource): String = v.name

    @TypeConverter
    fun toTransactionSource(v: String): TransactionSource = runCatching {
        TransactionSource.valueOf(v)
    }.getOrDefault(TransactionSource.MANUAL)

    @TypeConverter
    fun fromCategoryType(v: CategoryType): String = v.name

    @TypeConverter
    fun toCategoryType(v: String): CategoryType = runCatching {
        CategoryType.valueOf(v)
    }.getOrDefault(CategoryType.EXPENSE)

    @TypeConverter
    fun fromAccountType(v: AccountType): String = v.name

    @TypeConverter
    fun toAccountType(v: String): AccountType = runCatching {
        AccountType.valueOf(v)
    }.getOrDefault(AccountType.BANK)

    @TypeConverter
    fun fromRecurringFrequency(v: RecurringFrequency): String = v.name

    @TypeConverter
    fun toRecurringFrequency(v: String): RecurringFrequency = runCatching {
        RecurringFrequency.valueOf(v)
    }.getOrDefault(RecurringFrequency.MONTHLY)
}
