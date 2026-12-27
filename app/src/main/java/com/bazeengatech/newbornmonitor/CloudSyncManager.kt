package com.bazeengatech.newbornmonitor

import android.content.Context
import java.time.LocalDateTime

class CloudSyncManager(
    private val context: Context,
    private val remoteSyncRepository: RemoteSyncRepository = HttpRemoteSyncRepository()
) {
    suspend fun syncAll(babyId: Int): Result<Unit> {
        val lastSync = LocalDateTime.now().minusDays(1)
        remoteSyncRepository.fetchSleepingRecords(babyId, lastSync)
        remoteSyncRepository.fetchFeedingRecords(babyId, lastSync)
        remoteSyncRepository.fetchMilestoneRecords(babyId, lastSync)
        return Result.success(Unit)
    }
}
