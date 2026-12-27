package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface BabyRepository {
    fun getAllBabiesStream(): Flow<List<Baby>>
    suspend fun getSingleBabyStream(babyID: Int): Baby?
    suspend fun addBaby(baby: Baby): Long
    suspend fun deleteBaby(baby: Baby)
    suspend fun updateBaby(baby: Baby): Int
}

class OfflineBabyRepository(private val babyDao: BabyDao) : BabyRepository {
    override suspend fun deleteBaby(baby: Baby) = babyDao.delete(baby)
    override suspend fun updateBaby(baby: Baby): Int = babyDao.update(baby)
    override suspend fun addBaby(baby: Baby): Long = babyDao.add(baby)
    override fun getAllBabiesStream(): Flow<List<Baby>> = babyDao.getAll()
    override suspend fun getSingleBabyStream(babyID: Int): Baby? = babyDao.getByID(babyID)
}
