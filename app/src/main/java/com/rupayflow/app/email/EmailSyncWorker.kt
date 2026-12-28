package com.rupayflow.app.email

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rupayflow.app.RupayFlowApp
import com.rupayflow.app.data.parser.RulesLoader
import com.rupayflow.app.detection.TransactionIngestCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class EmailSyncOutcome(
    val fetched: Int,
    val imported: Int,
    val duplicatesMerged: Int,
    val message: String
)

/**
 * Shared runner used by both periodic WorkManager background sync and manual "Sync now".
 */
object EmailSyncEngine {
    private const val UNIQUE_WORK_NAME = "rupayflow_email_sync_periodic"
    private const val INITIAL_LOOKBACK_DAYS = 14L

    suspend fun runSync(context: Context, isManual: Boolean): Result<EmailSyncOutcome> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext as? RupayFlowApp
                ?: return@withContext Result.failure(IllegalStateException("App unavailable"))
            val store = EmailCredentialsStore(app)
            val settings = store.readSettings()
            if (!settings.enabled && !isManual) {
                return@withContext Result.success(
                    EmailSyncOutcome(0, 0, 0, "Email sync is disabled")
                )
            }
            val config = store.readImapConfig()
                ?: return@withContext Result.failure(IllegalStateException("Email account not configured"))

            val parser = RulesLoader.getParser(app)
            val senderDomains = parser.emailSenderFilters()
            val sinceMs = if (settings.lastSyncMs > 0L) {
                settings.lastSyncMs - 86_400_000L // 1-day overlap (dedup handles overlaps safely)
            } else {
                System.currentTimeMillis() - (INITIAL_LOOKBACK_DAYS * 86_400_000L)
            }

            val fetchResult = ImapClient().fetchBankAlertEmails(
                config = config,
                senderDomains = senderDomains,
                sinceDateMs = sinceMs,
                minExclusiveUid = if (isManual && settings.lastSyncMs == 0L) 0L else settings.lastSeenUid
            )

            fetchResult.fold(
                onSuccess = { fetched ->
                    var imported = 0
                    var merged = 0

                    for (mail in fetched.emails) {
                        val parsed = parser.parseEmail(
                            sender = mail.from,
                            subject = mail.subject,
                            body = mail.body,
                            timestamp = mail.timestamp
                        ) ?: continue

                        val ingest = app.repository.ingestParsedTransaction(
                            parsed = parsed,
                            suppressPrompt = !isManual && (System.currentTimeMillis() - mail.timestamp > 30 * 60_000L)
                        )
                        if (ingest.wasDuplicate) {
                            merged++
                        } else {
                            imported++
                            if (ingest.shouldPromptUser) {
                                TransactionIngestCoordinator.promptForTransaction(
                                    app,
                                    ingest.transaction,
                                    ingest.suggestedCategoryId
                                )
                            }
                        }
                    }

                    val now = System.currentTimeMillis()
                    val summary = when {
                        imported > 0 -> "Added $imported new payment${if (imported == 1) "" else "s"}"
                        merged > 0 -> "Matched $merged existing payment${if (merged == 1) "" else "s"}"
                        else -> "Up to date"
                    }
                    store.updateSyncCursor(now, fetched.highestUid, summary)
                    Result.success(EmailSyncOutcome(fetched.emails.size, imported, merged, summary))
                },
                onFailure = { err ->
                    val safeMsg = err.message?.take(80) ?: "Could not connect to email server"
                    store.updateSyncCursor(settings.lastSyncMs, settings.lastSeenUid, safeMsg)
                    Result.failure(err)
                }
            )
        }

    fun schedulePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<EmailSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}

class EmailSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val outcome = EmailSyncEngine.runSync(applicationContext, isManual = false)
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}
