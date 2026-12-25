package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class MerchantRuleMatcherAndAnalyticsTest {

    @Test
    fun matchesLongestMerchantPatternFirst() {
        val rules = listOf(
            RuleEntry(1L, "swiggy", 10L, autoSave = false, updatedAt = 100L),
            RuleEntry(2L, "swiggy instamart", 20L, autoSave = true, updatedAt = 50L)
        )
        val hit = MerchantRuleMatcher.findBestMatch("Swiggy Instamart Bangalore", null, rules)
        assertNotNull(hit)
        assertEquals(20L, hit!!.categoryId)
        assertEquals(true, hit.autoSave)
    }

    @Test
    fun analyticsExcludesIgnoredAndSelfTransfers() {
        val zone = ZoneId.of("UTC")
        val curMonth = YearMonth.of(2026, 12)
        val prevMonth = YearMonth.of(2026, 11)
        val (curStart, curEnd) = AnalyticsCalculator.monthBounds(curMonth, zone)
        val (prevStart, prevEnd) = AnalyticsCalculator.monthBounds(prevMonth, zone)

        val txns = listOf(
            AnalyticsTxn(100_000L, TransactionType.CREDIT, 11L, "Employer", curStart + 10_000L, false),
            AnalyticsTxn(30_000L, TransactionType.DEBIT, 1L, "Swiggy", curStart + 20_000L, false),
            AnalyticsTxn(20_000L, TransactionType.DEBIT, 2L, "Uber", curStart + 30_000L, false),
            // Excluded:
            AnalyticsTxn(99_000L, TransactionType.SELF_TRANSFER, 10L, "Self", curStart + 40_000L, false),
            AnalyticsTxn(50_000L, TransactionType.DEBIT, 1L, "Ignored", curStart + 50_000L, true),
            // Previous month:
            AnalyticsTxn(40_000L, TransactionType.DEBIT, 1L, "Swiggy", prevStart + 10_000L, false)
        )

        val summary = AnalyticsCalculator.calculateSummary(
            transactions = txns,
            periodStartMs = curStart,
            periodEndMs = curEnd,
            prevPeriodStartMs = prevStart,
            prevPeriodEndMs = prevEnd,
            daysElapsed = 10,
            zoneId = zone
        )

        assertEquals(100_000L, summary.totalIncomePaise)
        assertEquals(50_000L, summary.totalExpensePaise)
        assertEquals(50_000L, summary.netCashFlowPaise)
        assertEquals(5_000L, summary.avgDailyExpensePaise)
        assertEquals(30_000L, summary.biggestExpensePaise)
        assertEquals(25f, summary.momDeltaPercent!!, 0.01f)
        assertEquals(2, summary.categoryBreakdown.size)
        assertEquals(0.6f, summary.categoryBreakdown.first().percentage, 0.01f)
    }
}
