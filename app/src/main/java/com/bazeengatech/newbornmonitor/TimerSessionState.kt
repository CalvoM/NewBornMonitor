package com.bazeengatech.newbornmonitor

import java.time.LocalDateTime

enum class TimerSessionType {
    FEEDING,
    SLEEPING
}

enum class TimerMode {
    STOPWATCH,
    COUNTDOWN
}

val FEEDING_COUNTDOWN_PRESETS_MINUTES = listOf(10, 15, 20, 30)
val SLEEP_COUNTDOWN_PRESETS_MINUTES = listOf(30, 45, 60, 90, 120)

const val DEFAULT_FEEDING_COUNTDOWN_MINUTES = 20
const val DEFAULT_SLEEP_COUNTDOWN_MINUTES = 60
const val DEFAULT_EXTEND_SECONDS = 300L

data class ActiveTimerSnapshot(
    val sessionType: TimerSessionType? = null,
    val mode: TimerMode = TimerMode.STOPWATCH,
    val targetDurationSeconds: Long? = null,
    val recordId: Long? = null,
    val babyId: Int? = null,
    val babyName: String? = null,
    val breastSide: BreastSide? = null,
    val elapsedSeconds: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val chronometerBaseMs: Long? = null,
    val startTimeIso: String? = null
) {
    val hasActiveSession: Boolean get() = sessionType != null

    val isCountdown: Boolean
        get() = mode == TimerMode.COUNTDOWN && targetDurationSeconds != null && targetDurationSeconds > 0L

    val remainingSeconds: Long?
        get() = if (isCountdown) {
            (targetDurationSeconds!! - elapsedSeconds).coerceAtLeast(0L)
        } else {
            null
        }

    val displaySeconds: Long
        get() = remainingSeconds ?: elapsedSeconds

    val progressFraction: Float?
        get() = computeProgressFraction(targetDurationSeconds.takeIf { isCountdown }, elapsedSeconds)

    fun isMatching(type: TimerSessionType, targetBabyId: Int? = null): Boolean {
        if (sessionType != type) return false
        return targetBabyId == null || babyId == targetBabyId
    }
}

fun computeElapsedMillis(
    accumulatedMs: Long,
    runStartedElapsedMs: Long,
    nowElapsedMs: Long,
    isRunning: Boolean
): Long {
    val safeAccumulated = accumulatedMs.coerceAtLeast(0L)
    if (!isRunning || runStartedElapsedMs <= 0L) return safeAccumulated
    val delta = (nowElapsedMs - runStartedElapsedMs).coerceAtLeast(0L)
    return safeAccumulated + delta
}

fun computeRemainingMillis(targetMs: Long, elapsedMs: Long): Long {
    if (targetMs <= 0L) return 0L
    return (targetMs - elapsedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
}

fun computeChronometerBaseMs(nowElapsedMs: Long, elapsedMs: Long): Long =
    nowElapsedMs - elapsedMs.coerceAtLeast(0L)

fun computeCountdownChronometerBaseMs(nowElapsedMs: Long, remainingMs: Long): Long =
    nowElapsedMs + remainingMs.coerceAtLeast(0L)

fun isCountdownComplete(mode: TimerMode, targetMs: Long?, elapsedMs: Long): Boolean {
    if (mode != TimerMode.COUNTDOWN || targetMs == null || targetMs <= 0L) return false
    return elapsedMs.coerceAtLeast(0L) >= targetMs
}

fun computeProgressFraction(targetSeconds: Long?, elapsedSeconds: Long): Float? {
    if (targetSeconds == null || targetSeconds <= 0L) return null
    return (elapsedSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
}

fun formatDurationPreset(minutes: Int): String {
    val safeMinutes = minutes.coerceAtLeast(1)
    val hours = safeMinutes / 60
    val remainder = safeMinutes % 60
    return when {
        hours > 0 && remainder > 0 -> "${hours}h ${remainder}m"
        hours > 0 -> "${hours}h"
        else -> "${safeMinutes}m"
    }
}

fun computeSavedStopTime(startTime: LocalDateTime, elapsedSeconds: Long): LocalDateTime =
    startTime.plusSeconds(elapsedSeconds.coerceAtLeast(1L))
