package com.bazeengatech.newbornmonitor

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.Instant

internal enum class WorkerOutcome {
    SKIP,
    SUCCESS,
    RETRY,
    NEEDS_REAUTH,
    FAILURE
}

internal fun decideBackupWorkerOutcome(
    isConnected: Boolean,
    frequency: BackupFrequency,
    operationResult: DriveOperationResult<DriveFileMetadata>?,
    runAttemptCount: Int,
    maxRetries: Int = GoogleDriveBackupWorker.MAX_RETRIES
): WorkerOutcome {
    if (!isConnected || frequency == BackupFrequency.OFF || operationResult == null) {
        return WorkerOutcome.SKIP
    }
    return when (operationResult) {
        is DriveOperationResult.Success -> WorkerOutcome.SUCCESS
        is DriveOperationResult.NeedsAuthorization -> WorkerOutcome.NEEDS_REAUTH
        is DriveOperationResult.Failure -> {
            val isTransient = isTransientBackupError(operationResult.message)
            if (isTransient && runAttemptCount < maxRetries) {
                WorkerOutcome.RETRY
            } else {
                WorkerOutcome.FAILURE
            }
        }
    }
}

internal fun isTransientBackupError(message: String): Boolean {
    val lower = message.lowercase()
    return lower.contains("network") ||
        lower.contains("timeout") ||
        lower.contains("timed out") ||
        lower.contains("unable to resolve host") ||
        lower.contains("connection") ||
        lower.contains("http 429") ||
        lower.contains("http 500") ||
        lower.contains("http 502") ||
        lower.contains("http 503") ||
        lower.contains("http 504") ||
        lower.contains("temporarily unavailable")
}

class GoogleDriveBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val scheduleState = BackupSchedulePreferences.getState(applicationContext)
        val app = applicationContext as? NewBornMonitorApplication
        val accountManager = app?.container?.googleAccountManager
            ?: GoogleAccountManager(applicationContext)
        accountManager.refreshAccountState()

        val isConnected = accountManager.accountState.value.isConnected
        if (!isConnected || scheduleState.frequency == BackupFrequency.OFF) {
            return Result.success()
        }

        val operationResult = accountManager.backupToGoogleDrive()
        return when (
            decideBackupWorkerOutcome(
                isConnected = isConnected,
                frequency = scheduleState.frequency,
                operationResult = operationResult,
                runAttemptCount = runAttemptCount
            )
        ) {
            WorkerOutcome.SKIP -> Result.success()
            WorkerOutcome.SUCCESS -> {
                val uploaded = (operationResult as DriveOperationResult.Success).value
                val timestampIso = uploaded.modifiedTime ?: Instant.now().toString()
                BackupSchedulePreferences.recordSuccess(applicationContext, timestampIso)
                Result.success()
            }
            WorkerOutcome.NEEDS_REAUTH -> {
                val shouldNotify = !scheduleState.reauthNotified
                if (shouldNotify) {
                    postReauthNotification(applicationContext)
                }
                BackupSchedulePreferences.recordNeedsReauth(
                    applicationContext,
                    markNotified = shouldNotify
                )
                Result.failure()
            }
            WorkerOutcome.RETRY -> Result.retry()
            WorkerOutcome.FAILURE -> {
                val message = (operationResult as DriveOperationResult.Failure).message
                BackupSchedulePreferences.recordFailure(applicationContext, message)
                Result.failure()
            }
        }
    }

    private fun postReauthNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REAUTH_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            context,
            NewBornMonitorApplication.BACKUP_CHANNEL_ID
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.auto_backup_notif_reauth_title))
            .setContentText(context.getString(R.string.auto_backup_notif_reauth_body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(REAUTH_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val MAX_RETRIES = 3
        private const val REAUTH_NOTIFICATION_ID = 4201
    }
}
