package com.bazeengatech.newbornmonitor

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.bazeengatech.newbornmonitor.ui.theme.ActiveBabyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class DiaperChangeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgetsInternal(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_LOG_DIAPER_CHANGE) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = NewBornDatabase.getDB(context)
                    val baby = resolveWidgetBaby(context, db)
                    if (baby == null) {
                        val openAppIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(openAppIntent)
                        return@launch
                    }

                    val now = LocalDateTime.now()
                    db.diaperChangeRecordDao().add(
                        DiaperChangeRecord(
                            babyId = baby.id,
                            recordedAt = now,
                            notes = null
                        )
                    )

                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, DiaperChangeWidgetProvider::class.java)
                    )
                    updateAllWidgetsInternal(
                        context = context,
                        appWidgetManager = manager,
                        appWidgetIds = ids,
                        justLoggedAt = now
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_LOG_DIAPER_CHANGE =
            "com.bazeengatech.newbornmonitor.ACTION_LOG_DIAPER_CHANGE"
        const val EXTRA_OPEN_DIAPER_BABY_ID = "extra_open_diaper_baby_id"
        const val EXTRA_EDIT_DIAPER_RECORD_ID = "extra_edit_diaper_record_id"

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, DiaperChangeWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val updateIntent = Intent(appContext, DiaperChangeWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(updateIntent)
        }

        private suspend fun resolveWidgetBaby(context: Context, db: NewBornDatabase): Baby? {
            val babies = db.babyDao().getAll().firstOrNull().orEmpty()
            val activeId = ActiveBabyPreferences.getActiveBabyId(context)
            return resolveActiveBaby(babies, activeId)
        }

        private suspend fun updateAllWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            justLoggedAt: LocalDateTime? = null
        ) {
            if (appWidgetIds.isEmpty()) return

            val db = NewBornDatabase.getDB(context)
            val baby = resolveWidgetBaby(context, db)
            val latestRecord = baby?.let { db.diaperChangeRecordDao().getLatestForBaby(it.id) }
            val startOfDay = LocalDate.now().atStartOfDay()
            val todayCount = baby?.let {
                db.diaperChangeRecordDao().countSince(it.id, startOfDay)
            } ?: 0

            for (widgetId in appWidgetIds) {
                val compact = bindLayout(
                    context = context,
                    layoutRes = R.layout.widget_diaper_change_compact,
                    widgetId = widgetId,
                    baby = baby,
                    latestRecord = latestRecord,
                    todayCount = todayCount,
                    justLoggedAt = justLoggedAt,
                    isCompact = true,
                    isWide = false
                )
                val medium = bindLayout(
                    context = context,
                    layoutRes = R.layout.widget_diaper_change,
                    widgetId = widgetId,
                    baby = baby,
                    latestRecord = latestRecord,
                    todayCount = todayCount,
                    justLoggedAt = justLoggedAt,
                    isCompact = false,
                    isWide = false
                )
                val wide = bindLayout(
                    context = context,
                    layoutRes = R.layout.widget_diaper_change_wide,
                    widgetId = widgetId,
                    baby = baby,
                    latestRecord = latestRecord,
                    todayCount = todayCount,
                    justLoggedAt = justLoggedAt,
                    isCompact = false,
                    isWide = true
                )
                val responsive = TimerWidgetHelper.buildResponsiveRemoteViews(compact, medium, wide)
                appWidgetManager.updateAppWidget(widgetId, responsive)
            }
        }

        private fun bindLayout(
            context: Context,
            @LayoutRes layoutRes: Int,
            widgetId: Int,
            baby: Baby?,
            latestRecord: DiaperChangeRecord?,
            todayCount: Int,
            justLoggedAt: LocalDateTime?,
            isCompact: Boolean,
            isWide: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutRes)

            if (baby == null) {
                val openAppPi = buildOpenAppPendingIntent(context, widgetId, -1, -1)
                if (!isCompact) {
                    views.setTextViewText(R.id.widget_title, context.getString(R.string.diaper_screen_title))
                    views.setTextViewText(R.id.widget_summary, context.getString(R.string.diaper_widget_open_to_setup))
                    views.setViewVisibility(R.id.widget_note_button, View.GONE)
                } else {
                    views.setViewVisibility(R.id.widget_note_button, View.GONE)
                }
                views.setTextViewText(R.id.widget_hero_value, context.getString(R.string.diaper_screen_title))
                views.setTextViewText(R.id.widget_log_button, context.getString(R.string.diaper_widget_open_app))
                views.setOnClickPendingIntent(R.id.widget_header, openAppPi)
                views.setOnClickPendingIntent(R.id.widget_log_button, openAppPi)
                if (!isCompact && !isWide) {
                    views.setTextViewText(R.id.widget_status_pill, context.getString(R.string.widget_status_ready))
                }
                return views
            }

            val heroText = TimerWidgetHelper.formatDiaperHeroCount(todayCount, justLoggedAt != null)
            views.setTextViewText(R.id.widget_hero_value, heroText)

            if (!isCompact) {
                views.setTextViewText(
                    R.id.widget_title,
                    context.getString(R.string.diaper_widget_title_format, baby.name)
                )
                val summaryText = when {
                    justLoggedAt != null -> context.getString(
                        R.string.diaper_widget_logged_just_now,
                        formatClockTime(justLoggedAt),
                        todayCount
                    )
                    latestRecord != null -> context.getString(
                        R.string.widget_diaper_last_format,
                        formatClockTime(latestRecord.recordedAt)
                    )
                    else -> context.getString(R.string.diaper_no_changes_short)
                }
                views.setTextViewText(R.id.widget_summary, summaryText)
                views.setTextViewText(
                    R.id.widget_log_button,
                    context.getString(R.string.diaper_widget_log_now)
                )
                views.setTextViewText(
                    R.id.widget_note_button,
                    context.getString(
                        if (isWide) R.string.widget_diaper_add_note_full else R.string.diaper_widget_add_note
                    )
                )
                views.setViewVisibility(R.id.widget_note_button, View.VISIBLE)
                if (!isWide) {
                    views.setTextViewText(
                        R.id.widget_status_pill,
                        context.getString(
                            if (justLoggedAt != null) R.string.widget_status_done else R.string.widget_status_ready
                        )
                    )
                }
            } else {
                views.setTextViewText(
                    R.id.widget_log_button,
                    context.getString(R.string.widget_diaper_log_short)
                )
                views.setViewVisibility(R.id.widget_note_button, View.VISIBLE)
            }

            val logIntent = Intent(context, DiaperChangeWidgetProvider::class.java).apply {
                action = ACTION_LOG_DIAPER_CHANGE
            }
            val logPendingIntent = PendingIntent.getBroadcast(
                context,
                widgetId * 10 + 1,
                logIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_log_button, logPendingIntent)

            val openDiaperIntent = buildOpenAppPendingIntent(
                context = context,
                requestCode = widgetId * 10 + 2,
                babyId = baby.id,
                editRecordId = -1
            )
            views.setOnClickPendingIntent(R.id.widget_header, openDiaperIntent)
            if (!isCompact && !isWide) {
                views.setOnClickPendingIntent(R.id.widget_hero_container, openDiaperIntent)
            }

            val addNoteIntent = buildOpenAppPendingIntent(
                context = context,
                requestCode = widgetId * 10 + 3,
                babyId = baby.id,
                editRecordId = latestRecord?.id ?: -1
            )
            views.setOnClickPendingIntent(R.id.widget_note_button, addNoteIntent)

            return views
        }

        private fun buildOpenAppPendingIntent(
            context: Context,
            requestCode: Int,
            babyId: Int,
            editRecordId: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (babyId > 0) {
                    putExtra(EXTRA_OPEN_DIAPER_BABY_ID, babyId)
                }
                if (editRecordId > 0) {
                    putExtra(EXTRA_EDIT_DIAPER_RECORD_ID, editRecordId)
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
}
