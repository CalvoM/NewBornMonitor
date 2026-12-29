package com.bazeengatech.newbornmonitor

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.content.edit
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
import kotlinx.coroutines.flow.firstOrNull

object TimerWidgetHelper {
    val WIDGET_SIZE_COMPACT = SizeF(140f, 90f)
    val WIDGET_SIZE_MEDIUM = SizeF(210f, 120f)
    val WIDGET_SIZE_WIDE = SizeF(290f, 120f)

    private const val PREFS_PREVIEW_LIMIT = "nursery_widget_preview_prefs"
    private const val KEY_LAST_PREVIEW_PUSH_MS = "last_preview_push_ms"
    private const val PREVIEW_REFRESH_INTERVAL_MS = 12 * 60 * 60 * 1000L

    fun buildResponsiveRemoteViews(
        compact: RemoteViews,
        medium: RemoteViews,
        wide: RemoteViews
    ): RemoteViews = RemoteViews(
        mapOf(
            WIDGET_SIZE_COMPACT to compact,
            WIDGET_SIZE_MEDIUM to medium,
            WIDGET_SIZE_WIDE to wide
        )
    )

    fun setButtonIcon(
        views: RemoteViews,
        viewId: Int,
        @DrawableRes iconRes: Int
    ) {
        views.setTextViewCompoundDrawablesRelative(viewId, iconRes, 0, 0, 0)
    }

    fun progressToPermille(progressFraction: Float?): Int {
        if (progressFraction == null) return 0
        return (progressFraction.coerceIn(0f, 1f) * 1000f).toInt()
    }

    fun formatDiaperHeroCount(todayCount: Int, justLogged: Boolean): String = when {
        justLogged -> "Logged!"
        todayCount <= 0 -> "0 today"
        else -> "$todayCount today"
    }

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

    fun pushGeneratedPreviewsIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_PREVIEW_LIMIT, Context.MODE_PRIVATE)
        val lastPush = prefs.getLong(KEY_LAST_PREVIEW_PUSH_MS, 0L)
        val now = System.currentTimeMillis()
        if (now - lastPush < PREVIEW_REFRESH_INTERVAL_MS) return

        val manager = AppWidgetManager.getInstance(appContext)
        val pkg = appContext.packageName
        runCatching {
            val diaperOk = manager.setWidgetPreview(
                ComponentName(appContext, DiaperChangeWidgetProvider::class.java),
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                RemoteViews(pkg, R.layout.widget_diaper_change_preview)
            )
            val feedOk = manager.setWidgetPreview(
                ComponentName(appContext, FeedingTimerWidgetProvider::class.java),
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                RemoteViews(pkg, R.layout.widget_feeding_timer_preview)
            )
            val sleepOk = manager.setWidgetPreview(
                ComponentName(appContext, SleepingTimerWidgetProvider::class.java),
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                RemoteViews(pkg, R.layout.widget_sleeping_timer_preview)
            )
            if (diaperOk || feedOk || sleepOk) {
                prefs.edit { putLong(KEY_LAST_PREVIEW_PUSH_MS, now) }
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
        breastSide: BreastSide? = null,
        mode: TimerMode? = null,
        targetDurationSeconds: Long? = null
    ): PendingIntent {
        val defaults = TimerDefaultsPreferences.load(context, sessionType)
        val effectiveMode = mode ?: defaults.mode
        val effectiveTargetSeconds = when {
            effectiveMode != TimerMode.COUNTDOWN -> null
            targetDurationSeconds != null && targetDurationSeconds > 0L -> targetDurationSeconds
            else -> defaults.durationMinutes * 60L
        }
        val intent = Intent(context, StopWatchService::class.java).apply {
            action = StopWatchService.ACTION_START
            putExtra(StopWatchService.EXTRA_SESSION_TYPE, sessionType.name)
            putExtra(StopWatchService.EXTRA_BABY_ID, baby.id)
            putExtra(StopWatchService.EXTRA_BABY_NAME, baby.name)
            putExtra(StopWatchService.EXTRA_TIMER_MODE, effectiveMode.name)
            if (effectiveTargetSeconds != null) {
                putExtra(StopWatchService.EXTRA_TARGET_DURATION_SECONDS, effectiveTargetSeconds)
            }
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

    fun buildExtendServicePendingIntent(
        context: Context,
        requestCode: Int,
        extraSeconds: Long = DEFAULT_EXTEND_SECONDS
    ): PendingIntent {
        val intent = Intent(context, StopWatchService::class.java).apply {
            action = StopWatchService.ACTION_EXTEND
            putExtra(StopWatchService.EXTRA_EXTEND_SECONDS, extraSeconds)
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
