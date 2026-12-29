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
            val defaults = TimerDefaultsPreferences.load(context, TimerSessionType.FEEDING)

            for (widgetId in appWidgetIds) {
                val compact = bindLayout(context, R.layout.widget_feeding_timer_compact, widgetId, session, baby, lastFeed, defaults, isCompact = true)
                val medium = bindLayout(context, R.layout.widget_feeding_timer, widgetId, session, baby, lastFeed, defaults, isCompact = false)
                val wide = bindLayout(context, R.layout.widget_feeding_timer_wide, widgetId, session, baby, lastFeed, defaults, isCompact = false)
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
            lastFeed: BreastFeedingRecord?,
            defaults: TimerDefaultConfig,
            isCompact: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutRes)
            val suggestedSide = when (lastFeed?.side) {
                BreastSide.LEFT -> BreastSide.RIGHT
                BreastSide.RIGHT -> BreastSide.LEFT
                BreastSide.BOTH, BreastSide.BOTTLE -> BreastSide.LEFT
                null -> BreastSide.LEFT
            }

            if (session.sessionType == TimerSessionType.FEEDING) {
                val sideLabel = context.getString(
                    if (session.breastSide == BreastSide.RIGHT) R.string.side_right_short else R.string.side_left_short
                )
                val titlePrefix = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_feed)
                val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                    context = context,
                    requestCode = widgetId * 100 + 1,
                    sessionType = TimerSessionType.FEEDING,
                    babyId = session.babyId ?: baby?.id ?: -1
                )
                views.setOnClickPendingIntent(R.id.widget_feed_header, openFeedPi)

                if (!isCompact) {
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_widget_active_title, titlePrefix, sideLabel)
                    )
                    if (session.isCountdown) {
                        views.setViewVisibility(R.id.widget_feed_progress, View.VISIBLE)
                        views.setProgressBar(
                            R.id.widget_feed_progress,
                            1000,
                            TimerWidgetHelper.progressToPermille(session.progressFraction),
                            false
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_feed_progress, View.GONE)
                    }
                }

                when {
                    session.isCompleted -> {
                        views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                        views.setChronometerCountDown(R.id.widget_feed_chronometer, false)
                        views.setChronometer(R.id.widget_feed_chronometer, SystemClock.elapsedRealtime(), null, false)
                        views.setViewVisibility(R.id.widget_feed_hero_text, View.VISIBLE)
                        views.setTextViewText(R.id.widget_feed_hero_text, context.getString(R.string.timer_times_up))
                        if (!isCompact) {
                            views.setTextViewText(
                                R.id.widget_feed_subtitle,
                                context.getString(
                                    R.string.timer_widget_countdown_subtitle,
                                    formatDurationPreset(((session.targetDurationSeconds ?: 0L) / 60L).toInt())
                                )
                            )
                            views.setTextViewText(R.id.widget_feed_status_pill, context.getString(R.string.widget_status_done))
                            views.setInt(R.id.widget_feed_status_pill, "setBackgroundResource", R.drawable.widget_done_pill_bg)
                            views.setTextColor(R.id.widget_feed_status_pill, ContextCompat.getColor(context, R.color.widget_feed_done_text))
                        }
                        views.setTextViewText(
                            R.id.widget_feed_primary_btn,
                            context.getString(if (isCompact) R.string.timer_extend_5m_short else R.string.timer_extend_5m)
                        )
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, R.drawable.ic_widget_add)
                        views.setInt(R.id.widget_feed_primary_btn, "setBackgroundResource", R.drawable.widget_feed_button_bg)
                        views.setTextColor(R.id.widget_feed_primary_btn, ContextCompat.getColor(context, R.color.widget_feed_on_accent))
                        views.setOnClickPendingIntent(
                            R.id.widget_feed_primary_btn,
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
                        views.setViewVisibility(R.id.widget_feed_hero_text, View.GONE)
                        views.setViewVisibility(R.id.widget_feed_chronometer, View.VISIBLE)
                        views.setChronometerCountDown(R.id.widget_feed_chronometer, session.isCountdown)
                        views.setChronometer(R.id.widget_feed_chronometer, baseMs, null, true)
                        if (!isCompact) {
                            val sub = if (session.isCountdown && session.targetDurationSeconds != null) {
                                context.getString(
                                    R.string.timer_widget_countdown_subtitle,
                                    formatDurationPreset((session.targetDurationSeconds!! / 60L).toInt())
                                )
                            } else {
                                context.getString(R.string.timer_running_label)
                            }
                            views.setTextViewText(R.id.widget_feed_subtitle, sub)
                            views.setTextViewText(R.id.widget_feed_status_pill, context.getString(R.string.widget_status_live))
                            views.setInt(R.id.widget_feed_status_pill, "setBackgroundResource", R.drawable.widget_feed_pill_bg)
                            views.setTextColor(R.id.widget_feed_status_pill, ContextCompat.getColor(context, R.color.widget_feed_chip_text))
                        }
                        views.setTextViewText(R.id.widget_feed_primary_btn, context.getString(R.string.timer_pause))
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, R.drawable.ic_widget_pause)
                        views.setInt(R.id.widget_feed_primary_btn, "setBackgroundResource", R.drawable.widget_feed_button_bg)
                        views.setTextColor(R.id.widget_feed_primary_btn, ContextCompat.getColor(context, R.color.widget_feed_on_accent))
                        views.setOnClickPendingIntent(
                            R.id.widget_feed_primary_btn,
                            TimerWidgetHelper.buildServiceActionPendingIntent(context, widgetId * 100 + 2, StopWatchService.ACTION_PAUSE)
                        )
                    }
                    else -> {
                        views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                        views.setChronometerCountDown(R.id.widget_feed_chronometer, false)
                        views.setChronometer(R.id.widget_feed_chronometer, SystemClock.elapsedRealtime(), null, false)
                        views.setViewVisibility(R.id.widget_feed_hero_text, View.VISIBLE)
                        views.setTextViewText(R.id.widget_feed_hero_text, session.displaySeconds.formatTime())
                        if (!isCompact) {
                            val sub = if (session.isCountdown && session.remainingSeconds != null) {
                                context.getString(R.string.timer_paused_left_format, session.remainingSeconds!!.formatTime())
                            } else {
                                context.getString(R.string.timer_paused_format, session.elapsedSeconds.formatTime())
                            }
                            views.setTextViewText(R.id.widget_feed_subtitle, sub)
                            views.setTextViewText(R.id.widget_feed_status_pill, context.getString(R.string.widget_status_paused))
                            views.setInt(R.id.widget_feed_status_pill, "setBackgroundResource", R.drawable.widget_feed_pill_bg)
                            views.setTextColor(R.id.widget_feed_status_pill, ContextCompat.getColor(context, R.color.widget_feed_chip_text))
                        }
                        views.setTextViewText(R.id.widget_feed_primary_btn, context.getString(R.string.timer_resume))
                        TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, R.drawable.ic_widget_play)
                        views.setInt(R.id.widget_feed_primary_btn, "setBackgroundResource", R.drawable.widget_feed_button_bg)
                        views.setTextColor(R.id.widget_feed_primary_btn, ContextCompat.getColor(context, R.color.widget_feed_on_accent))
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
                }

                views.setViewVisibility(R.id.widget_feed_secondary_btn, View.VISIBLE)
                views.setTextViewText(R.id.widget_feed_secondary_btn, context.getString(R.string.timer_stop_short))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_secondary_btn, R.drawable.ic_widget_stop)
                views.setInt(R.id.widget_feed_secondary_btn, "setBackgroundResource", R.drawable.widget_stop_button_bg)
                views.setTextColor(R.id.widget_feed_secondary_btn, ContextCompat.getColor(context, R.color.widget_feed_stop_text))
                views.setOnClickPendingIntent(
                    R.id.widget_feed_secondary_btn,
                    TimerWidgetHelper.buildServiceActionPendingIntent(context, widgetId * 100 + 4, StopWatchService.ACTION_STOP_AND_SAVE)
                )
            } else if (session.sessionType == TimerSessionType.SLEEPING) {
                val activeBaby = session.babyName ?: baby?.name ?: context.getString(R.string.home_action_sleep)
                val openSleepPi = TimerWidgetHelper.buildOpenTimerPendingIntent(
                    context = context,
                    requestCode = widgetId * 100 + 5,
                    sessionType = TimerSessionType.SLEEPING,
                    babyId = session.babyId ?: baby?.id ?: -1
                )
                views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_feed_hero_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_feed_hero_text, context.getString(R.string.home_action_sleep))
                if (!isCompact) {
                    views.setTextViewText(
                        R.id.widget_feed_title,
                        context.getString(R.string.feed_widget_title_format, baby?.name ?: context.getString(R.string.home_action_feed))
                    )
                    views.setTextViewText(R.id.widget_feed_subtitle, context.getString(R.string.timer_other_sleep_active, activeBaby))
                    views.setViewVisibility(R.id.widget_feed_progress, View.GONE)
                    views.setTextViewText(R.id.widget_feed_status_pill, context.getString(R.string.widget_status_live))
                }
                views.setOnClickPendingIntent(R.id.widget_feed_header, openSleepPi)
                views.setTextViewText(R.id.widget_feed_primary_btn, context.getString(R.string.timer_open_sleep))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, 0)
                views.setInt(R.id.widget_feed_primary_btn, "setBackgroundResource", R.drawable.widget_feed_chip_bg)
                views.setTextColor(R.id.widget_feed_primary_btn, ContextCompat.getColor(context, R.color.widget_feed_chip_text))
                views.setOnClickPendingIntent(R.id.widget_feed_primary_btn, openSleepPi)
                views.setViewVisibility(R.id.widget_feed_secondary_btn, View.GONE)
            } else if (baby == null) {
                val openPi = TimerWidgetHelper.buildOpenTimerPendingIntent(context, widgetId * 100 + 6, TimerSessionType.FEEDING, -1)
                views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_feed_hero_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_feed_hero_text, context.getString(R.string.feed_recording_title))
                if (!isCompact) {
                    views.setTextViewText(R.id.widget_feed_title, context.getString(R.string.feed_recording_title))
                    views.setTextViewText(R.id.widget_feed_subtitle, context.getString(R.string.diaper_widget_open_to_setup))
                    views.setViewVisibility(R.id.widget_feed_progress, View.GONE)
                    views.setTextViewText(R.id.widget_feed_status_pill, context.getString(R.string.widget_status_ready))
                }
                views.setOnClickPendingIntent(R.id.widget_feed_header, openPi)
                views.setTextViewText(R.id.widget_feed_primary_btn, context.getString(R.string.diaper_widget_open_app))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, 0)
                views.setOnClickPendingIntent(R.id.widget_feed_primary_btn, openPi)
                views.setViewVisibility(R.id.widget_feed_secondary_btn, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_feed_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_feed_hero_text, View.VISIBLE)
                val heroText = if (defaults.mode == TimerMode.COUNTDOWN) {
                    formatDurationPreset(defaults.durationMinutes)
                } else {
                    lastFeed?.let { formatTimeAgo(it.startTime) } ?: context.getString(R.string.home_action_feed)
                }
                views.setTextViewText(R.id.widget_feed_hero_text, heroText)

                if (!isCompact) {
                    views.setTextViewText(R.id.widget_feed_title, context.getString(R.string.feed_widget_title_format, baby.name))
                    views.setViewVisibility(R.id.widget_feed_progress, View.GONE)
                    val lastSubtitle = if (lastFeed != null) {
                        val lastSideText = context.getString(
                            if (lastFeed.side == BreastSide.LEFT) R.string.side_left_short else R.string.side_right_short
                        )
                        context.getString(R.string.feed_widget_last_summary, lastSideText, formatTimeAgo(lastFeed.startTime))
                    } else {
                        context.getString(R.string.home_no_feeds_yet)
                    }
                    val subtitle = if (defaults.mode == TimerMode.COUNTDOWN) {
                        val preset = formatDurationPreset(defaults.durationMinutes)
                        if (lastFeed != null) {
                            context.getString(R.string.timer_widget_countdown_last_subtitle, preset, formatTimeAgo(lastFeed.startTime))
                        } else {
                            context.getString(R.string.timer_widget_countdown_subtitle, preset)
                        }
                    } else {
                        lastSubtitle
                    }
                    views.setTextViewText(R.id.widget_feed_subtitle, subtitle)
                    views.setTextViewText(
                        R.id.widget_feed_status_pill,
                        if (defaults.mode == TimerMode.COUNTDOWN) {
                            formatDurationPreset(defaults.durationMinutes).uppercase()
                        } else {
                            context.getString(R.string.widget_status_ready)
                        }
                    )
                    views.setInt(R.id.widget_feed_status_pill, "setBackgroundResource", R.drawable.widget_feed_pill_bg)
                    views.setTextColor(R.id.widget_feed_status_pill, ContextCompat.getColor(context, R.color.widget_feed_chip_text))
                }

                val openFeedPi = TimerWidgetHelper.buildOpenTimerPendingIntent(context, widgetId * 100 + 7, TimerSessionType.FEEDING, baby.id)
                views.setOnClickPendingIntent(R.id.widget_feed_header, openFeedPi)

                val leftSuggested = suggestedSide == BreastSide.LEFT
                views.setViewVisibility(R.id.widget_feed_secondary_btn, View.VISIBLE)
                views.setTextViewText(R.id.widget_feed_primary_btn, context.getString(R.string.side_left_short))
                views.setTextViewText(R.id.widget_feed_secondary_btn, context.getString(R.string.side_right_short))
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_primary_btn, if (leftSuggested) R.drawable.ic_widget_play else 0)
                TimerWidgetHelper.setButtonIcon(views, R.id.widget_feed_secondary_btn, if (!leftSuggested) R.drawable.ic_widget_play else 0)

                views.setInt(
                    R.id.widget_feed_primary_btn,
                    "setBackgroundResource",
                    if (leftSuggested) R.drawable.widget_feed_button_bg else R.drawable.widget_feed_chip_bg
                )
                views.setTextColor(
                    R.id.widget_feed_primary_btn,
                    ContextCompat.getColor(context, if (leftSuggested) R.color.widget_feed_on_accent else R.color.widget_feed_chip_text)
                )
                views.setInt(
                    R.id.widget_feed_secondary_btn,
                    "setBackgroundResource",
                    if (!leftSuggested) R.drawable.widget_feed_button_bg else R.drawable.widget_feed_chip_bg
                )
                views.setTextColor(
                    R.id.widget_feed_secondary_btn,
                    ContextCompat.getColor(context, if (!leftSuggested) R.color.widget_feed_on_accent else R.color.widget_feed_chip_text)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_feed_primary_btn,
                    TimerWidgetHelper.buildStartServicePendingIntent(context, widgetId * 100 + 8, TimerSessionType.FEEDING, baby, BreastSide.LEFT)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_feed_secondary_btn,
                    TimerWidgetHelper.buildStartServicePendingIntent(context, widgetId * 100 + 9, TimerSessionType.FEEDING, baby, BreastSide.RIGHT)
                )
            }

            return views
        }
    }
}
