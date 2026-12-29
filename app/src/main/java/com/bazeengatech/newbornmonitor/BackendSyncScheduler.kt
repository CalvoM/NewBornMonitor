package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object BackendSyncScheduler {
    private const val WORK_NAME = "backend_cloud_sync"
    private const val INITIAL_WORK = "backend_cloud_sync_initial"

    fun enqueue(context: Context) {
        if (!CloudSyncPreferences.get(context).enabled) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val oneTime = OneTimeWorkRequestBuilder<BackendSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(INITIAL_WORK, ExistingWorkPolicy.KEEP, oneTime)
        val periodic = PeriodicWorkRequestBuilder<BackendSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, periodic)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(INITIAL_WORK)
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}

class BackendSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = CloudSyncPreferences.get(applicationContext)
        if (!settings.enabled || settings.accessToken.isNullOrBlank()) return Result.success()
        if (HttpRemoteSyncRepository(applicationContext).syncFamilyChildren().isFailure) return Result.retry()
        val babies = NewBornDatabase.getDB(applicationContext).babyDao().getAll().first()
        for (baby in babies) {
            val result = CloudSyncManager(applicationContext).syncAll(baby.id)
            if (result.isFailure) return Result.retry()
        }
        return Result.success()
    }
}
