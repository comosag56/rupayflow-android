package com.rupayflow.app.data.parser

import android.content.Context
import com.rupayflow.app.domain.parser.ParserRulesConfig
import com.rupayflow.app.domain.parser.TransactionParser

/**
 * Loads bundled transaction parsing rules from `assets/parser_rules.json`.
 */
object RulesLoader {
    private const val ASSET_FILE = "parser_rules.json"

    @Volatile
    private var cachedParser: TransactionParser? = null

    fun getParser(context: Context): TransactionParser {
        return cachedParser ?: synchronized(this) {
            cachedParser ?: buildParser(context.applicationContext).also { cachedParser = it }
        }
    }

    private fun buildParser(context: Context): TransactionParser {
        val config = runCatching {
            val jsonText = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            ParserRulesConfig.fromJson(jsonText)
        }.getOrElse {
            ParserRulesConfig()
        }
        return TransactionParser(config)
    }
}
