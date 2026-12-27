package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object PeriodicDriveBackupScheduler {
    const val UNIQUE_PERIODIC_WORK_NAME = "periodic_google_drive_backup"
    const val UNIQUE_INITIAL_WORK_NAME = "initial_google_drive_backup"
    private const val BACKOFF_MINUTES = 30L

    fun buildConstraints(wifiOnly: Boolean): Constraints {
        return Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .setRequiresBatteryNotLow(true)
            .build()
    }

    fun buildPeriodicRequest(
        frequency: BackupFrequency,
        wifiOnly: Boolean
    ): PeriodicWorkRequest? {
        val intervalHours = frequency.intervalHours ?: return null
        val flexHours = frequency.flexHours ?: return null
        return PeriodicWorkRequestBuilder<GoogleDriveBackupWorker>(
            intervalHours, TimeUnit.HOURS,
            flexHours, TimeUnit.HOURS
        )
            .setConstraints(buildConstraints(wifiOnly))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
    }

    fun applySchedule(
        context: Context,
        frequency: BackupFrequency,
        wifiOnly: Boolean,
        triggerImmediateIfNeverBackedUp: Boolean = false
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = buildPeriodicRequest(frequency, wifiOnly)
        if (request == null) {
            cancel(context)
            return
        }

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )

        if (triggerImmediateIfNeverBackedUp) {
            val initialRequest = OneTimeWorkRequestBuilder<GoogleDriveBackupWorker>()
                .setConstraints(buildConstraints(wifiOnly))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_INITIAL_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                initialRequest
            )
        }
    }

    fun cancel(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
        workManager.cancelUniqueWork(UNIQUE_INITIAL_WORK_NAME)
    }
}
