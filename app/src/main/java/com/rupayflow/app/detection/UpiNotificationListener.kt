package com.rupayflow.app.detection

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.parser.RulesLoader
import kotlinx.coroutines.launch

class UpiNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.isOngoing) return
        val pkg = sbn.packageName ?: return
        val parser = RulesLoader.getParser(this)
        if (!parser.isSupportedApp(pkg)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val text = bigText.ifBlank { extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty() }
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val body = listOf(text, subText).filter { it.isNotBlank() }.joinToString(" ")

        val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val parsed = parser.parseNotification(pkg, title, body, timestamp) ?: return

        val app = applicationContext as? RupayFlowApp ?: return
        app.applicationScope.launch {
            TransactionIngestCoordinator.handleParsed(applicationContext, parsed)
        }
    }
}
