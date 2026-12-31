package com.bazeengatech.newbornmonitor

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class ActivityReminderType(val key: String, val defaultHours: Int) {
    FEED("feed", 3),
    SLEEP("sleep", 1),
    DIAPER("diaper", 3)
}

data class ActivityReminderSetting(val enabled: Boolean, val intervalHours: Int)

object ActivityReminderPreferences {
    private const val PREFS_NAME = "activity_reminder_preferences"

    fun get(context: Context, babyId: Int, type: ActivityReminderType): ActivityReminderSetting {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefix = "baby_${babyId}_${type.key}_"
        return ActivityReminderSetting(
            enabled = prefs.getBoolean(prefix + "enabled", true),
            intervalHours = prefs.getInt(prefix + "hours", type.defaultHours).coerceIn(1, 24)
        )
    }

    fun set(context: Context, babyId: Int, type: ActivityReminderType, setting: ActivityReminderSetting) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefix = "baby_${babyId}_${type.key}_"
        prefs.edit()
            .putBoolean(prefix + "enabled", setting.enabled)
            .putInt(prefix + "hours", setting.intervalHours.coerceIn(1, 24))
            .apply()
    }

    fun wasNotified(context: Context, babyId: Int, type: ActivityReminderType, eventTime: LocalDateTime): Boolean {
        val key = "baby_${babyId}_${type.key}_notified_event"
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(key, null) == eventTime.toString()
    }

    fun markNotified(context: Context, babyId: Int, type: ActivityReminderType, eventTime: LocalDateTime) {
        val key = "baby_${babyId}_${type.key}_notified_event"
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(key, eventTime.toString()).commit()
    }
}

object ActivityReminderScheduler {
    private const val UNIQUE_WORK_PREFIX = "activity_reminder_"

    fun reschedule(context: Context, babyId: Int, type: ActivityReminderType, eventTime: LocalDateTime?) {
        val appContext = context.applicationContext
        val workManager = WorkManager.getInstance(appContext)
        val uniqueName = uniqueWorkName(babyId, type)
        workManager.cancelUniqueWork(uniqueName)
        if (eventTime == null) return

        val setting = ActivityReminderPreferences.get(appContext, babyId, type)
        if (!setting.enabled || ActivityReminderPreferences.wasNotified(appContext, babyId, type, eventTime)) return
        val dueAt = eventTime.plusHours(setting.intervalHours.toLong())
        val delayMillis = Duration.between(LocalDateTime.now(), dueAt).toMillis().coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ActivityReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                androidx.work.workDataOf(
                    ActivityReminderWorker.KEY_BABY_ID to babyId,
                    ActivityReminderWorker.KEY_TYPE to type.key,
                    ActivityReminderWorker.KEY_EVENT_TIME to eventTime.toString()
                )
            )
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun refreshForBaby(context: Context, babyId: Int) {
        val db = NewBornDatabase.getDB(context)
        val feedAt = maxOf(
            db.breastFeedingRecordDao().getByBabyID(babyId).first().maxOfOrNull { it.startTime } ?: LocalDateTime.MIN,
            db.bottleFeedingRecordDao().getByBabyId(babyId).first().maxOfOrNull { it.recordedAt } ?: LocalDateTime.MIN
        ).takeUnless { it == LocalDateTime.MIN }
        val latestSleep = db.sleepingRecordDao().getByBabyID(babyId).first().maxByOrNull { it.startTime }
        val sleepAt = latestSleep?.takeIf { it.stopTime.isAfter(it.startTime) }?.stopTime
        val diaperAt = db.diaperChangeRecordDao().getLatestForBaby(babyId)?.recordedAt
        val activeSession = StopWatchService.activeSession.value
        val feedActive = activeSession.hasActiveSession && activeSession.babyId == babyId &&
            activeSession.sessionType == TimerSessionType.FEEDING
        val sleepActive = activeSession.hasActiveSession && activeSession.babyId == babyId &&
            activeSession.sessionType == TimerSessionType.SLEEPING
        reschedule(context, babyId, ActivityReminderType.FEED, feedAt.takeUnless { feedActive })
        reschedule(context, babyId, ActivityReminderType.SLEEP, sleepAt.takeUnless { sleepActive })
        reschedule(context, babyId, ActivityReminderType.DIAPER, diaperAt)
    }

    suspend fun refreshAll(context: Context) {
        val babies = NewBornDatabase.getDB(context).babyDao().getAll().first()
        babies.forEach { refreshForBaby(context, it.id) }
    }

    fun uniqueWorkName(babyId: Int, type: ActivityReminderType) = "$UNIQUE_WORK_PREFIX${babyId}_${type.key}"
}

class ActivityReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val babyId = inputData.getInt(KEY_BABY_ID, -1)
        val type = ActivityReminderType.entries.firstOrNull { it.key == inputData.getString(KEY_TYPE) }
            ?: return Result.failure()
        val expectedEventTime = inputData.getString(KEY_EVENT_TIME)?.let {
            runCatching { LocalDateTime.parse(it) }.getOrNull()
        }
        if (babyId < 0 || expectedEventTime == null) return Result.failure()

        val db = NewBornDatabase.getDB(applicationContext)
        val baby = db.babyDao().getByID(babyId) ?: return Result.success()
        val latestEvent = when (type) {
            ActivityReminderType.FEED -> maxOf(
                db.breastFeedingRecordDao().getByBabyID(babyId).first().maxOfOrNull { it.startTime } ?: LocalDateTime.MIN,
                db.bottleFeedingRecordDao().getByBabyId(babyId).first().maxOfOrNull { it.recordedAt } ?: LocalDateTime.MIN
            ).takeUnless { it == LocalDateTime.MIN }
            ActivityReminderType.SLEEP -> db.sleepingRecordDao().getByBabyID(babyId).first()
                .maxByOrNull { it.startTime }
                ?.takeIf { it.stopTime.isAfter(it.startTime) }
                ?.stopTime
            ActivityReminderType.DIAPER -> db.diaperChangeRecordDao().getLatestForBaby(babyId)?.recordedAt
        } ?: return Result.success()

        if (latestEvent != expectedEventTime) {
            ActivityReminderScheduler.reschedule(applicationContext, babyId, type, latestEvent)
            return Result.success()
        }
        val setting = ActivityReminderPreferences.get(applicationContext, babyId, type)
        if (!setting.enabled) return Result.success()
        val activeSession = StopWatchService.activeSession.value
        if (activeSession.hasActiveSession && activeSession.babyId == babyId &&
            ((type == ActivityReminderType.FEED && activeSession.sessionType == TimerSessionType.FEEDING) ||
                (type == ActivityReminderType.SLEEP && activeSession.sessionType == TimerSessionType.SLEEPING))
        ) return Result.success()
        val dueAt = latestEvent.plusHours(setting.intervalHours.toLong())
        if (LocalDateTime.now().isBefore(dueAt)) {
            ActivityReminderScheduler.reschedule(applicationContext, babyId, type, latestEvent)
            return Result.success()
        }
        if (postReminder(babyId, baby.name, type, formatTimeAgo(latestEvent))) {
            ActivityReminderPreferences.markNotified(applicationContext, babyId, type, latestEvent)
        }
        return Result.success()
    }

    private fun postReminder(babyId: Int, babyName: String, type: ActivityReminderType, elapsed: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val title = when (type) {
            ActivityReminderType.FEED -> applicationContext.getString(R.string.reminder_feed_title, babyName)
            ActivityReminderType.SLEEP -> applicationContext.getString(R.string.reminder_sleep_title, babyName)
            ActivityReminderType.DIAPER -> applicationContext.getString(R.string.reminder_diaper_title, babyName)
        }
        val activity = when (type) {
            ActivityReminderType.FEED -> applicationContext.getString(R.string.reminder_feed_activity)
            ActivityReminderType.SLEEP -> applicationContext.getString(R.string.reminder_sleep_activity)
            ActivityReminderType.DIAPER -> applicationContext.getString(R.string.reminder_diaper_activity)
        }
        val body = applicationContext.getString(R.string.reminder_body, activity, elapsed)
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val notificationId = babyId * 31 + type.ordinal + 7400
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, NewBornMonitorApplication.ACTIVITY_REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    companion object {
        const val KEY_BABY_ID = "baby_id"
        const val KEY_TYPE = "type"
        const val KEY_EVENT_TIME = "event_time"
    }
}
