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
    private val sleepingRecordDao: SleepingRecordDao
) : SleepingRecordRepository {
    override fun getSleepingRecordsByBabyIdStream(babyID: Int): Flow<List<SleepingRecord>> =
        sleepingRecordDao.getByBabyID(babyID)

    override suspend fun addSleepingRecord(record: SleepingRecord) =
        sleepingRecordDao.add(record)

    override suspend fun updateSleepingRecord(record: SleepingRecord) =
        sleepingRecordDao.update(record)

    override suspend fun deleteSleepingRecord(record: SleepingRecord) =
        sleepingRecordDao.delete(record)

    override suspend fun deleteByBabyId(babyID: Int) =
        sleepingRecordDao.deleteByBabyId(babyID)
}
