package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.core.content.edit

data class PersistedTimerSession(
    val sessionType: TimerSessionType,
    val mode: TimerMode = TimerMode.STOPWATCH,
    val targetDurationMs: Long? = null,
    val recordId: Long,
    val babyId: Int,
    val babyName: String?,
    val breastSide: BreastSide?,
    val accumulatedMs: Long,
    val runStartedElapsedMs: Long,
    val isRunning: Boolean,
    val isCompleted: Boolean = false,
    val startTimeIso: String
)

data class TimerDefaultConfig(
    val mode: TimerMode,
    val durationMinutes: Int
)

object ActiveTimerPreferences {
    private const val PREFS_NAME = "nursery_active_timer_prefs"
    private const val KEY_SESSION_TYPE = "session_type"
    private const val KEY_TIMER_MODE = "timer_mode"
    private const val KEY_TARGET_DURATION_MS = "target_duration_ms"
    private const val KEY_RECORD_ID = "record_id"
    private const val KEY_BABY_ID = "baby_id"
    private const val KEY_BABY_NAME = "baby_name"
    private const val KEY_BREAST_SIDE = "breast_side"
    private const val KEY_ACCUMULATED_MS = "accumulated_ms"
    private const val KEY_RUN_STARTED_ELAPSED_MS = "run_started_elapsed_ms"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_IS_COMPLETED = "is_completed"
    private const val KEY_START_TIME_ISO = "start_time_iso"

    fun save(context: Context, session: PersistedTimerSession) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_SESSION_TYPE, session.sessionType.name)
            putString(KEY_TIMER_MODE, session.mode.name)
            if (session.targetDurationMs != null && session.targetDurationMs > 0L) {
                putLong(KEY_TARGET_DURATION_MS, session.targetDurationMs)
            } else {
                remove(KEY_TARGET_DURATION_MS)
            }
            putLong(KEY_RECORD_ID, session.recordId)
            putInt(KEY_BABY_ID, session.babyId)
            putString(KEY_BABY_NAME, session.babyName)
            putString(KEY_BREAST_SIDE, session.breastSide?.name)
            putLong(KEY_ACCUMULATED_MS, session.accumulatedMs)
            putLong(KEY_RUN_STARTED_ELAPSED_MS, session.runStartedElapsedMs)
            putBoolean(KEY_IS_RUNNING, session.isRunning)
            putBoolean(KEY_IS_COMPLETED, session.isCompleted)
            putString(KEY_START_TIME_ISO, session.startTimeIso)
        }
    }

    fun load(context: Context): PersistedTimerSession? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val typeName = prefs.getString(KEY_SESSION_TYPE, null) ?: return null
        val type = runCatching { TimerSessionType.valueOf(typeName) }.getOrNull() ?: return null
        val modeName = prefs.getString(KEY_TIMER_MODE, null)
        val mode = modeName?.let { runCatching { TimerMode.valueOf(it) }.getOrNull() }
            ?: TimerMode.STOPWATCH
        val targetDurationMs = if (prefs.contains(KEY_TARGET_DURATION_MS)) {
            prefs.getLong(KEY_TARGET_DURATION_MS, -1L).takeIf { it > 0L }
        } else {
            null
        }
        val recordId = prefs.getLong(KEY_RECORD_ID, -1L).takeIf { it > 0L } ?: return null
        val babyId = prefs.getInt(KEY_BABY_ID, -1).takeIf { it > 0 } ?: return null
        val startTimeIso = prefs.getString(KEY_START_TIME_ISO, null) ?: return null
        val sideName = prefs.getString(KEY_BREAST_SIDE, null)
        val side = sideName?.let { runCatching { BreastSide.valueOf(it) }.getOrNull() }
        return PersistedTimerSession(
            sessionType = type,
            mode = mode,
            targetDurationMs = targetDurationMs,
            recordId = recordId,
            babyId = babyId,
            babyName = prefs.getString(KEY_BABY_NAME, null),
            breastSide = side,
            accumulatedMs = prefs.getLong(KEY_ACCUMULATED_MS, 0L),
            runStartedElapsedMs = prefs.getLong(KEY_RUN_STARTED_ELAPSED_MS, 0L),
            isRunning = prefs.getBoolean(KEY_IS_RUNNING, false),
            isCompleted = prefs.getBoolean(KEY_IS_COMPLETED, false),
            startTimeIso = startTimeIso
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { clear() }
    }
}

object TimerDefaultsPreferences {
    private const val PREFS_NAME = "nursery_timer_defaults_prefs"

    private fun modeKey(type: TimerSessionType) = "${type.name.lowercase()}_mode"
    private fun durationKey(type: TimerSessionType) = "${type.name.lowercase()}_duration_minutes"

    private fun fallbackDuration(type: TimerSessionType): Int =
        if (type == TimerSessionType.FEEDING) {
            DEFAULT_FEEDING_COUNTDOWN_MINUTES
        } else {
            DEFAULT_SLEEP_COUNTDOWN_MINUTES
        }

    fun load(context: Context, type: TimerSessionType): TimerDefaultConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val modeName = prefs.getString(modeKey(type), null)
        val mode = modeName?.let { runCatching { TimerMode.valueOf(it) }.getOrNull() }
            ?: TimerMode.STOPWATCH
        val minutes = prefs.getInt(durationKey(type), fallbackDuration(type)).coerceAtLeast(1)
        return TimerDefaultConfig(mode = mode, durationMinutes = minutes)
    }

    fun save(context: Context, type: TimerSessionType, mode: TimerMode, durationMinutes: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(modeKey(type), mode.name)
            putInt(durationKey(type), durationMinutes.coerceAtLeast(1))
        }
        // Keep idle widgets in sync with remembered defaults
        TimerWidgetHelper.requestAllTimerWidgetsUpdate(context)
    }
}
