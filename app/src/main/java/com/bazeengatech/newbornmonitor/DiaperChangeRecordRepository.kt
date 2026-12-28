package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

interface DiaperChangeRecordRepository {
    fun getDiaperChangesByBabyIdStream(babyId: Int): Flow<List<DiaperChangeRecord>>
    suspend fun getLatestForBaby(babyId: Int): DiaperChangeRecord?
    suspend fun countSince(babyId: Int, startOfDay: LocalDateTime): Int
    suspend fun insertRecord(record: DiaperChangeRecord): Long
    suspend fun updateRecord(record: DiaperChangeRecord)
    suspend fun deleteRecord(record: DiaperChangeRecord)
    suspend fun deleteByBabyId(babyId: Int)
}

class OfflineDiaperChangeRecordRepository(
    private val diaperChangeRecordDaoProvider: () -> DiaperChangeRecordDao
) : DiaperChangeRecordRepository {
    override fun getDiaperChangesByBabyIdStream(babyId: Int): Flow<List<DiaperChangeRecord>> =
        diaperChangeRecordDaoProvider().getByBabyID(babyId)

    override suspend fun getLatestForBaby(babyId: Int): DiaperChangeRecord? =
        diaperChangeRecordDaoProvider().getLatestForBaby(babyId)

    override suspend fun countSince(babyId: Int, startOfDay: LocalDateTime): Int =
        diaperChangeRecordDaoProvider().countSince(babyId, startOfDay)

    override suspend fun insertRecord(record: DiaperChangeRecord): Long =
        diaperChangeRecordDaoProvider().add(record)

    override suspend fun updateRecord(record: DiaperChangeRecord) =
        diaperChangeRecordDaoProvider().update(record)

    override suspend fun deleteRecord(record: DiaperChangeRecord) =
        diaperChangeRecordDaoProvider().delete(record)

    override suspend fun deleteByBabyId(babyId: Int) =
        diaperChangeRecordDaoProvider().deleteByBabyId(babyId)
}
