package com.bazeengatech.newbornmonitor

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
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
            val defaults = TimerDefaultsPreferences.load(context, TimerSessionType.SLEEPING)
            val today = LocalDate.now()
            val todaySleepMillis = baby?.let { b ->
                val sleeps = db.sleepingRecordDao().getByBabyID(b.id).firstOrNull().orEmpty()
                sleeps
                    .filter { it.startTime.toLocalDate() == today && it.id.toLong() != session.recordId }
                    .sumOf { Duration.between(it.startTime, it.stopTime).toMillis().coerceAtLeast(0L) }
            } ?: 0L

            for (widgetId in appWidgetIds) {
                val compact = bindLayout(context, R.layout.widget_sleeping_timer_compact, widgetId, session, baby, defaults, todaySleepMillis, isCompact = true)
                val medium = bindLayout(context, R.layout.widget_sleeping_timer, widgetId, session, baby, defaults, todaySleepMillis, isCompact = false)
                val wide = bindLayout(context, R.layout.widget_sleeping_timer_wide, widgetId, session, baby, defaults, todaySleepMillis, isCompact = false)
                appWidgetManager.updateAppWidget(
                    widgetId,
                    TimerWidgetHelper.buildResponsiveRemoteViews(compact, medium, wide)
                )
            }
        }

        private fun bindLayout(
            context: Context,
            @LayoutRes layoutRes: Int,
            widgetId: Int,
            session: ActiveTimerSnapshot,
            baby: Baby?,
            defaults: TimerDefaultConfig,
            todaySleepMillis: Long,
            isCompact: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutRes)

            if (session.sessionType == TimerSessionType.SLEEPING) {
                val titlePrefix = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_sleep)
                val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                    context = context,
                    requestCode = widgetId * 100 + 1,
                    sessionType = TimerSessionType.SLEEPING,
                    babyId = session.babyId ?: baby?.id ?: -1
                )
                views.setOnClickPendingIntent(R.id.widget_sleep_header, openSleepPi)

                if (!isCompact) {
                    views.setTextViewText(R.id.widget_sleep_title, context.getString(R.string.sleep_widget_active_title, titlePrefix))
                    if (session.isCountdown) {
                        views.setViewVisibility(R.id.widget_sleep_progress, View.VISIBLE)
                        views.setProgressBar(
                            R.id.widget_sleep_progress,
                            1000,
                            TimerWidgetHelper.progressToPermille(session.progressFraction),
                            false
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_sleep_progress, View.GONE)
                    }
                }

                when {
                    session.isCompleted -> {
                        views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                        views.setChronometerCountDown(R.id.widget_sleep_chronometer, false)
                        views.setChronometer(R.id.widget_sleep_chronometer, SystemClock.elapsedRealtime(), null, false)
                        views.setViewVisibility(R.id.widget_sleep_hero_text, View.VISIBLE)
                        views.setTextViewText(R.id.widget_sleep_hero_text, context.getString(R.string.timer_times_up))
                        if (!isCompact) {
                            views.setTextViewText(
                                R.id.widget_sleep_subtitle,
                                context.getString(
                                    R.string.timer_widget_countdown_subtitle,
                                    formatDurationPreset(((session.targetDurationSeconds ?: 0L) / 60L).toInt())
                                )
                            )
                            views.setTextViewText(R.id.widget_sleep_status_pill, context.getString(R.string.widget_status_done))
                            views.setInt(R.id.widget_sleep_status_pill, "setBackgroundResource", R.drawable.widget_done_pill_bg)
                            views.setTextColor(R.id.widget_sleep_status_pill, ContextCompat.getColor(context, R.color.widget_sleep_done_text))
                        }
                        views.setTextViewText(
                            R.id.widget_sleep_primary_btn,
                            context.getString(if (isCompact) R.string.timer_extend_5m_short else R.string.timer_extend_5m)
                        )
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, if (isCompact) 0 else R.drawable.ic_widget_sleep_add)
                        views.setOnClickPendingIntent(
                            R.id.widget_sleep_primary_btn,
                            TimerWidgetHelper.buildExtendServicePendingIntent(context, widgetId * 100 + 10)
                        )
                    }
                    session.isRunning -> {
                        val baseMs = session.chronometerBaseMs
                            ?: if (session.isCountdown && session.remainingSeconds != null) {
                                computeCountdownChronometerBaseMs(SystemClock.elapsedRealtime(), session.remainingSeconds!! * 1000L)
                            } else {
                                computeChronometerBaseMs(SystemClock.elapsedRealtime(), session.elapsedSeconds * 1000L)
                            }
                        views.setViewVisibility(R.id.widget_sleep_hero_text, View.GONE)
                        views.setViewVisibility(R.id.widget_sleep_chronometer, View.VISIBLE)
                        views.setChronometerCountDown(R.id.widget_sleep_chronometer, session.isCountdown)
                        views.setChronometer(R.id.widget_sleep_chronometer, baseMs, null, true)
                        if (!isCompact) {
                            val sub = if (session.isCountdown && session.targetDurationSeconds != null) {
                                context.getString(
                                    R.string.timer_widget_countdown_subtitle,
                                    formatDurationPreset((session.targetDurationSeconds!! / 60L).toInt())
                                )
                            } else {
                                context.getString(R.string.timer_running_label)
                            }
                            views.setTextViewText(R.id.widget_sleep_subtitle, sub)
                            views.setTextViewText(R.id.widget_sleep_status_pill, context.getString(R.string.widget_status_live))
                            views.setInt(R.id.widget_sleep_status_pill, "setBackgroundResource", R.drawable.widget_sleep_pill_bg)
                            views.setTextColor(R.id.widget_sleep_status_pill, ContextCompat.getColor(context, R.color.widget_sleep_chip_text))
                        }
                        views.setTextViewText(R.id.widget_sleep_primary_btn, context.getString(R.string.timer_pause))
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, if (isCompact) 0 else R.drawable.ic_widget_sleep_pause)
                        views.setOnClickPendingIntent(
                            R.id.widget_sleep_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(context, widgetId * 100 + 2, StopWatchService.ACTION_PAUSE)
                        )
                    }
                    else -> {
                        views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                        views.setChronometerCountDown(R.id.widget_sleep_chronometer, false)
                        views.setChronometer(R.id.widget_sleep_chronometer, SystemClock.elapsedRealtime(), null, false)
                        views.setViewVisibility(R.id.widget_sleep_hero_text, View.VISIBLE)
                        views.setTextViewText(R.id.widget_sleep_hero_text, session.displaySeconds.formatTime())
                        if (!isCompact) {
                            val sub = if (session.isCountdown && session.remainingSeconds != null) {
                                context.getString(R.string.timer_paused_left_format, session.remainingSeconds!!.formatTime())
                            } else {
                                context.getString(R.string.timer_paused_format, session.elapsedSeconds.formatTime())
                            }
                            views.setTextViewText(R.id.widget_sleep_subtitle, sub)
                            views.setTextViewText(R.id.widget_sleep_status_pill, context.getString(R.string.widget_status_paused))
                            views.setInt(R.id.widget_sleep_status_pill, "setBackgroundResource", R.drawable.widget_sleep_pill_bg)
                            views.setTextColor(R.id.widget_sleep_status_pill, ContextCompat.getColor(context, R.color.widget_sleep_chip_text))
                        }
                        views.setTextViewText(R.id.widget_sleep_primary_btn, context.getString(R.string.timer_resume))
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, if (isCompact) 0 else R.drawable.ic_widget_sleep_play)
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
                }

                views.setInt(R.id.widget_sleep_primary_btn, "setBackgroundResource", R.drawable.widget_sleep_button_bg)
                views.setTextColor(R.id.widget_sleep_primary_btn, ContextCompat.getColor(context, R.color.widget_sleep_on_accent))
                views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.VISIBLE)
                if (!isCompact) {
                    views.setTextViewText(R.id.widget_sleep_secondary_btn, context.getString(R.string.timer_stop_short))
                    TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_secondary_btn, R.drawable.ic_widget_stop)
                }
                views.setOnClickPendingIntent(
                    R.id.widget_sleep_secondary_btn,
                    TimerWidgetHelper.buildServiceActionPendingIntent(context, widgetId * 100 + 4, StopWatchService.ACTION_STOP_AND_SAVE)
                )
            } else if (session.sessionType == TimerSessionType.FEEDING) {
                val activeBaby = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_feed)
                val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                    context = context,
                    requestCode = widgetId * 100 + 5,
                    sessionType = TimerSessionType.FEEDING,
                    babyId = session.babyId ?: baby?.id ?: -1
                )
                views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_sleep_hero_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_sleep_hero_text, context.getString(R.string.home_action_feed))
                if (!isCompact) {
                    views.setTextViewText(
                        R.id.widget_sleep_title,
                        context.getString(R.string.sleep_widget_title_format, baby?.name ?: context.getString(R.string.home_action_sleep))
                    )
                    views.setTextViewText(R.id.widget_sleep_subtitle, context.getString(R.string.timer_other_feed_active, activeBaby))
                    views.setViewVisibility(R.id.widget_sleep_progress, View.GONE)
                    views.setTextViewText(R.id.widget_sleep_status_pill, context.getString(R.string.widget_status_live))
                }
                views.setOnClickPendingIntent(R.id.widget_sleep_header, openFeedPi)
                views.setTextViewText(R.id.widget_sleep_primary_btn, context.getString(R.string.timer_open_feed))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, 0)
                views.setInt(R.id.widget_sleep_primary_btn, "setBackgroundResource", R.drawable.widget_sleep_chip_bg)
                views.setTextColor(R.id.widget_sleep_primary_btn, ContextCompat.getColor(context, R.color.widget_sleep_chip_text))
                views.setOnClickPendingIntent(R.id.widget_sleep_primary_btn, openFeedPi)
                views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
            } else if (baby == null) {
                val openPi = TimerWidgetHelper.buildOpenTimerPendingIntent(context, widgetId * 100 + 6, TimerSessionType.SLEEPING, -1)
                views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_sleep_hero_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_sleep_hero_text, context.getString(R.string.sleep_recording_title))
                if (!isCompact) {
                    views.setTextViewText(R.id.widget_sleep_title, context.getString(R.string.sleep_recording_title))
                    views.setTextViewText(R.id.widget_sleep_subtitle, context.getString(R.string.diaper_widget_open_to_setup))
                    views.setViewVisibility(R.id.widget_sleep_progress, View.GONE)
                    views.setTextViewText(R.id.widget_sleep_status_pill, context.getString(R.string.widget_status_ready))
                }
                views.setOnClickPendingIntent(R.id.widget_sleep_header, openPi)
                views.setTextViewText(R.id.widget_sleep_primary_btn, context.getString(R.string.diaper_widget_open_app))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, 0)
                views.setOnClickPendingIntent(R.id.widget_sleep_primary_btn, openPi)
                views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
            } else {
                val todayDuration = formatCompactDuration(Duration.ofMillis(todaySleepMillis))
                views.setViewVisibility(R.id.widget_sleep_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_sleep_hero_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_sleep_hero_text, todayDuration)

                if (!isCompact) {
                    views.setTextViewText(R.id.widget_sleep_title, context.getString(R.string.sleep_widget_title_format, baby.name))
                    views.setViewVisibility(R.id.widget_sleep_progress, View.GONE)
                    val todaySummary = context.getString(R.string.sleep_widget_today_summary, todayDuration)
                    val idleSubtitle = if (defaults.mode == TimerMode.COUNTDOWN) {
                        val timerLabel = context.getString(R.string.timer_widget_countdown_subtitle, formatDurationPreset(defaults.durationMinutes))
                        "$timerLabel • $todaySummary"
                    } else {
                        todaySummary
                    }
                    views.setTextViewText(R.id.widget_sleep_subtitle, idleSubtitle)
                    views.setTextViewText(
                        R.id.widget_sleep_status_pill,
                        if (defaults.mode == TimerMode.COUNTDOWN) {
                            formatDurationPreset(defaults.durationMinutes).uppercase()
                        } else {
                            context.getString(R.string.widget_status_ready)
                        }
                    )
                    views.setInt(R.id.widget_sleep_status_pill, "setBackgroundResource", R.drawable.widget_sleep_pill_bg)
                    views.setTextColor(R.id.widget_sleep_status_pill, ContextCompat.getColor(context, R.color.widget_sleep_chip_text))
                }

                val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(context, widgetId * 100 + 7, TimerSessionType.SLEEPING, baby.id)
                views.setOnClickPendingIntent(R.id.widget_sleep_header, openSleepPi)

                val startLabel = if (defaults.mode == TimerMode.COUNTDOWN) {
                    context.getString(R.string.timer_start_sleep_countdown, formatDurationPreset(defaults.durationMinutes))
                } else {
                    context.getString(R.string.start_sleep)
                }
                views.setTextViewText(R.id.widget_sleep_primary_btn, startLabel)
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_sleep_primary_btn, if (isCompact) 0 else R.drawable.ic_widget_sleep_play)
                views.setInt(R.id.widget_sleep_primary_btn, "setBackgroundResource", R.drawable.widget_sleep_button_bg)
                views.setTextColor(R.id.widget_sleep_primary_btn, ContextCompat.getColor(context, R.color.widget_sleep_on_accent))
                views.setOnClickPendingIntent(
                    R.id.widget_sleep_primary_btn,
                    TimerWidgetHelper.buildStartServicePendingIntent(context, widgetId * 100 + 8, TimerSessionType.SLEEPING, baby)
                )
                views.setViewVisibility(R.id.widget_sleep_secondary_btn, View.GONE)
            }

            return views
        }
    }
}
