package com.bazeengatech.newbornmonitor

import java.time.LocalDateTime

interface RemoteSyncRepository {
    suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?): Result<List<SleepingRecord>>
    suspend fun uploadSleepingRecord(record: SleepingRecord): Result<Unit>
    suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?): Result<List<BreastFeedingRecord>>
    suspend fun uploadFeedingRecord(record: BreastFeedingRecord): Result<Unit>
    suspend fun fetchMilestoneRecords(babyId: Int, since: LocalDateTime?): Result<List<MilestoneRecord>>
    suspend fun uploadMilestoneRecord(record: MilestoneRecord): Result<Unit>
}

class HttpRemoteSyncRepository(
    private val baseUrl: String = "https://api.example.com"
) : RemoteSyncRepository {
    override suspend fun fetchSleepingRecords(babyId: Int, since: LocalDateTime?): Result<List<SleepingRecord>> {
        return Result.success(emptyList())
    }

    override suspend fun uploadSleepingRecord(record: SleepingRecord): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun fetchFeedingRecords(babyId: Int, since: LocalDateTime?): Result<List<BreastFeedingRecord>> {
        return Result.success(emptyList())
    }

    override suspend fun uploadFeedingRecord(record: BreastFeedingRecord): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun fetchMilestoneRecords(babyId: Int, since: LocalDateTime?): Result<List<MilestoneRecord>> {
        return Result.success(emptyList())
    }

    override suspend fun uploadMilestoneRecord(record: MilestoneRecord): Result<Unit> {
        return Result.success(Unit)
    }
}
