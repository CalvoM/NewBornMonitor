package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface SleepingRecordRepository {
    fun getSleepingRecordsByBabyIdStream(babyID: Int): Flow<List<SleepingRecord>>
    suspend fun addSleepingRecord(record: SleepingRecord): Long
    suspend fun updateSleepingRecord(record: SleepingRecord)
    suspend fun deleteSleepingRecord(record: SleepingRecord)
    suspend fun deleteById(id: Int)
    suspend fun deleteByBabyId(babyID: Int)
}

class OfflineSleepingRecordRepository(
    private val sleepingRecordDaoProvider: () -> SleepingRecordDao
) : SleepingRecordRepository {
    override fun getSleepingRecordsByBabyIdStream(babyID: Int): Flow<List<SleepingRecord>> =
        sleepingRecordDaoProvider().getByBabyID(babyID)

    override suspend fun addSleepingRecord(record: SleepingRecord): Long =
        sleepingRecordDaoProvider().add(record)

    override suspend fun updateSleepingRecord(record: SleepingRecord) =
        sleepingRecordDaoProvider().update(record)

    override suspend fun deleteSleepingRecord(record: SleepingRecord) =
        sleepingRecordDaoProvider().delete(record)

    override suspend fun deleteById(id: Int) =
        sleepingRecordDaoProvider().deleteById(id)

    override suspend fun deleteByBabyId(babyID: Int) =
        sleepingRecordDaoProvider().deleteByBabyId(babyID)
}
