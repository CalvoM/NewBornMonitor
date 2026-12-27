package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow

interface BabyRepository {
    fun getAllBabiesStream(): Flow<List<Baby>>
    suspend fun getSingleBabyStream(babyID: Int): Baby?
    suspend fun addBaby(baby: Baby): Long
    suspend fun deleteBaby(baby: Baby)
    suspend fun updateBaby(baby: Baby): Int
}

class OfflineBabyRepository(private val babyDaoProvider: () -> BabyDao) : BabyRepository {
    override suspend fun deleteBaby(baby: Baby) = babyDaoProvider().delete(baby)
    override suspend fun updateBaby(baby: Baby): Int = babyDaoProvider().update(baby)
    override suspend fun addBaby(baby: Baby): Long = babyDaoProvider().add(baby)
    override fun getAllBabiesStream(): Flow<List<Baby>> = babyDaoProvider().getAll()
    override suspend fun getSingleBabyStream(babyID: Int): Baby? = babyDaoProvider().getByID(babyID)
}
