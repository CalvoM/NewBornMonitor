package com.bazeengatech.newbornmonitor

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
import kotlinx.coroutines.flow.firstOrNull

object TimerWidgetHelper {

    fun requestAllTimerWidgetsUpdate(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        listOf(
            FeedingTimerWidgetProvider::class.java,
            SleepingTimerWidgetProvider::class.java
        ).forEach { clazz ->
            val ids = manager.getAppWidgetIds(ComponentName(appContext, clazz))
            if (ids.isNotEmpty()) {
                val intent = Intent(appContext, clazz).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }
        }
    }

    suspend fun resolveWidgetBaby(context: Context, db: NewBornDatabase): Baby? {
        val babies = db.babyDao().getAll().firstOrNull().orEmpty()
        val savedId = ActiveBabyPreferences.getActiveBabyId(context)
        return resolveActiveBaby(babies, savedId)
    }

    fun buildStartServicePendingIntent(
        context: Context,
        requestCode: Int,
        sessionType: TimerSessionType,
        baby: Baby,
        breastSide: BreastSide? = null
    ): PendingIntent {
        val intent = Intent(context, StopWatchService::class.java).apply {
            action = StopWatchService.ACTION_START
            putExtra(StopWatchService.EXTRA_SESSION_TYPE, sessionType.name)
            putExtra(StopWatchService.EXTRA_BABY_ID, baby.id)
            putExtra(StopWatchService.EXTRA_BABY_NAME, baby.name)
            if (breastSide != null) {
                putExtra(StopWatchService.EXTRA_BREAST_SIDE, breastSide.name)
            }
        }
        return PendingIntent.getForegroundService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildServiceActionPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
        asForeground: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, StopWatchService::class.java).apply {
            this.action = action
        }
        return if (asForeground) {
            PendingIntent.getForegroundService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    fun buildOpenTimerPendingIntent(
        context: Context,
        requestCode: Int,
        sessionType: TimerSessionType,
        babyId: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (babyId > 0) {
                val extraKey = if (sessionType == TimerSessionType.FEEDING) {
                    StopWatchService.EXTRA_OPEN_FEEDING_BABY_ID
                } else {
                    StopWatchService.EXTRA_OPEN_SLEEPING_BABY_ID
                }
                putExtra(extraKey, babyId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
