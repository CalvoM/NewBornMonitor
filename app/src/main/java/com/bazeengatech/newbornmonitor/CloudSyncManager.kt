package com.bazeengatech.newbornmonitor

import android.content.Context
import kotlinx.coroutines.flow.first

class CloudSyncManager(
    private val context: Context,
    private val remoteSyncRepository: RemoteSyncRepository = HttpRemoteSyncRepository(context)
) {
    suspend fun syncAll(babyId: Int): Result<Unit> = runCatching {
        val settings = CloudSyncPreferences.get(context)
        if (!settings.enabled) return Result.success(Unit)
        if (settings.accessToken.isNullOrBlank()) throw IllegalStateException("Sign in before enabling web sync.")

        val database = NewBornDatabase.getDB(context)
        remoteSyncRepository.ensureBaby(babyId).getOrThrow()

        val feeds = database.breastFeedingRecordDao().getByBabyID(babyId).first()
        val sleeps = database.sleepingRecordDao().getByBabyID(babyId).first()
        val milestones = database.milestoneRecordDao().getByBabyID(babyId).first()
        val diapers = database.diaperChangeRecordDao().getByBabyID(babyId).first()
        val bottles = database.bottleFeedingRecordDao().getByBabyId(babyId).first()

        syncMissingLocalRecords(babyId, "feeding", feeds.map { it.id }.toSet())
        syncMissingLocalRecords(babyId, "sleep", sleeps.map { it.id }.toSet())
        syncMissingLocalRecords(babyId, "milestone", milestones.map { it.id }.toSet())
        syncMissingLocalRecords(babyId, "diaper", diapers.map { it.id }.toSet())
        syncMissingLocalRecords(babyId, "bottle", bottles.map { it.id }.toSet())
        feeds.forEach { remoteSyncRepository.uploadFeedingRecord(it).getOrThrow() }
        sleeps.forEach { remoteSyncRepository.uploadSleepingRecord(it).getOrThrow() }
        milestones.forEach { remoteSyncRepository.uploadMilestoneRecord(it).getOrThrow() }
        diapers.forEach { remoteSyncRepository.uploadDiaperRecord(it).getOrThrow() }
        bottles.forEach { remoteSyncRepository.uploadBottleRecord(it).getOrThrow() }

        val remoteFeeds = remoteSyncRepository.fetchFeedingRecords(babyId, null).getOrThrow()
        remoteFeeds.forEach { record ->
            val existing = database.breastFeedingRecordDao().getById(record.id)
            if (existing == null) database.breastFeedingRecordDao().add(record)
            else database.breastFeedingRecordDao().update(record)
        }
        remoteSyncRepository.fetchDeletedRecordIds("feeding", babyId).getOrThrow().forEach { database.breastFeedingRecordDao().deleteById(it) }
        val remoteSleeps = remoteSyncRepository.fetchSleepingRecords(babyId, null).getOrThrow()
        remoteSleeps.forEach { record ->
            val existing = database.sleepingRecordDao().getById(record.id)
            if (existing == null) database.sleepingRecordDao().add(record)
            else database.sleepingRecordDao().update(record)
        }
        remoteSyncRepository.fetchDeletedRecordIds("sleep", babyId).getOrThrow().forEach { database.sleepingRecordDao().deleteById(it) }
        val remoteMilestones = remoteSyncRepository.fetchMilestoneRecords(babyId, null).getOrThrow()
        remoteMilestones.forEach { record ->
            val existing = database.milestoneRecordDao().getById(record.id)
            if (existing == null) database.milestoneRecordDao().add(record)
            else database.milestoneRecordDao().update(record)
        }
        remoteSyncRepository.fetchDeletedRecordIds("milestone", babyId).getOrThrow().forEach { database.milestoneRecordDao().deleteById(it) }
        val remoteDiapers = remoteSyncRepository.fetchDiaperRecords(babyId, null).getOrThrow()
        remoteDiapers.forEach { record ->
            val existing = database.diaperChangeRecordDao().getById(record.id)
            if (existing == null) database.diaperChangeRecordDao().add(record)
            else database.diaperChangeRecordDao().update(record)
        }
        remoteSyncRepository.fetchDeletedRecordIds("diaper", babyId).getOrThrow().forEach { database.diaperChangeRecordDao().deleteById(it) }
        remoteSyncRepository.fetchBottleRecords(babyId).getOrThrow().forEach { record ->
            val existing = database.bottleFeedingRecordDao().getById(record.id)
            if (existing == null) database.bottleFeedingRecordDao().add(record)
            else database.bottleFeedingRecordDao().update(record)
        }
        remoteSyncRepository.fetchDeletedRecordIds("bottle", babyId).getOrThrow().forEach { database.bottleFeedingRecordDao().deleteById(it) }
    }

    private suspend fun syncMissingLocalRecords(babyId: Int, kind: String, localIds: Set<Int>) {
        val previouslySynced = CloudSyncPreferences.syncedRecords(context, babyId, kind)
        previouslySynced.filter { (localId, _) -> localId !in localIds }
            .forEach { (localId, _) -> remoteSyncRepository.deleteRecord(kind, babyId, localId).getOrThrow() }
    }
}
