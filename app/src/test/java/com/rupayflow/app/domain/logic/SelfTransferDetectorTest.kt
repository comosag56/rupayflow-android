package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTransferDetectorTest {

    @Test
    fun detectsSelfTransferByConfiguredUpiId() {
        assertTrue(
            SelfTransferDetector.isSelfTransferByIdentity(
                upiId = "MyName@OkHDFCBank",
                merchant = "My Name",
                accountLast4 = "4821",
                selfUpiIds = setOf("myname@okhdfcbank"),
                trackedAccountLast4s = setOf("4821", "9104")
            )
        )
    }

    @Test
    fun detectsSelfTransferByOtherTrackedAccountDigits() {
        assertTrue(
            SelfTransferDetector.isSelfTransferByIdentity(
                upiId = null,
                merchant = "Transfer to Acct XX9104",
                accountLast4 = "4821",
                selfUpiIds = emptySet(),
                trackedAccountLast4s = setOf("4821", "9104")
            )
        )
        assertFalse(
            SelfTransferDetector.isSelfTransferByIdentity(
                upiId = "zomato@hdfcbank",
                merchant = "Zomato",
                accountLast4 = "4821",
                selfUpiIds = setOf("me@okicici"),
                trackedAccountLast4s = setOf("4821", "9104")
            )
        )
    }

    @Test
    fun pairsDebitAndCreditAcrossDifferentAccountsWithinFiveMinutes() {
        val debit = TransferRecord(
            id = 1L,
            amountPaise = 500_000L,
            type = TransactionType.DEBIT,
            upiId = null,
            merchant = "IMPS Transfer",
            accountId = 10L,
            accountLast4 = "4821",
            timestamp = 1_000_000L
        )
        val credit = TransferRecord(
            id = 2L,
            amountPaise = 500_000L,
            type = TransactionType.CREDIT,
            upiId = null,
            merchant = "IMPS Received",
            accountId = 20L,
            accountLast4 = "9104",
            timestamp = 1_120_000L // +2 min
        )
        val match = SelfTransferDetector.findMatchingCounterpart(credit, listOf(debit))
        assertNotNull(match)
        assertEquals(1L, match!!.id)
    }

    @Test
    fun doesNotPairSameAccountOrBeyondWindow() {
        val debit = TransferRecord(
            id = 1L,
            amountPaise = 100_000L,
            type = TransactionType.DEBIT,
            upiId = null,
            merchant = "Payment",
            accountId = 10L,
            accountLast4 = "4821",
            timestamp = 1_000_000L
        )
        val sameAccountRefund = debit.copy(id = 2L, type = TransactionType.CREDIT, timestamp = 1_030_000L)
        assertNull(SelfTransferDetector.findMatchingCounterpart(sameAccountRefund, listOf(debit)))

        val lateCredit = debit.copy(
            id = 3L,
            type = TransactionType.CREDIT,
            accountId = 20L,
            accountLast4 = "9104",
            timestamp = 1_400_000L // > 5 min
        )
        assertNull(SelfTransferDetector.findMatchingCounterpart(lateCredit, listOf(debit)))
    }
}
