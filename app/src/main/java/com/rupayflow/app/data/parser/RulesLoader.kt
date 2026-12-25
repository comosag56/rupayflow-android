package com.rupayflow.app.data.parser

import android.content.Context
import com.rupayflow.app.domain.parser.ParserRulesConfig
import com.rupayflow.app.domain.parser.TransactionParser
import java.io.File

/**
 * Loads parser rules from internal override file `filesDir/parser_rules_override.json`
 * if present, otherwise falls back to the bundled `assets/parser_rules.json`.
 */
object RulesLoader {
    private const val ASSET_FILE = "parser_rules.json"
    private const val OVERRIDE_FILE = "parser_rules_override.json"

    @Volatile
    private var cachedParser: TransactionParser? = null

    fun getParser(context: Context): TransactionParser {
        return cachedParser ?: synchronized(this) {
            cachedParser ?: buildParser(context.applicationContext).also { cachedParser = it }
        }
    }

    fun reload(context: Context): TransactionParser {
        synchronized(this) {
            return buildParser(context.applicationContext).also { cachedParser = it }
        }
    }

    fun saveOverrideJson(context: Context, jsonText: String): Result<Int> {
        return runCatching {
            val parsed = ParserRulesConfig.fromJson(jsonText)
            File(context.filesDir, OVERRIDE_FILE).writeText(jsonText)
            reload(context)
            parsed.bankSmsTemplates.size
        }
    }

    fun clearOverride(context: Context) {
        File(context.filesDir, OVERRIDE_FILE).delete()
        reload(context)
    }

    fun hasOverride(context: Context): Boolean = File(context.filesDir, OVERRIDE_FILE).exists()

    fun readActiveRulesJson(context: Context): String {
        val override = File(context.filesDir, OVERRIDE_FILE)
        return if (override.exists()) {
            override.readText()
        } else {
            context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        }
    }

    private fun buildParser(context: Context): TransactionParser {
        val overrideFile = File(context.filesDir, OVERRIDE_FILE)
        val config = runCatching {
            val jsonText = if (overrideFile.exists()) {
                overrideFile.readText()
            } else {
                context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            }
            ParserRulesConfig.fromJson(jsonText)
        }.getOrElse {
            ParserRulesConfig()
        }
        return TransactionParser(config)
    }
}
