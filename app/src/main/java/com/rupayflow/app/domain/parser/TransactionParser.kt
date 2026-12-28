package com.rupayflow.app.domain.parser

import com.rupayflow.app.domain.model.ParsedTransaction
import com.rupayflow.app.domain.model.TransactionSource
import com.rupayflow.app.domain.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.regex.Pattern

/**
 * Pure-Kotlin, data-driven transaction parser loaded from `assets/parser_rules.json`.
 * Testable directly on JVM without Android runtime.
 */
class TransactionParser(private val config: ParserRulesConfig) {

    private val ignoreRegexes = config.ignoreKeywords.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val debitRegexes = config.debitKeywords.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val creditRegexes = config.creditKeywords.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val amountRegexes = config.amountPatterns.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val nonCurrencyUnitRegex = Pattern.compile(
        config.nonCurrencyUnitSuffixPattern,
        Pattern.CASE_INSENSITIVE
    )
    private val accountRegexes = config.accountLast4Patterns.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val utrRegexes = config.utrPatterns.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val upiIdRegex = Pattern.compile(config.upiIdPattern, Pattern.CASE_INSENSITIVE)
    private val merchantRegexes = config.merchantPatterns.map {
        Pattern.compile(it, Pattern.CASE_INSENSITIVE)
    }
    private val bankSenderRegexes = config.bankSenderMappings.map {
        Pattern.compile(it.pattern, Pattern.CASE_INSENSITIVE) to it.bankName
    }
    private val appPackageMap = config.upiAppPackages.associate { it.packageName to it.label }
    private val chatAppPackages = config.chatAppPackages.toSet()

    private val compiledTemplates = config.bankSmsTemplates.map { tpl ->
        val flags = if (tpl.flags.contains("i", ignoreCase = true)) Pattern.CASE_INSENSITIVE else 0
        tpl to Pattern.compile(tpl.regex, flags)
    }

    private val currencyMarkerRegex = Pattern.compile("(?:INR|Rs\\.?|₹)", Pattern.CASE_INSENSITIVE)

    fun isSupportedApp(packageName: String): Boolean = appPackageMap.containsKey(packageName)

    fun isChatApp(packageName: String): Boolean = chatAppPackages.contains(packageName)

    fun emailSenderFilters(): List<String> = config.emailSenderFilters

    fun labelForPackage(packageName: String): String? = appPackageMap[packageName]

    fun parseSms(
        sender: String,
        body: String,
        timestamp: Long,
        sourceType: TransactionSource = TransactionSource.SMS
    ): ParsedTransaction? {
        val cleaned = normalizeText(body)
        if (cleaned.isBlank() || shouldIgnore(cleaned)) return null

        val bankName = detectBankName(sender, cleaned)
        val templateHit = tryTemplates(cleaned, bankName, restrictToLabel = null)
        val type = templateHit?.type ?: detectType(cleaned) ?: return null
        val amountPaise = templateHit?.amountPaise ?: extractAmountPaise(cleaned) ?: return null
        if (amountPaise <= 0L) return null

        val upiId = extractFirstGroup(upiIdRegex, cleaned)
        val accountLast4 = templateHit?.accountLast4 ?: extractFirstFromList(accountRegexes, cleaned)
        val utrRef = extractFirstFromList(utrRegexes, cleaned)?.uppercase()
        val merchantRaw = templateHit?.merchant
            ?: extractFirstFromList(merchantRegexes, cleaned)
            ?: upiId
            ?: "Unknown Merchant"

        return ParsedTransaction(
            amountPaise = amountPaise,
            type = type,
            merchant = cleanMerchantName(merchantRaw),
            upiId = upiId?.lowercase(),
            accountLast4 = accountLast4,
            bankName = templateHit?.bankName ?: bankName,
            utrRef = utrRef,
            sourceApp = bankName ?: sender.take(16).ifBlank { "SMS" },
            sourceType = sourceType,
            timestamp = timestamp,
            rawPreview = cleaned.take(260)
        )
    }

    fun parseNotification(
        packageName: String,
        title: String,
        text: String,
        timestamp: Long
    ): ParsedTransaction? {
        val appLabel = appPackageMap[packageName] ?: return null
        val cleanTitle = normalizeText(title)
        val cleanText = normalizeText(text)
        val combined = listOf(cleanTitle, cleanText).filter { it.isNotBlank() }.joinToString(" — ")
        if (combined.isBlank() || shouldIgnore(combined)) return null

        // Chat apps (e.g. WhatsApp) carry normal messages like "Sent 3 videos" or
        // "Bro I sent ₹500 yesterday". Require an explicit currency marker AND an exact
        // anchored payment-template match against the notification body ONLY.
        if (isChatApp(packageName)) {
            if (!currencyMarkerRegex.matcher(cleanText).find()) return null
            val templateHit = tryTemplates(cleanText, appLabel, restrictToLabel = appLabel) ?: return null
            if (templateHit.amountPaise <= 0L) return null

            val upiId = extractFirstGroup(upiIdRegex, cleanText)
            val accountLast4 = templateHit.accountLast4 ?: extractFirstFromList(accountRegexes, cleanText)
            val utrRef = extractFirstFromList(utrRegexes, cleanText)?.uppercase()
            val merchantRaw = templateHit.merchant ?: upiId ?: appLabel

            return ParsedTransaction(
                amountPaise = templateHit.amountPaise,
                type = templateHit.type,
                merchant = cleanMerchantName(merchantRaw),
                upiId = upiId?.lowercase(),
                accountLast4 = accountLast4,
                bankName = detectBankName("", cleanText),
                utrRef = utrRef,
                sourceApp = appLabel,
                sourceType = TransactionSource.NOTIFICATION,
                timestamp = timestamp,
                rawPreview = cleanText.take(260)
            )
        }

        // Dedicated payment / banking apps still require an explicit currency marker.
        if (!currencyMarkerRegex.matcher(combined).find()) return null

        val templateHit = tryTemplates(combined, appLabel, restrictToLabel = null)
        val type = templateHit?.type ?: detectType(combined) ?: return null
        val amountPaise = templateHit?.amountPaise ?: extractAmountPaise(combined) ?: return null
        if (amountPaise <= 0L) return null

        val upiId = extractFirstGroup(upiIdRegex, combined)
        val accountLast4 = templateHit?.accountLast4 ?: extractFirstFromList(accountRegexes, combined)
        val utrRef = extractFirstFromList(utrRegexes, combined)?.uppercase()
        val merchantRaw = templateHit?.merchant
            ?: extractFirstFromList(merchantRegexes, combined)
            ?: inferMerchantFromTitle(cleanTitle)
            ?: upiId
            ?: appLabel

        return ParsedTransaction(
            amountPaise = amountPaise,
            type = type,
            merchant = cleanMerchantName(merchantRaw),
            upiId = upiId?.lowercase(),
            accountLast4 = accountLast4,
            bankName = detectBankName("", combined),
            utrRef = utrRef,
            sourceApp = appLabel,
            sourceType = TransactionSource.NOTIFICATION,
            timestamp = timestamp,
            rawPreview = combined.take(260)
        )
    }

    /**
     * Parses a bank/UPI transaction alert email (subject + extracted plain text body).
     * Requires an explicit currency marker and rejects non-currency units and ignore keywords.
     */
    fun parseEmail(
        sender: String,
        subject: String,
        body: String,
        timestamp: Long
    ): ParsedTransaction? {
        val cleanSubject = normalizeText(subject)
        val cleanBody = normalizeText(body)
        val combined = listOf(cleanSubject, cleanBody).filter { it.isNotBlank() }.joinToString(" — ")
        if (combined.isBlank() || shouldIgnore(combined)) return null
        if (!currencyMarkerRegex.matcher(combined).find()) return null

        val bankName = detectBankName(sender, combined)
        val templateHit = tryTemplates(cleanBody, bankName, restrictToLabel = null)
            ?: tryTemplates(combined, bankName, restrictToLabel = null)
        val type = templateHit?.type ?: detectType(combined) ?: return null
        val amountPaise = templateHit?.amountPaise ?: extractAmountPaise(combined) ?: return null
        if (amountPaise <= 0L) return null

        val upiId = extractFirstGroup(upiIdRegex, combined)
        val accountLast4 = templateHit?.accountLast4 ?: extractFirstFromList(accountRegexes, combined)
        val utrRef = extractFirstFromList(utrRegexes, combined)?.uppercase()
        val merchantRaw = templateHit?.merchant
            ?: extractFirstFromList(merchantRegexes, cleanBody)
            ?: extractFirstFromList(merchantRegexes, cleanSubject)
            ?: upiId
            ?: "Unknown Merchant"

        return ParsedTransaction(
            amountPaise = amountPaise,
            type = type,
            merchant = cleanMerchantName(merchantRaw),
            upiId = upiId?.lowercase(),
            accountLast4 = accountLast4,
            bankName = templateHit?.bankName ?: bankName,
            utrRef = utrRef,
            sourceApp = bankName?.let { "$it Email" } ?: "Email",
            sourceType = TransactionSource.EMAIL,
            timestamp = timestamp,
            rawPreview = cleanSubject.ifBlank { cleanBody }.take(260)
        )
    }

    private fun shouldIgnore(text: String): Boolean {
        return ignoreRegexes.any { it.matcher(text).find() }
    }

    private fun detectBankName(sender: String, body: String): String? {
        val senderUpper = sender.uppercase()
        bankSenderRegexes.firstOrNull { (pattern, _) -> pattern.matcher(senderUpper).find() }?.let {
            return it.second
        }
        return bankSenderRegexes.firstOrNull { (pattern, _) -> pattern.matcher(body).find() }?.second
    }

    private fun detectType(text: String): TransactionType? {
        val firstDebit = debitRegexes.mapNotNull { firstMatchStart(it, text) }.minOrNull()
        val firstCredit = creditRegexes.mapNotNull { firstMatchStart(it, text) }.minOrNull()

        return when {
            firstDebit == null && firstCredit == null -> null
            firstDebit != null && firstCredit == null -> TransactionType.DEBIT
            firstCredit != null && firstDebit == null -> TransactionType.CREDIT
            firstDebit!! <= firstCredit!! -> TransactionType.DEBIT
            else -> TransactionType.CREDIT
        }
    }

    private fun firstMatchStart(pattern: Pattern, text: String): Int? {
        val matcher = pattern.matcher(text)
        return if (matcher.find()) matcher.start() else null
    }

    private data class TemplateHit(
        val type: TransactionType,
        val amountPaise: Long,
        val accountLast4: String?,
        val merchant: String?,
        val bankName: String
    )

    private fun tryTemplates(
        text: String,
        preferredLabel: String?,
        restrictToLabel: String?
    ): TemplateHit? {
        val candidates = if (restrictToLabel != null) {
            compiledTemplates.filter { (tpl, _) ->
                tpl.bankName.equals(restrictToLabel, ignoreCase = true)
            }
        } else {
            compiledTemplates.sortedByDescending { (tpl, _) ->
                if (preferredLabel != null && tpl.bankName.equals(preferredLabel, ignoreCase = true)) 1 else 0
            }
        }

        for ((tpl, pattern) in candidates) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val amountStr = safeNamedGroup(matcher, "amount") ?: continue
                if (isFollowedByNonCurrencyUnit(text, safeNamedGroupEnd(matcher, "amount"))) continue
                val amountPaise = parseRupeesToPaise(amountStr) ?: continue
                val type = if (tpl.type.equals("CREDIT", ignoreCase = true)) {
                    TransactionType.CREDIT
                } else {
                    TransactionType.DEBIT
                }
                return TemplateHit(
                    type = type,
                    amountPaise = amountPaise,
                    accountLast4 = safeNamedGroup(matcher, "account")?.takeLast(4),
                    merchant = safeNamedGroup(matcher, "merchant"),
                    bankName = tpl.bankName
                )
            }
        }
        return null
    }

    private fun isFollowedByNonCurrencyUnit(text: String, endIndex: Int): Boolean {
        if (endIndex < 0 || endIndex >= text.length) return false
        return nonCurrencyUnitRegex.matcher(text.substring(endIndex)).find()
    }

    private fun safeNamedGroup(matcher: java.util.regex.Matcher, name: String): String? {
        return try {
            matcher.group(name)?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun safeNamedGroupEnd(matcher: java.util.regex.Matcher, name: String): Int {
        return try {
            matcher.end(name)
        } catch (_: IllegalArgumentException) {
            -1
        }
    }

    private fun extractAmountPaise(text: String): Long? {
        for (regex in amountRegexes) {
            val matcher = regex.matcher(text)
            while (matcher.find() && matcher.groupCount() >= 1) {
                val raw = matcher.group(1)?.trim() ?: continue
                if (isFollowedByNonCurrencyUnit(text, matcher.end(1))) continue
                val parsed = parseRupeesToPaise(raw)
                if (parsed != null && parsed > 0L) return parsed
            }
        }
        return null
    }

    private fun extractFirstFromList(patterns: List<Pattern>, text: String): String? {
        for (pattern in patterns) {
            val value = extractFirstGroup(pattern, text)
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun extractFirstGroup(pattern: Pattern, text: String): String? {
        val matcher = pattern.matcher(text)
        return if (matcher.find() && matcher.groupCount() >= 1) {
            matcher.group(1)?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }

    private fun inferMerchantFromTitle(title: String): String? {
        val trimmed = title.trim()
        val genericTitles = setOf(
            "google pay", "gpay", "phonepe", "paytm", "bhim",
            "amazon pay", "cred", "whatsapp", "whatsapp pay",
            "payment successful", "money sent", "money received",
            "transaction alert", "upi"
        )
        return trimmed.takeIf { it.isNotBlank() && it.lowercase() !in genericTitles }
    }

    private fun normalizeText(raw: String): String {
        return raw.replace('\u00A0', ' ')
            .replace(Regex("[ \\t\\r]+"), " ")
            .trim()
    }

    private fun cleanMerchantName(raw: String): String {
        val stripped = raw
            .replace(Regex("^(?:VPA|UPI)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:from\\s+upi|via\\s+upi|on|via|ref|upi|from|not you|if not|call\\s+[0-9]).*$", RegexOption.IGNORE_CASE), "")
            .trim(' ', '.', ',', ';', '-', ':', '/')

        val lower = stripped.lowercase()
        val noiseMerchants = setOf("app", "upi app", "upi", "bank", "account", "payment", "a/c", "ed", "i")
        if (stripped.length < 2 || lower in noiseMerchants) return "Unknown Merchant"
        if (stripped.contains("@")) return lower

        return if (stripped == stripped.uppercase() && stripped.length > 3) {
            lower.split(" ").filter { it.isNotBlank() }.joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
        } else {
            stripped.take(48)
        }
    }

    companion object {
        fun parseRupeesToPaise(raw: String): Long? {
            return try {
                val clean = raw.replace(",", "").trim()
                if (clean.isEmpty()) return null
                BigDecimal(clean)
                    .multiply(BigDecimal(100))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
            } catch (_: Exception) {
                null
            }
        }
    }
}
