package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface SleepingRecordRepository {
    fun getSleepingRecordsByBabyIdStream(babyID: Int): Flow<List<SleepingRecord>>
    suspend fun addSleepingRecord(record: SleepingRecord)
    suspend fun updateSleepingRecord(record: SleepingRecord)
    suspend fun deleteSleepingRecord(record: SleepingRecord)
    suspend fun deleteByBabyId(babyID: Int)
}

class OfflineSleepingRecordRepository(
    private val sleepingRecordDaoProvider: () -> SleepingRecordDao
) : SleepingRecordRepository {
    override fun getSleepingRecordsByBabyIdStream(babyID: Int): Flow<List<SleepingRecord>> =
        sleepingRecordDaoProvider().getByBabyID(babyID)

    override suspend fun addSleepingRecord(record: SleepingRecord) =
        sleepingRecordDaoProvider().add(record)

    override suspend fun updateSleepingRecord(record: SleepingRecord) =
        sleepingRecordDaoProvider().update(record)

    override suspend fun deleteSleepingRecord(record: SleepingRecord) =
        sleepingRecordDaoProvider().delete(record)

    override suspend fun deleteByBabyId(babyID: Int) =
        sleepingRecordDaoProvider().deleteByBabyId(babyID)
}
