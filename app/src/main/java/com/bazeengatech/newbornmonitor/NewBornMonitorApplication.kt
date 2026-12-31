package com.bazeengatech.newbornmonitor

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

interface AppContainer {
    val babyRepository: BabyRepository
    val sleepingRecordRepository: SleepingRecordRepository
    val breastFeedingRecordRepository: BreastFeedingRecordRepository
    val milestoneRecordRepository: MilestoneRecordRepository
    val diaperChangeRecordRepository: DiaperChangeRecordRepository
    val bottleFeedingRecordRepository: BottleFeedingRecordRepository
    val googleAccountManager: GoogleAccountManager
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
    override val diaperChangeRecordRepository: DiaperChangeRecordRepository by lazy {
        OfflineDiaperChangeRecordRepository { NewBornDatabase.getDB(context).diaperChangeRecordDao() }
    }
    override val bottleFeedingRecordRepository: BottleFeedingRecordRepository by lazy {
        OfflineBottleFeedingRecordRepository { NewBornDatabase.getDB(context).bottleFeedingRecordDao() }
    }
    override val googleAccountManager: GoogleAccountManager by lazy {
        GoogleAccountManager(context)
    }
}

class NewBornMonitorApplication : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this)
        StopWatchService.hydrateFromPrefs(this)
        createNotificationChannel()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { ActivityReminderScheduler.refreshAll(this@NewBornMonitorApplication) }
        }
        TimerWidgetHelper.pushGeneratedPreviewsIfNeeded(this)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            val timerChannel = NotificationChannel(
                TIMER_CHANNEL_ID,
                "Timer Service Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifications for running timer"
            }
            val timerAlertChannel = NotificationChannel(
                TIMER_ALERT_CHANNEL_ID,
                getString(R.string.timer_alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.timer_alert_channel_desc)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            val backupChannel = NotificationChannel(
                BACKUP_CHANNEL_ID,
                getString(R.string.auto_backup_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.auto_backup_notif_channel_desc)
            }
            val activityReminderChannel = NotificationChannel(
                ACTIVITY_REMINDER_CHANNEL_ID,
                getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.reminder_channel_description)
            }
            notificationManager?.createNotificationChannel(timerChannel)
            notificationManager?.createNotificationChannel(timerAlertChannel)
            notificationManager?.createNotificationChannel(backupChannel)
            notificationManager?.createNotificationChannel(activityReminderChannel)
        }
    }

    companion object {
        const val TIMER_CHANNEL_ID = "timer_channel"
        const val TIMER_ALERT_CHANNEL_ID = "timer_complete_channel"
        const val BACKUP_CHANNEL_ID = "backup_alerts_channel"
        const val ACTIVITY_REMINDER_CHANNEL_ID = "activity_reminders"
    }
}
