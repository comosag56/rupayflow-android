package com.rupayflow.app.domain.logic

import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType

data class DedupCandidate(
    val id: Long,
    val amountPaise: Long,
    val type: TransactionType,
    val utrRef: String?,
    val sourceType: TransactionSource,
    val timestamp: Long,
    val merchant: String,
    val upiId: String?,
    val accountLast4: String?
)

data class DedupIncoming(
    val amountPaise: Long,
    val type: TransactionType,
    val utrRef: String?,
    val sourceType: TransactionSource,
    val timestamp: Long
)

object TransactionDeduplicator {
    const val FUZZY_WINDOW_MS: Long = 120_000L       // ±2 minutes (SMS ↔ NOTIFICATION)
    const val EMAIL_FUZZY_WINDOW_MS: Long = 300_000L // ±5 minutes when one side is EMAIL

    /**
     * Finds a matching existing transaction to merge with instead of inserting a duplicate.
     *
     * Rules:
     * 1. Exact UTR/ref match ALWAYS deduplicates regardless of source.
     * 2. Fuzzy match (same amount + same type within window) ONLY merges across DIFFERENT
     *    sources (SMS ↔ NOTIFICATION, EMAIL ↔ SMS, EMAIL ↔ NOTIFICATION), NEVER two events
     *    from the same source — so two legitimate back-to-back ₹20 payments stay separate.
     */
    fun findDuplicate(
        incoming: DedupIncoming,
        existing: List<DedupCandidate>
    ): DedupCandidate? {
        val normalizedUtr = incoming.utrRef?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

        // 1. Exact UTR/reference ID match across any source.
        if (normalizedUtr != null) {
            existing.firstOrNull { candidate ->
                val candidateUtr = candidate.utrRef?.trim()?.uppercase()
                candidateUtr != null && candidateUtr == normalizedUtr
            }?.let { return it }
        }

        // 2. Cross-source-only fuzzy match.
        return existing.firstOrNull { candidate ->
            val crossSource = isCrossSourcePair(incoming.sourceType, candidate.sourceType)
            val sameAmount = candidate.amountPaise == incoming.amountPaise
            val sameType = candidate.type == incoming.type ||
                candidate.type == TransactionType.SELF_TRANSFER
            val maxWindow = if (incoming.sourceType == TransactionSource.EMAIL ||
                candidate.sourceType == TransactionSource.EMAIL
            ) {
                EMAIL_FUZZY_WINDOW_MS
            } else {
                FUZZY_WINDOW_MS
            }
            val withinWindow = kotlin.math.abs(candidate.timestamp - incoming.timestamp) <= maxWindow

            // If both carry distinct UTRs, they are definitely distinct transactions.
            val candidateUtr = candidate.utrRef?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            val conflictingUtrs = normalizedUtr != null && candidateUtr != null && normalizedUtr != candidateUtr

            crossSource && sameAmount && sameType && withinWindow && !conflictingUtrs
        }
    }

    private fun isCrossSourcePair(a: TransactionSource, b: TransactionSource): Boolean {
        if (a == TransactionSource.MANUAL || b == TransactionSource.MANUAL) return false
        val normalizedA = if (a == TransactionSource.IMPORT) TransactionSource.SMS else a
        val normalizedB = if (b == TransactionSource.IMPORT) TransactionSource.SMS else b
        return normalizedA != normalizedB
    }

    /**
     * Picks the more informative merchant label when merging an SMS record with a notification.
     */
    fun pickBetterMerchant(existingMerchant: String, incomingMerchant: String): String {
        val generic = setOf(
            "unknown merchant", "gpay", "phonepe", "paytm", "bhim",
            "amazon pay", "cred", "sms", "upi"
        )
        val existingIsGeneric = existingMerchant.trim().lowercase() in generic || existingMerchant.contains("@")
        val incomingIsGeneric = incomingMerchant.trim().lowercase() in generic

        return when {
            existingIsGeneric && !incomingIsGeneric && incomingMerchant.isNotBlank() -> incomingMerchant
            existingMerchant.isBlank() -> incomingMerchant
            else -> existingMerchant
        }
    }
}
