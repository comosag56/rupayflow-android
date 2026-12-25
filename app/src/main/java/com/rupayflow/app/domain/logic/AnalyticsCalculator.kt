package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class AnalyticsTxn(
    val amountPaise: Long,
    val type: TransactionType,
    val categoryId: Long?,
    val merchant: String,
    val timestamp: Long,
    val isIgnored: Boolean
)

data class CategorySpendSlice(
    val categoryId: Long?,
    val amountPaise: Long,
    val percentage: Float,
    val count: Int
)

data class MonthlyCashFlow(
    val monthKey: String,
    val incomePaise: Long,
    val expensePaise: Long
) {
    val netPaise: Long get() = incomePaise - expensePaise
}

data class MerchantTotal(
    val merchant: String,
    val amountPaise: Long,
    val count: Int
)

data class DailySpendPoint(
    val dayOfMonth: Int,
    val amountPaise: Long
)

data class InsightsSummary(
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netCashFlowPaise: Long,
    val avgDailyExpensePaise: Long,
    val biggestExpensePaise: Long,
    val previousMonthExpensePaise: Long,
    val momDeltaPercent: Float?,
    val categoryBreakdown: List<CategorySpendSlice>,
    val topMerchants: List<MerchantTotal>,
    val dailySeries: List<DailySpendPoint>
)

object AnalyticsCalculator {

    fun calculateSummary(
        transactions: List<AnalyticsTxn>,
        periodStartMs: Long,
        periodEndMs: Long,
        prevPeriodStartMs: Long,
        prevPeriodEndMs: Long,
        daysElapsed: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): InsightsSummary {
        val active = transactions.filter { !it.isIgnored && it.type != TransactionType.SELF_TRANSFER }
        val inPeriod = active.filter { it.timestamp in periodStartMs..periodEndMs }
        val inPrev = active.filter { it.timestamp in prevPeriodStartMs..prevPeriodEndMs }

        val income = inPeriod.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountPaise }
        val debits = inPeriod.filter { it.type == TransactionType.DEBIT }
        val expense = debits.sumOf { it.amountPaise }
        val prevExpense = inPrev.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountPaise }

        val safeDays = daysElapsed.coerceAtLeast(1)
        val momDelta = if (prevExpense > 0L) {
            ((expense - prevExpense).toFloat() / prevExpense.toFloat()) * 100f
        } else {
            null
        }

        val categoryBreakdown = debits
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val sum = list.sumOf { it.amountPaise }
                CategorySpendSlice(
                    categoryId = catId,
                    amountPaise = sum,
                    percentage = if (expense > 0L) sum.toFloat() / expense.toFloat() else 0f,
                    count = list.size
                )
            }
            .sortedByDescending { it.amountPaise }

        val topMerchants = debits
            .groupBy { it.merchant.trim().ifBlank { "Unknown" } }
            .map { (name, list) ->
                MerchantTotal(name, list.sumOf { it.amountPaise }, list.size)
            }
            .sortedByDescending { it.amountPaise }
            .take(8)

        val dailyMap = debits.groupBy {
            Instant.ofEpochMilli(it.timestamp).atZone(zoneId).dayOfMonth
        }.mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val maxDay = Instant.ofEpochMilli(periodEndMs).atZone(zoneId).dayOfMonth.coerceAtLeast(1)
        val dailySeries = (1..maxDay).map { day ->
            DailySpendPoint(dayOfMonth = day, amountPaise = dailyMap[day] ?: 0L)
        }

        return InsightsSummary(
            totalIncomePaise = income,
            totalExpensePaise = expense,
            netCashFlowPaise = income - expense,
            avgDailyExpensePaise = expense / safeDays,
            biggestExpensePaise = debits.maxOfOrNull { it.amountPaise } ?: 0L,
            previousMonthExpensePaise = prevExpense,
            momDeltaPercent = momDelta,
            categoryBreakdown = categoryBreakdown,
            topMerchants = topMerchants,
            dailySeries = dailySeries
        )
    }

    fun calculateMonthlySeries(
        transactions: List<AnalyticsTxn>,
        monthsBack: Int = 6,
        currentMonth: YearMonth = YearMonth.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<MonthlyCashFlow> {
        val active = transactions.filter { !it.isIgnored && it.type != TransactionType.SELF_TRANSFER }
        val months = ((monthsBack - 1) downTo 0).map { currentMonth.minusMonths(it.toLong()) }
        return months.map { ym ->
            val start = ym.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val end = ym.atEndOfMonth().atTime(23, 59, 59, 999_000_000).atZone(zoneId).toInstant().toEpochMilli()
            val items = active.filter { it.timestamp in start..end }
            MonthlyCashFlow(
                monthKey = ym.toString(),
                incomePaise = items.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountPaise },
                expensePaise = items.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountPaise }
            )
        }
    }

    fun monthBounds(yearMonth: YearMonth, zoneId: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val start = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = yearMonth.atEndOfMonth().atTime(23, 59, 59, 999_000_000).atZone(zoneId).toInstant().toEpochMilli()
        return start to end
    }

    fun daysElapsedInMonth(yearMonth: YearMonth, today: LocalDate = LocalDate.now()): Int {
        val currentYm = YearMonth.from(today)
        return when {
            yearMonth == currentYm -> today.dayOfMonth
            yearMonth.isBefore(currentYm) -> yearMonth.lengthOfMonth()
            else -> 1
        }
    }
}
