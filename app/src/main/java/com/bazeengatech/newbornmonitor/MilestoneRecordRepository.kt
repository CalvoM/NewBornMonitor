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
    private val milestoneRecordDaoProvider: () -> MilestoneRecordDao
) : MilestoneRecordRepository {
    override fun getMilestoneRecordsStream(babyId: Int): Flow<List<MilestoneRecord>> =
        milestoneRecordDaoProvider().getByBabyID(babyId)

    override suspend fun insertRecord(record: MilestoneRecord) =
        milestoneRecordDaoProvider().add(record)

    override suspend fun updateRecord(record: MilestoneRecord) =
        milestoneRecordDaoProvider().update(record)

    override suspend fun deleteRecord(record: MilestoneRecord) =
        milestoneRecordDaoProvider().delete(record)

    override suspend fun deleteByBabyId(babyId: Int) =
        milestoneRecordDaoProvider().deleteByBabyId(babyId)
}
