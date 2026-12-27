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
    private val breastFeedingRecordDaoProvider: () -> BreastFeedingRecordDao
) : BreastFeedingRecordRepository {
    override fun getBreastFeedingRecordsByBabyIdStream(babyID: Int): Flow<List<BreastFeedingRecord>> =
        breastFeedingRecordDaoProvider().getByBabyID(babyID)

    override suspend fun addBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDaoProvider().add(record)

    override suspend fun updateBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDaoProvider().update(record)

    override suspend fun deleteBreastFeedingRecord(record: BreastFeedingRecord) =
        breastFeedingRecordDaoProvider().delete(record)

    override suspend fun deleteByBabyId(babyID: Int) =
        breastFeedingRecordDaoProvider().deleteByBabyId(babyID)
}
