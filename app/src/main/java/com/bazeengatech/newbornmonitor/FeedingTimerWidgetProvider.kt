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
import kotlinx.coroutines.launch

class FeedingTimerWidgetProvider : AppWidgetProvider() {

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
            val lastFeed = baby?.let { db.breastFeedingRecordDao().getLatestForBaby(it.id) }
            val suggestedSide = when (lastFeed?.side) {
                BreastSide.LEFT -> BreastSide.RIGHT
                BreastSide.RIGHT -> BreastSide.LEFT
                null -> BreastSide.LEFT
            }

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_feeding_timer)

                if (session.sessionType == TimerSessionType.FEEDING) {
                    val sideLabel = context.getString(
                        if (session.breastSide == BreastSide.RIGHT) {
                            R.string.side_right_short
                        } else {
                            R.string.side_left_short
                        }
                    )
                    val titlePrefix = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_feed)
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_widget_active_title, titlePrefix, sideLabel)
                    )

                    val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context = context,
                        requestCode = widgetId * 100 + 1,
                        sessionType = TimerSessionType.FEEDING,
                        babyId = session.babyId ?: baby?.id ?: -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_header, openFeedPi)

                    if (session.isRunning) {
                        val baseMs = session.chronometerBaseMs
                            ?: computeChronometerBaseMs(
                                SystemClock.elapsedRealtime(),
                                session.elapsedSeconds * 1000L
                            )
                        views.setTextViewText(
                            R.id.widget_feed_subtitle,
                            context.getString(R.string.timer_running_label)
                        )
                        views.setViewVisibility(R.id.widget_feed_chronometer, View.VISIBLE)
                        views.setChronometer(R.id.widget_feed_chronometer, baseMs, null, true)

                        views.setTextViewText(
                            R.id.widget_feed_primary_btn,
                            context.getString(R.string.timer_pause)
                        )
                        views.setInt(
                            R.id.widget_feed_primary_btn,
                            "setBackgroundResource",
                            R.drawable.widget_feed_button_bg
                        )
                        views.setTextColor(
                            R.id.widget_feed_primary_btn,
                            ContextCompat.getColor(context, R.color.widget_feed_on_accent)
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_feed_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(
                                context,
                                widgetId * 100 + 2,
                                StopWatchService.ACTION_PAUSE
                            )
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                        views.setChronometer(
                            R.id.widget_feed_chronometer,
                            SystemClock.elapsedRealtime(),
                            null,
                            false
                        )
                        views.setTextViewText(
                            R.id.widget_feed_subtitle,
                            context.getString(
                                R.string.timer_paused_format,
                                session.elapsedSeconds.formatTime()
                            )
                        )

                        views.setTextViewText(
                            R.id.widget_feed_primary_btn,
                            context.getString(R.string.timer_resume)
                        )
                        views.setInt(
                            R.id.widget_feed_primary_btn,
                            "setBackgroundResource",
                            R.drawable.widget_feed_button_bg
                        )
                        views.setTextColor(
                            R.id.widget_feed_primary_btn,
                            ContextCompat.getColor(context, R.color.widget_feed_on_accent)
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_feed_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(
                                context,
                                widgetId * 100 + 3,
                                StopWatchService.ACTION_RESUME,
                                asForeground = true
                            )
                        )
                    }

                    views.setViewVisibility(R.id.widget_feed_secondary_btn, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_feed_secondary_btn,
                        context.getString(R.string.timer_stop_short)
                    )
                    views.setInt(
                        R.id.widget_feed_secondary_btn,
                        "setBackgroundResource",
                        R.drawable.widget_stop_button_bg
                    )
                    views.setTextColor(
                        R.id.widget_feed_secondary_btn,
                        ContextCompat.getColor(context, R.color.widget_feed_stop_text)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_feed_secondary_btn,
                        TimerWidgetHelper.buildServiceActionPendingIntent(
                            context,
                            widgetId * 100 + 4,
                            StopWatchService.ACTION_STOP_AND_SAVE
                        )
                    )
                } else if (session.sessionType == TimerSessionType.SLEEPING) {
                    val activeBaby = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_sleep)
                    views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_widget_title_format, baby?.name ?: context.getString(R.string.home_action_feed))
                    )
                    views.setTextViewText(
                        R.id.widget_feed_subtitle,
                        context.getString(R.string.timer_other_sleep_active, activeBaby)
                    )
                    val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context = context,
                        requestCode = widgetId * 100 + 5,
                        sessionType = TimerSessionType.SLEEPING,
                        babyId = session.babyId ?: baby?.id ?: -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_header, openSleepPi)
                    views.setTextViewText(
                        R.id.widget_feed_primary_btn,
                        context.getString(R.string.timer_open_sleep)
                    )
                    views.setInt(
                        R.id.widget_feed_primary_btn,
                        "setBackgroundResource",
                        R.drawable.widget_feed_chip_bg
                    )
                    views.setTextColor(
                        R.id.widget_feed_primary_btn,
                        ContextCompat.getColor(context, R.color.widget_feed_chip_text)
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_primary_btn, openSleepPi)
                    views.setViewVisibility(R.id.widget_feed_secondary_btn, View.GONE)
                } else if (baby == null) {
                    views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_recording_title)
                    )
                    views.setTextViewText(
                        R.id.widget_feed_subtitle,
                        context.getString(R.string.diaper_widget_open_to_setup)
                    )
                    val openPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context,
                        widgetId * 100 + 6,
                        TimerSessionType.FEEDING,
                        -1
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_header, openPi)
                    views.setTextViewText(
                        R.id.widget_feed_primary_btn,
                        context.getString(R.string.diaper_widget_open_app)
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_primary_btn, openPi)
                    views.setViewVisibility(R.id.widget_feed_secondary_btn, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_widget_title_format, baby.name)
                    )
                    val subtitle = if (lastFeed != null) {
                        val lastSideText = context.getString(
                            if (lastFeed.side == BreastSide.LEFT) {
                                R.string.side_left_short
                            } else {
                                R.string.side_right_short
                            }
                        )
                        context.getString(
                            R.string.feed_widget_last_summary,
                            lastSideText,
                            formatTimeAgo(lastFeed.startTime)
                        )
                    } else {
                        context.getString(R.string.home_no_feeds_yet)
                    }
                    views.setTextViewText(R.id.widget_feed_subtitle, subtitle)

                    val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                        context,
                        widgetId * 100 + 7,
                        TimerSessionType.FEEDING,
                        baby.id
                    )
                    views.setOnClickPendingIntent(R.id.widget_feed_header, openFeedPi)

                    val leftSuggested = suggestedSide == BreastSide.LEFT
                    views.setViewVisibility(R.id.widget_feed_secondary_btn, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_feed_primary_btn,
                        context.getString(R.string.side_left_short)
                    )
                    views.setTextViewText(
                        R.id.widget_feed_secondary_btn,
                        context.getString(R.string.side_right_short)
                    )
                    views.setInt(
                        R.id.widget_feed_primary_btn,
                        "setBackgroundResource",
                        if (leftSuggested) R.drawable.widget_feed_button_bg else R.drawable.widget_feed_chip_bg
                    )
                    views.setTextColor(
                        R.id.widget_feed_primary_btn,
                        ContextCompat.getColor(
                            context,
                            if (leftSuggested) R.color.widget_feed_on_accent else R.color.widget_feed_chip_text
                        )
                    )
                    views.setInt(
                        R.id.widget_feed_secondary_btn,
                        "setBackgroundResource",
                        if (!leftSuggested) R.drawable.widget_feed_button_bg else R.drawable.widget_feed_chip_bg
                    )
                    views.setTextColor(
                        R.id.widget_feed_secondary_btn,
                        ContextCompat.getColor(
                            context,
                            if (!leftSuggested) R.color.widget_feed_on_accent else R.color.widget_feed_chip_text
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_feed_primary_btn,
                        TimerWidgetHelper.buildStartServicePendingIntent(
                            context,
                            widgetId * 100 + 8,
                            TimerSessionType.FEEDING,
                            baby,
                            BreastSide.LEFT
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_feed_secondary_btn,
                        TimerWidgetHelper.buildStartServicePendingIntent(
                            context,
                            widgetId * 100 + 9,
                            TimerSessionType.FEEDING,
                            baby,
                            BreastSide.RIGHT
                        )
                    )
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
