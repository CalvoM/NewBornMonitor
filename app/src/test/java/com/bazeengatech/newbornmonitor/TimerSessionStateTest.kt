package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class TimerSessionStateTest {

    @Test
    fun computeElapsedMillis_runningAndPausedAndEdgeCases() {
        assertEquals(0L, computeElapsedMillis(accumulatedMs = -100L, runStartedElapsedMs = 0L, nowElapsedMs = 5000L, isRunning = false))
        assertEquals(12_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 10_000L, nowElapsedMs = 20_000L, isRunning = false))
        assertEquals(17_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 10_000L, nowElapsedMs = 15_000L, isRunning = true))
        assertEquals(12_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 20_000L, nowElapsedMs = 15_000L, isRunning = true))
    }

    @Test
    fun computeChronometerBaseMs_subtractsElapsedFromNow() {
        assertEquals(95_000L, computeChronometerBaseMs(nowElapsedMs = 100_000L, elapsedMs = 5_000L))
        assertEquals(100_000L, computeChronometerBaseMs(nowElapsedMs = 100_000L, elapsedMs = -500L))
    }

    @Test
    fun computeRemainingMillis_andCountdownChronometerBase() {
        assertEquals(0L, computeRemainingMillis(targetMs = 0L, elapsedMs = 1000L))
        assertEquals(15_000L, computeRemainingMillis(targetMs = 60_000L, elapsedMs = 45_000L))
        assertEquals(0L, computeRemainingMillis(targetMs = 60_000L, elapsedMs = 75_000L))
        assertEquals(115_000L, computeCountdownChronometerBaseMs(nowElapsedMs = 100_000L, remainingMs = 15_000L))
        assertEquals(100_000L, computeCountdownChronometerBaseMs(nowElapsedMs = 100_000L, remainingMs = -100L))
    }

    @Test
    fun isCountdownComplete_respectsModeAndTarget() {
        assertFalse(isCountdownComplete(TimerMode.STOPWATCH, 60_000L, 120_000L))
        assertFalse(isCountdownComplete(TimerMode.COUNTDOWN, null, 120_000L))
        assertFalse(isCountdownComplete(TimerMode.COUNTDOWN, 0L, 120_000L))
        assertFalse(isCountdownComplete(TimerMode.COUNTDOWN, 60_000L, 59_999L))
        assertTrue(isCountdownComplete(TimerMode.COUNTDOWN, 60_000L, 60_000L))
        assertTrue(isCountdownComplete(TimerMode.COUNTDOWN, 60_000L, 90_000L))
    }

    @Test
    fun computeProgressFraction_andFormatDurationPreset() {
        assertNull(computeProgressFraction(null, 30L))
        assertNull(computeProgressFraction(0L, 30L))
        assertEquals(0.25f, computeProgressFraction(120L, 30L)!!, 0.0001f)
        assertEquals(1f, computeProgressFraction(120L, 200L)!!, 0.0001f)
        assertEquals(0f, computeProgressFraction(120L, -5L)!!, 0.0001f)

        assertEquals("10m", formatDurationPreset(10))
        assertEquals("1h", formatDurationPreset(60))
        assertEquals("1h 30m", formatDurationPreset(90))
        assertEquals("2h", formatDurationPreset(120))
        assertEquals("1m", formatDurationPreset(0))
    }

    @Test
    fun computeSavedStopTime_excludesPauseAndClampsMinimumOneSecond() {
        val start = LocalDateTime.of(2026, 12, 28, 3, 0, 0)
        assertEquals(start.plusSeconds(1), computeSavedStopTime(start, 0L))
        assertEquals(start.plusSeconds(1), computeSavedStopTime(start, -10L))
        assertEquals(start.plusMinutes(10), computeSavedStopTime(start, 600L))
    }

    @Test
    fun activeTimerSnapshot_countdownAndMatchingHelpersWork() {
        val empty = ActiveTimerSnapshot()
        assertFalse(empty.hasActiveSession)
        assertFalse(empty.isMatching(TimerSessionType.FEEDING, 1))
        assertFalse(empty.isCountdown)
        assertNull(empty.remainingSeconds)
        assertEquals(0L, empty.displaySeconds)

        val countdown = ActiveTimerSnapshot(
            sessionType = TimerSessionType.SLEEPING,
            mode = TimerMode.COUNTDOWN,
            targetDurationSeconds = 3600L,
            recordId = 7L,
            babyId = 1,
            babyName = "Maya",
            elapsedSeconds = 900L,
            isRunning = true
        )
        assertTrue(countdown.hasActiveSession)
        assertTrue(countdown.isCountdown)
        assertEquals(2700L, countdown.remainingSeconds)
        assertEquals(2700L, countdown.displaySeconds)
        assertEquals(0.25f, countdown.progressFraction!!, 0.0001f)
        assertTrue(countdown.isMatching(TimerSessionType.SLEEPING, 1))
        assertFalse(countdown.isMatching(TimerSessionType.FEEDING, 1))
        assertEquals(250, TimerWidgetHelper.progressToPermille(countdown.progressFraction))
        assertEquals(0, TimerWidgetHelper.progressToPermille(null))
        assertEquals(1000, TimerWidgetHelper.progressToPermille(1.5f))
    }
}
