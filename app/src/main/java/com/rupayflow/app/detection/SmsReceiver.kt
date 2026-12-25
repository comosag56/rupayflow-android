package com.rupayflow.app.detection

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.parser.RulesLoader
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.first().originatingAddress.orEmpty()
        val fullBody = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val timestamp = messages.first().timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()

        val parsed = RulesLoader.getParser(context).parseSms(sender, fullBody, timestamp) ?: return
        val pendingResult = goAsync()
        val app = context.applicationContext as? RupayFlowApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        app.applicationScope.launch {
            try {
                TransactionIngestCoordinator.handleParsed(context.applicationContext, parsed)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
