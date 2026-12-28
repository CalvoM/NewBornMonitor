package com.bazeengatech.newbornmonitor

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate

class SleepingTimerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return

            StopWatchService.hydrateFromPrefs(context)
            val session = StopWatchService.activeSession.value
            val db = NewBornDatabase.getDB(context)
            val baby = TimerWidgetHelper.resolveWidgetBaby(context, db)
            val today = LocalDate.now()
            val todaySleepMillis = baby?.let { b ->
                val sleeps = db.sleepingRecordDao().getByBabyID(b.id).firstOrNull().orEmpty()
                sleeps
                    .filter { it.startTime.toLocalDate() == today && it.id.toLong() != session.recordId }
                    .sumOf { Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L) }
            } ?: 0L

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_sleeping_timer)

                if (session.sessionType == TimerSessionType.SLEEPING) {
                    val titlePrefix = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_sleep)
                    views.setTextViewText(
                        R.id.widget_sleep_title,
                        context.getString(R.string.sleep_widget_active_title, titlePrefix)
                    )

                    val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context = context,
                        requestCode = widgetId * 100 + 1,
                        sessionType = TimerSessionType.SLEEPING,
                        babyId = session.babyId ?: baby?.id ?: -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_header, openSleepPi)

                    if (session.isRunning) {
                        val baseMs = session.chronometerBaseMs
                            ?: computeChronometerBaseMs(
                                SystemClock.elapsedRealtime(),
                                session.elapsedSeconds * 1000L
                            )
                        views.setTextViewText(
                            R.id.widget_sleep_subtitle,
                            context.getString(R.string.timer_running_label)
                        )
                        views.setViewVisibility(R.id.widget_sleep_chronometer, View.VISIBLE)
                        views.setChronometer(R.id.widget_sleep_chronometer, baseMs, null, true)

                        views.setTextViewText(
                            R.id.widget_sleep_primary_btn,
                            context.getString(R.string.timer_pause)
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_sleep_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(
                                context,
                                widgetId * 100 + 2,
                                StopWatchService.ACTION_PAUSE
                            )
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                        views.setChronometer(
                            R.id.widget_sleep_chronometer,
                            SystemClock.elapsedRealtime(),
                            null,
                            false
                        )
                        views.setTextViewText(
                            R.id.widget_sleep_subtitle,
                            context.getString(
                                R.string.timer_paused_format,
                                session.elapsedSeconds.formatTime()
                            )
                        )
                        views.setTextViewText(
                            R.id.widget_sleep_primary_btn,
                            context.getString(R.string.timer_resume)
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_sleep_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(
                                context,
                                widgetId * 100 + 3,
                                StopWatchService.ACTION_RESUME,
                                asForeground = true
                            )
                        )
                    }

                    views.setInt(
                        R.id.widget_sleep_primary_btn,
                        "setBackgroundResource",
                        R.drawable.widget_sleep_button_bg
                    )
                    views.setTextColor(
                        R.id.widget_sleep_primary_btn,
                        ContextCompat.getColor(context, R.color.widget_sleep_on_accent)
                    )
                    views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.VISIBLE)
                    views.setOnClickPendingIntent(
                        R.id.widget_sleep_secondary_btn,
                        TimerWidgetHelper.buildServiceActionPendingIntent(
                            context,
                            widgetId * 100 + 4,
                            StopWatchService.ACTION_STOP_AND_SAVE
                        )
                    )
                } else if (session.sessionType == TimerSessionType.FEEDING) {
                    val activeBaby = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_feed)
                    views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_sleep_title,
                        context.getString(R.string.sleep_widget_title_format, baby?.name ?: context.getString(R.string.home_action_sleep))
                    )
                    views.setTextViewText(
                        R.id.widget_sleep_subtitle,
                        context.getString(R.string.timer_other_feed_active, activeBaby)
                    )
                    val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context = context,
                        requestCode = widgetId * 100 + 5,
                        sessionType = TimerSessionType.FEEDING,
                        babyId = session.babyId ?: baby?.id ?: -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_header, openFeedPi)
                    views.setTextViewText(
                        R.id.widget_sleep_primary_btn,
                        context.getString(R.string.timer_open_feed)
                    )
                    views.setInt(
                        R.id.widget_sleep_primary_btn,
                        "setBackgroundResource",
                        R.drawable.widget_sleep_chip_bg
                    )
                    views.setTextColor(
                        R.id.widget_sleep_primary_btn,
                        ContextCompat.getColor(context, R.color.widget_sleep_chip_text)
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_primary_btn, openFeedPi)
                    views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
                } else if (baby == null) {
                    views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_sleep_title,
                        context.getString(R.string.sleep_recording_title)
                    )
                    views.setTextViewText(
                        R.id.widget_sleep_subtitle,
                        context.getString(R.string.diaper_widget_open_to_setup)
                    )
                    val openPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context,
                        widgetId * 100 + 6,
                        TimerSessionType.SLEEPING,
                        -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_header, openPi)
                    views.setTextViewText(
                        R.id.widget_sleep_primary_btn,
                        context.getString(R.string.diaper_widget_open_app)
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_primary_btn, openPi)
                    views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_sleep_title,
                        context.getString(R.string.sleep_widget_title_format, baby.name)
                    )
                    views.setTextViewText(
                        R.id.widget_sleep_subtitle,
                        context.getString(
                            R.string.sleep_widget_today_summary,
                            formatCompactDuration(Duration.ofMillis(todaySleepMillis))
                        )
                    )
                    val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context,
                        widgetId * 100 + 7,
                        TimerSessionType.SLEEPING,
                        baby.id
                    )
                    views.setOnClickPendingIntent(R.id.widget_sleep_header, openSleepPi)
                    views.setTextViewText(
                        R.id.widget_sleep_primary_btn,
                        context.getString(R.string.start_sleep)
                    )
                    views.setInt(
                        R.id.widget_sleep_primary_btn,
                        "setBackgroundResource",
                        R.drawable.widget_sleep_button_bg
                    )
                    views.setTextColor(
                        R.id.widget_sleep_primary_btn,
                        ContextCompat.getColor(context, R.color.widget_sleep_on_accent)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_sleep_primary_btn,
                        TimerWidgetHelper.buildStartServicePendingIntent(
                            context,
                            widgetId * 100 + 8,
                            TimerSessionType.SLEEPING,
                            baby
                        )
                    )
                    views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
