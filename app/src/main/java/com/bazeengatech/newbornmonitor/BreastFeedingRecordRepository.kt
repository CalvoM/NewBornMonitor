package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface BreastFeedingRecordRepository {
    fun getBreastFeedingRecordsByBabyIdStream(babyID: Int): Flow<List<BreastFeedingRecord>>
    suspend fun addBreastFeedingRecord(record: BreastFeedingRecord)
    suspend fun updateBreastFeedingRecord(record: BreastFeedingRecord)
    suspend fun deleteBreastFeedingRecord(record: BreastFeedingRecord)
    suspend fun deleteByBabyId(babyID: Int)
}

class OfflineBreastFeedingRecordRepository(
    private val breastFeedingRecordDao: BreastFeedingRecordDao
) : BreastFeedingRecordRepository {
    override fun getBreastFeedingRecordsByBabyIdStream(babyID: Int): Flow<List<BreastFeedingRecord>> =
        breastFeedingRecordDao.getByBabyID(babyID)

    override suspend fun addBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDao.add(record)

    override suspend fun updateBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDao.update(record)

    override suspend fun deleteBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDao.delete(record)

    override suspend fun deleteByBabyId(babyID: Int) =
        breastFeedingRecordDao.deleteByBabyId(babyID)
}
