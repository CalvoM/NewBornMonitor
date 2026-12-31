package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface BottleFeedingRecordRepository {
    fun getBottleRecordsByBabyIdStream(babyId: Int): Flow<List<BottleFeedingRecord>>
    suspend fun addBottleRecord(record: BottleFeedingRecord): Long
    suspend fun updateBottleRecord(record: BottleFeedingRecord)
    suspend fun deleteBottleRecord(record: BottleFeedingRecord)
    suspend fun deleteById(id: Int)
    suspend fun deleteByBabyId(babyId: Int)
}

class OfflineBottleFeedingRecordRepository(
    private val daoProvider: () -> BottleFeedingRecordDao
) : BottleFeedingRecordRepository {
    override fun getBottleRecordsByBabyIdStream(babyId: Int): Flow<List<BottleFeedingRecord>> =
        daoProvider().getByBabyId(babyId)

    override suspend fun addBottleRecord(record: BottleFeedingRecord): Long = daoProvider().add(record)

    override suspend fun updateBottleRecord(record: BottleFeedingRecord) = daoProvider().update(record)

    override suspend fun deleteBottleRecord(record: BottleFeedingRecord) = daoProvider().delete(record)

    override suspend fun deleteById(id: Int) = daoProvider().deleteById(id)

    override suspend fun deleteByBabyId(babyId: Int) = daoProvider().deleteByBabyId(babyId)
}
