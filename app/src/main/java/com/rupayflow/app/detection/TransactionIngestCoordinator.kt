package com.rupayflow.app.detection

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.ParsedTransaction
import com.rupayflow.app.notifications.NotificationHelper
import com.rupayflow.app.overlay.OverlayPromptService

object TransactionIngestCoordinator {

    suspend fun handleParsed(context: Context, parsed: ParsedTransaction, forceOverlayForTest: Boolean = false) {
        val app = context.applicationContext as? RupayFlowApp ?: return
        val result = app.repository.ingestParsedTransaction(parsed, suppressPrompt = false)
        if (!result.shouldPromptUser && !forceOverlayForTest) return

        promptForTransaction(context, result.transaction, result.suggestedCategoryId)
    }

    suspend fun promptForTransaction(
        context: Context,
        txn: TransactionEntity,
        suggestedCategoryId: Long? = null
    ) {
        val app = context.applicationContext as? RupayFlowApp ?: return
        val prefs = app.preferences.current()
        val overlayAllowed = prefs.overlayEnabled && Settings.canDrawOverlays(context)
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val screenUnlocked = !keyguard.isKeyguardLocked

        if (overlayAllowed && screenUnlocked) {
            val intent = Intent(context, OverlayPromptService::class.java).apply {
                putExtra(OverlayPromptService.EXTRA_TXN_ID, txn.id)
                suggestedCategoryId?.let { putExtra(OverlayPromptService.EXTRA_SUGGESTED_CATEGORY_ID, it) }
            }
            val started = runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)

            if (!started) {
                NotificationHelper.showCategorizeFallback(context, txn)
            }
        } else {
            NotificationHelper.showCategorizeFallback(context, txn)
        }
    }
}
