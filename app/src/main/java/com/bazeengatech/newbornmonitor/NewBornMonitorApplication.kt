package com.bazeengatech.newbornmonitor

import android.app.Application
import android.content.Context

interface AppContainer{
    val babyRepository: BabyRepository
    val sleepingRecordRepository: SleepingRecordRepository
    val breastFeedingRecordRepository: BreastFeedingRecordRepository
}

class AppDataContainer(private val context: Context): AppContainer {
    override val babyRepository: BabyRepository by lazy{
        OfflineBabyRepository(NewBornDatabase.getDB(context).babyDao())
    }
    override val sleepingRecordRepository: SleepingRecordRepository by lazy{
        OfflineSleepingRecordRepository(NewBornDatabase.getDB(context).sleepingRecordDao())
    }
    override val breastFeedingRecordRepository: BreastFeedingRecordRepository by lazy{
        OfflineBreastFeedingRecordRepository(NewBornDatabase.getDB(context).breastFeedingRecordDao())
    }
}

class NewBornMonitorApplication: Application() {
    lateinit var container: AppContainer
    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this)
    }
}