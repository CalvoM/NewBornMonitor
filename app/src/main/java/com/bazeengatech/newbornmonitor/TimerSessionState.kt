package com.bazeengatech.newbornmonitor

import java.time.LocalDateTime

enum class TimerSessionType {
    FEEDING,
    SLEEPING
}

data class ActiveTimerSnapshot(
    val sessionType: TimerSessionType? = null,
    val recordId: Long? = null,
    val babyId: Int? = null,
    val babyName: String? = null,
    val breastSide: BreastSide? = null,
    val elapsedSeconds: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val chronometerBaseMs: Long? = null,
    val startTimeIso: String? = null
) {
    val hasActiveSession: Boolean get() = sessionType != null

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

fun computeChronometerBaseMs(nowElapsedMs: Long, elapsedMs: Long): Long =
    nowElapsedMs - elapsedMs.coerceAtLeast(0L)

fun computeSavedStopTime(startTime: LocalDateTime, elapsedSeconds: Long): LocalDateTime =
    startTime.plusSeconds(elapsedSeconds.coerceAtLeast(1L))
