package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface MilestoneRecordRepository {
    fun getMilestoneRecordsStream(babyId: Int): Flow<List<MilestoneRecord>>
    suspend fun insertRecord(record: MilestoneRecord)
    suspend fun updateRecord(record: MilestoneRecord)
    suspend fun deleteRecord(record: MilestoneRecord)
    suspend fun deleteByBabyId(babyId: Int)
}

class OfflineMilestoneRecordRepository(
    private val milestoneRecordDao: MilestoneRecordDao
) : MilestoneRecordRepository {
    override fun getMilestoneRecordsStream(babyId: Int): Flow<List<MilestoneRecord>> =
        milestoneRecordDao.getByBabyID(babyId)

    override suspend fun insertRecord(record: MilestoneRecord) =
        milestoneRecordDao.add(record)

    override suspend fun updateRecord(record: MilestoneRecord) =
        milestoneRecordDao.update(record)

    override suspend fun deleteRecord(record: MilestoneRecord) =
        milestoneRecordDao.delete(record)

    override suspend fun deleteByBabyId(babyId: Int) =
        milestoneRecordDao.deleteByBabyId(babyId)
}
