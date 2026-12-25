package com.rupayflow.app.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rupayflow.app.MainActivity
import com.rupayflow.app.R
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.detection.NotificationActionReceiver
import com.rupayflow.app.domain.model.TransactionType
import com.rupayflow.app.util.CurrencyFormatter

object NotificationHelper {
    const val CHANNEL_FGS_OVERLAY = "rupayflow_fgs_overlay"
    const val CHANNEL_TXN_ALERT = "rupayflow_txn_alert"
    const val CHANNEL_BUDGET_ALERT = "rupayflow_budget_alert"

    const val FGS_OVERLAY_NOTIFICATION_ID = 4101
    private const val BUDGET_ALERT_BASE_ID = 5000
    private const val TXN_ALERT_BASE_ID = 6000

    const val EXTRA_TXN_ID = "extra_txn_id"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val overlayChannel = NotificationChannel(
            CHANNEL_FGS_OVERLAY,
            context.getString(R.string.fgs_overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = context.getString(R.string.fgs_overlay_channel_desc)
            setShowBadge(false)
        }

        val txnChannel = NotificationChannel(
            CHANNEL_TXN_ALERT,
            context.getString(R.string.txn_alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.txn_alert_channel_desc)
            enableVibration(true)
        }

        val budgetChannel = NotificationChannel(
            CHANNEL_BUDGET_ALERT,
            context.getString(R.string.budget_alert_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.budget_alert_channel_desc)
        }

        manager.createNotificationChannels(listOf(overlayChannel, txnChannel, budgetChannel))
    }

    fun buildOverlayForegroundNotification(context: Context, subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_FGS_OVERLAY)
            .setSmallIcon(R.drawable.ic_notification_rupee)
            .setContentTitle("RupayFlow prompt active")
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    fun showCategorizeFallback(context: Context, txn: TransactionEntity) {
        if (!canPostNotifications(context)) return

        val amountStr = CurrencyFormatter.formatInr(txn.amountPaise)
        val verb = if (txn.type == TransactionType.CREDIT) "Received" else "Paid"

        val openIntent = PendingIntent.getActivity(
            context,
            (txn.id and 0x7FFF).toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_TXN_ID, txn.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val transferIntent = PendingIntent.getBroadcast(
            context,
            ((txn.id and 0x3FFF).toInt()) + 10_000,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_TRANSFER
                putExtra(NotificationActionReceiver.EXTRA_TXN_ID, txn.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val ignoreIntent = PendingIntent.getBroadcast(
            context,
            ((txn.id and 0x3FFF).toInt()) + 20_000,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_IGNORE
                putExtra(NotificationActionReceiver.EXTRA_TXN_ID, txn.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_TXN_ALERT)
            .setSmallIcon(R.drawable.ic_notification_rupee)
            .setContentTitle("$verb $amountStr · ${txn.merchant}")
            .setContentText("Tap to pick a category or mark as transfer.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .addAction(0, "Categorize", openIntent)
            .addAction(0, "Transfer", transferIntent)
            .addAction(0, "Ignore", ignoreIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                TXN_ALERT_BASE_ID + (txn.id and 0x3FF).toInt(),
                notification
            )
        }
    }

    fun cancelTxnAlert(context: Context, txnId: Long) {
        NotificationManagerCompat.from(context).cancel(
            TXN_ALERT_BASE_ID + (txnId and 0x3FF).toInt()
        )
    }

    fun showBudgetAlert(context: Context, message: String) {
        if (!canPostNotifications(context)) return
        val openIntent = PendingIntent.getActivity(
            context,
            BUDGET_ALERT_BASE_ID,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERT)
            .setSmallIcon(R.drawable.ic_notification_rupee)
            .setContentTitle("Budget Alert")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                BUDGET_ALERT_BASE_ID + (message.hashCode() and 0xFF),
                notification
            )
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
