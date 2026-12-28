package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.core.content.edit

data class PersistedTimerSession(
    val sessionType: TimerSessionType,
    val recordId: Long,
    val babyId: Int,
    val babyName: String?,
    val breastSide: BreastSide?,
    val accumulatedMs: Long,
    val runStartedElapsedMs: Long,
    val isRunning: Boolean,
    val startTimeIso: String
)

object ActiveTimerPreferences {
    private const val PREFS_NAME = "nursery_active_timer_prefs"
    private const val KEY_SESSION_TYPE = "session_type"
    private const val KEY_RECORD_ID = "record_id"
    private const val KEY_BABY_ID = "baby_id"
    private const val KEY_BABY_NAME = "baby_name"
    private const val KEY_BREAST_SIDE = "breast_side"
    private const val KEY_ACCUMULATED_MS = "accumulated_ms"
    private const val KEY_RUN_STARTED_ELAPSED_MS = "run_started_elapsed_ms"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_START_TIME_ISO = "start_time_iso"

    fun save(context: Context, session: PersistedTimerSession) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_SESSION_TYPE, session.sessionType.name)
            putLong(KEY_RECORD_ID, session.recordId)
            putInt(KEY_BABY_ID, session.babyId)
            putString(KEY_BABY_NAME, session.babyName)
            putString(KEY_BREAST_SIDE, session.breastSide?.name)
            putLong(KEY_ACCUMULATED_MS, session.accumulatedMs)
            putLong(KEY_RUN_STARTED_ELAPSED_MS, session.runStartedElapsedMs)
            putBoolean(KEY_IS_RUNNING, session.isRunning)
            putString(KEY_START_TIME_ISO, session.startTimeIso)
        }
    }

    fun load(context: Context): PersistedTimerSession? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val typeName = prefs.getString(KEY_SESSION_TYPE, null) ?: return null
        val type = runCatching { TimerSessionType.valueOf(typeName) }.getOrNull() ?: return null
        val recordId = prefs.getLong(KEY_RECORD_ID, -1L).takeIf { it > 0L } ?: return null
        val babyId = prefs.getInt(KEY_BABY_ID, -1).takeIf { it > 0 } ?: return null
        val startTimeIso = prefs.getString(KEY_START_TIME_ISO, null) ?: return null
        val sideName = prefs.getString(KEY_BREAST_SIDE, null)
        val side = sideName?.let { runCatching { BreastSide.valueOf(it) }.getOrNull() }
        return PersistedTimerSession(
            sessionType = type,
            recordId = recordId,
            babyId = babyId,
            babyName = prefs.getString(KEY_BABY_NAME, null),
            breastSide = side,
            accumulatedMs = prefs.getLong(KEY_ACCUMULATED_MS, 0L),
            runStartedElapsedMs = prefs.getLong(KEY_RUN_STARTED_ELAPSED_MS, 0L),
            isRunning = prefs.getBoolean(KEY_IS_RUNNING, false),
            startTimeIso = startTimeIso
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
    }
}
