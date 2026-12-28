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

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        // On chat apps like WhatsApp, ignore ordinary chat messages (media sends, group chats,
        // friend texts mentioning money) before even running text parsing.
        if (parser.isChatApp(pkg)) {
            val isChatCategory = notification.category == Notification.CATEGORY_MESSAGE ||
                notification.category == Notification.CATEGORY_CALL ||
                notification.category == Notification.CATEGORY_SOCIAL
            val hasMessagingExtras = extras.containsKey(Notification.EXTRA_MESSAGES) ||
                extras.containsKey(Notification.EXTRA_CONVERSATION_TITLE) ||
                extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
            if (isChatCategory || hasMessagingExtras) return
        }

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
