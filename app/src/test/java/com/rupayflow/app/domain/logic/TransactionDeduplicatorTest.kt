package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionDeduplicatorTest {

    @Test
    fun exactUtrAlwaysDeduplicatesRegardlessOfSource() {
        val existing = listOf(
            DedupCandidate(
                id = 1L,
                amountPaise = 20_00L,
                type = TransactionType.DEBIT,
                utrRef = "436012345678",
                sourceType = TransactionSource.SMS,
                timestamp = 100_000L,
                merchant = "merchant@okaxis",
                upiId = "merchant@okaxis",
                accountLast4 = "1234"
            )
        )
        val incoming = DedupIncoming(
            amountPaise = 20_00L,
            type = TransactionType.DEBIT,
            utrRef = "436012345678",
            sourceType = TransactionSource.SMS,
            timestamp = 500_000L
        )
        val match = TransactionDeduplicator.findDuplicate(incoming, existing)
        assertNotNull(match)
        assertEquals(1L, match!!.id)
    }

    @Test
    fun crossSourceFuzzyMatchDeduplicatesWithinTwoMinutes() {
        val existing = listOf(
            DedupCandidate(
                id = 10L,
                amountPaise = 24_900L,
                type = TransactionType.DEBIT,
                utrRef = null,
                sourceType = TransactionSource.NOTIFICATION,
                timestamp = 1_000_000L,
                merchant = "Swiggy",
                upiId = null,
                accountLast4 = null
            )
        )
        val smsIncoming = DedupIncoming(
            amountPaise = 24_900L,
            type = TransactionType.DEBIT,
            utrRef = "998877665544",
            sourceType = TransactionSource.SMS,
            timestamp = 1_045_000L // +45s
        )
        val match = TransactionDeduplicator.findDuplicate(smsIncoming, existing)
        assertNotNull(match)
        assertEquals(10L, match!!.id)
    }

    @Test
    fun backToBackSameSourceTwentyRupeePaymentsDoNotMerge() {
        val firstPayment = listOf(
            DedupCandidate(
                id = 20L,
                amountPaise = 2_000L,
                type = TransactionType.DEBIT,
                utrRef = null,
                sourceType = TransactionSource.NOTIFICATION,
                timestamp = 1_000_000L,
                merchant = "Chai Stall",
                upiId = null,
                accountLast4 = null
            )
        )
        val secondPayment = DedupIncoming(
            amountPaise = 2_000L,
            type = TransactionType.DEBIT,
            utrRef = null,
            sourceType = TransactionSource.NOTIFICATION,
            timestamp = 1_015_000L // only 15s later, same source!
        )
        assertNull(TransactionDeduplicator.findDuplicate(secondPayment, firstPayment))

        // Same check for two SMS messages
        val firstSms = listOf(firstPayment.first().copy(sourceType = TransactionSource.SMS))
        val secondSms = secondPayment.copy(sourceType = TransactionSource.SMS)
        assertNull(TransactionDeduplicator.findDuplicate(secondSms, firstSms))
    }

    @Test
    fun distinctUtrsCrossSourceDoNotMerge() {
        val existing = listOf(
            DedupCandidate(
                id = 30L,
                amountPaise = 2_000L,
                type = TransactionType.DEBIT,
                utrRef = "111122223333",
                sourceType = TransactionSource.NOTIFICATION,
                timestamp = 1_000_000L,
                merchant = "Tea",
                upiId = null,
                accountLast4 = "1234"
            )
        )
        val incoming = DedupIncoming(
            amountPaise = 2_000L,
            type = TransactionType.DEBIT,
            utrRef = "444455556666",
            sourceType = TransactionSource.SMS,
            timestamp = 1_010_000L
        )
        assertNull(TransactionDeduplicator.findDuplicate(incoming, existing))
    }

    @Test
    fun picksMoreReadableMerchantWhenEnriching() {
        assertEquals(
            "Swiggy Instamart",
            TransactionDeduplicator.pickBetterMerchant("swiggy@okaxis", "Swiggy Instamart")
        )
        assertEquals(
            "Blue Tokai",
            TransactionDeduplicator.pickBetterMerchant("Blue Tokai", "GPay")
        )
    }

    @Test
    fun emailFuzzyMergesWithSmsWithinFiveMinutesButNotWithAnotherEmail() {
        val sms = listOf(
            DedupCandidate(
                id = 50L,
                amountPaise = 45_000L,
                type = TransactionType.DEBIT,
                utrRef = null,
                sourceType = TransactionSource.SMS,
                timestamp = 1_000_000L,
                merchant = "Zomato",
                upiId = null,
                accountLast4 = "4821"
            )
        )
        val delayedEmail = DedupIncoming(
            amountPaise = 45_000L,
            type = TransactionType.DEBIT,
            utrRef = null,
            sourceType = TransactionSource.EMAIL,
            timestamp = 1_240_000L // +4 minutes (within EMAIL 5-min window)
        )
        assertNotNull(TransactionDeduplicator.findDuplicate(delayedEmail, sms))

        // Two separate emails of the same amount MUST stay separate
        val firstEmail = listOf(sms.first().copy(sourceType = TransactionSource.EMAIL))
        val secondEmail = delayedEmail.copy(timestamp = 1_020_000L)
        assertNull(TransactionDeduplicator.findDuplicate(secondEmail, firstEmail))
    }
}
