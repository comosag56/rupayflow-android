package com.rupayflow.app.domain.logic

data class RuleEntry(
    val id: Long,
    val merchantPattern: String,
    val categoryId: Long,
    val autoSave: Boolean,
    val updatedAt: Long
)

object MerchantRuleMatcher {
    fun findBestMatch(
        merchant: String,
        upiId: String?,
        rules: List<RuleEntry>
    ): RuleEntry? {
        val m = merchant.trim().lowercase()
        val u = upiId?.trim()?.lowercase().orEmpty()

        return rules
            .sortedWith(compareByDescending<RuleEntry> { it.merchantPattern.length }.thenByDescending { it.updatedAt })
            .firstOrNull { rule ->
                val pattern = rule.merchantPattern.trim().lowercase()
                if (pattern.isEmpty()) return@firstOrNull false
                m == pattern || (u.isNotEmpty() && u == pattern) ||
                    m.contains(pattern) || (u.isNotEmpty() && u.contains(pattern))
            }
    }
}
