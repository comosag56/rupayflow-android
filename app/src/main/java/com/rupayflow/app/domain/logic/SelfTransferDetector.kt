package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionType

data class TransferRecord(
    val id: Long,
    val amountPaise: Long,
    val type: TransactionType,
    val upiId: String?,
    val merchant: String,
    val accountId: Long?,
    val accountLast4: String?,
    val timestamp: Long
)

object SelfTransferDetector {
    const val PAIR_WINDOW_MS: Long = 5 * 60_000L // ±5 minutes

    /**
     * Checks whether a single incoming transaction clearly targets one of the user's own
     * UPI IDs or another tracked bank account's last 4 digits.
     */
    fun isSelfTransferByIdentity(
        upiId: String?,
        merchant: String,
        accountLast4: String?,
        selfUpiIds: Set<String>,
        trackedAccountLast4s: Set<String>
    ): Boolean {
        val normalizedSelfUpis = selfUpiIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val normalizedUpi = upiId?.trim()?.lowercase()

        if (normalizedUpi != null && normalizedUpi in normalizedSelfUpis) return true
        if (merchant.trim().lowercase() in normalizedSelfUpis) return true
        if (merchant.contains("self transfer", ignoreCase = true)) return true

        val otherLast4s = trackedAccountLast4s
            .map { it.trim() }
            .filter { it.length == 4 && it != accountLast4?.trim() }
        if (otherLast4s.any { digits -> merchant.contains(digits) }) return true

        return false
    }

    /**
     * Finds a matching opposite-direction transaction (DEBIT ↔ CREDIT) of the exact same amount
     * on a DIFFERENT tracked account within ±5 minutes.
     */
    fun findMatchingCounterpart(
        current: TransferRecord,
        recentTransactions: List<TransferRecord>
    ): TransferRecord? {
        if (current.type == TransactionType.SELF_TRANSFER) return null
        val oppositeType = if (current.type == TransactionType.DEBIT) {
            TransactionType.CREDIT
        } else {
            TransactionType.DEBIT
        }

        return recentTransactions.firstOrNull { candidate ->
            if (candidate.id == current.id) return@firstOrNull false
            if (candidate.type != oppositeType) return@firstOrNull false
            if (candidate.amountPaise != current.amountPaise) return@firstOrNull false
            if (kotlin.math.abs(candidate.timestamp - current.timestamp) > PAIR_WINDOW_MS) {
                return@firstOrNull false
            }

            val differentAccountId = current.accountId != null &&
                candidate.accountId != null &&
                current.accountId != candidate.accountId
            val differentLast4 = !current.accountLast4.isNullOrBlank() &&
                !candidate.accountLast4.isNullOrBlank() &&
                current.accountLast4 != candidate.accountLast4

            differentAccountId || differentLast4
        }
    }
}
