package com.bazeengatech.newbornmonitor

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

interface AppContainer {
    val babyRepository: BabyRepository
    val sleepingRecordRepository: SleepingRecordRepository
    val breastFeedingRecordRepository: BreastFeedingRecordRepository
    val milestoneRecordRepository: MilestoneRecordRepository
}

class AppDataContainer(private val context: Context) : AppContainer {
    override val babyRepository: BabyRepository by lazy {
        OfflineBabyRepository { NewBornDatabase.getDB(context).babyDao() }
    }
    override val sleepingRecordRepository: SleepingRecordRepository by lazy {
        OfflineSleepingRecordRepository { NewBornDatabase.getDB(context).sleepingRecordDao() }
    }
    override val breastFeedingRecordRepository: BreastFeedingRecordRepository by lazy {
        OfflineBreastFeedingRecordRepository { NewBornDatabase.getDB(context).breastFeedingRecordDao() }
    }
    override val milestoneRecordRepository: MilestoneRecordRepository by lazy {
        OfflineMilestoneRecordRepository { NewBornDatabase.getDB(context).milestoneRecordDao() }
    }
}

class NewBornMonitorApplication : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TIMER_CHANNEL_ID,
                "Timer Service Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifications for running timer"
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val TIMER_CHANNEL_ID = "timer_channel"
    }
}
