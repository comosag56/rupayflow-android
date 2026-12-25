package com.rupayflow.app.detection

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.notifications.NotificationHelper
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val txnId = intent.getLongExtra(EXTRA_TXN_ID, -1L)
        if (txnId <= 0L) return

        val app = context.applicationContext as? RupayFlowApp ?: return
        val pendingResult = goAsync()

        app.applicationScope.launch {
            try {
                when (intent.action) {
                    ACTION_MARK_TRANSFER -> app.repository.markAsTransfer(txnId)
                    ACTION_IGNORE -> app.repository.markIgnored(txnId)
                }
                NotificationHelper.cancelTxnAlert(context, txnId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_TRANSFER = "com.rupayflow.app.ACTION_MARK_TRANSFER"
        const val ACTION_IGNORE = "com.rupayflow.app.ACTION_IGNORE"
        const val EXTRA_TXN_ID = "extra_txn_id"
    }
}
