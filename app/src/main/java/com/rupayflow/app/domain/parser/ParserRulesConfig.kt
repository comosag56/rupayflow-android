package com.rupayflow.app.domain.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ParserRulesConfig(
    val version: Int = 3,
    val ignoreKeywords: List<String> = emptyList(),
    val chatAppPackages: List<String> = listOf("com.whatsapp"),
    val emailSenderFilters: List<String> = emptyList(),
    val upiAppPackages: List<AppPackageRule> = emptyList(),
    val bankSenderMappings: List<BankSenderRule> = emptyList(),
    val debitKeywords: List<String> = emptyList(),
    val creditKeywords: List<String> = emptyList(),
    val amountPatterns: List<String> = emptyList(),
    val nonCurrencyUnitSuffixPattern: String =
        "^\\s*(?:videos?|photos?|images?|pics?|messages?|msgs?|files?|stickers?|voice\\s+notes?|notes?|gifs?|documents?|docs?|contacts?|points?|pts?|coins?|rewards?|days?|hours?|hrs?|mins?|minutes?|secs?|seconds?|weeks?|months?|years?|people|members?|times?|items?)\\b",
    val accountLast4Patterns: List<String> = emptyList(),
    val utrPatterns: List<String> = emptyList(),
    val upiIdPattern: String = "([a-zA-Z0-9._\\-]{2,}@[a-zA-Z][a-zA-Z0-9]{1,})",
    val merchantPatterns: List<String> = emptyList(),
    val bankSmsTemplates: List<SmsTemplateRule> = emptyList()
) {
    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun fromJson(rawJson: String): ParserRulesConfig {
            return json.decodeFromString(serializer(), rawJson)
        }
    }
}

@Serializable
data class AppPackageRule(
    val packageName: String,
    val label: String
)

@Serializable
data class BankSenderRule(
    val pattern: String,
    val bankName: String
)

@Serializable
data class SmsTemplateRule(
    val id: String,
    val bankName: String,
    val type: String,
    val regex: String,
    val flags: String = "i"
)
