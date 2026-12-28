package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class TimerSessionStateTest {

    @Test
    fun computeElapsedMillis_runningAndPausedAndEdgeCases() {
        assertEquals(0L, computeElapsedMillis(accumulatedMs = -100L, runStartedElapsedMs = 0L, nowElapsedMs = 5000L, isRunning = false))
        assertEquals(12_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 10_000L, nowElapsedMs = 20_000L, isRunning = false))
        assertEquals(17_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 10_000L, nowElapsedMs = 15_000L, isRunning = true))
        // Clock skew / negative delta clamps to 0
        assertEquals(12_000L, computeElapsedMillis(accumulatedMs = 12_000L, runStartedElapsedMs = 20_000L, nowElapsedMs = 15_000L, isRunning = true))
    }

    @Test
    fun computeChronometerBaseMs_subtractsElapsedFromNow() {
        assertEquals(95_000L, computeChronometerBaseMs(nowElapsedMs = 100_000L, elapsedMs = 5_000L))
        assertEquals(100_000L, computeChronometerBaseMs(nowElapsedMs = 100_000L, elapsedMs = -500L))
    }

    @Test
    fun computeSavedStopTime_excludesPauseAndClampsMinimumOneSecond() {
        val start = LocalDateTime.of(2026, 12, 28, 3, 0, 0)
        assertEquals(start.plusSeconds(1), computeSavedStopTime(start, 0L))
        assertEquals(start.plusSeconds(1), computeSavedStopTime(start, -10L))
        assertEquals(start.plusMinutes(10), computeSavedStopTime(start, 600L))
    }

    @Test
    fun activeTimerSnapshot_matchingHelpersWork() {
        val empty = ActiveTimerSnapshot()
        assertFalse(empty.hasActiveSession)
        assertFalse(empty.isMatching(TimerSessionType.FEEDING, 1))

        val feedingBaby1 = ActiveTimerSnapshot(
            sessionType = TimerSessionType.FEEDING,
            recordId = 42L,
            babyId = 1,
            babyName = "Maya",
            breastSide = BreastSide.LEFT,
            elapsedSeconds = 120L,
            isRunning = true,
            isPaused = false
        )
        assertTrue(feedingBaby1.hasActiveSession)
        assertTrue(feedingBaby1.isMatching(TimerSessionType.FEEDING))
        assertTrue(feedingBaby1.isMatching(TimerSessionType.FEEDING, 1))
        assertFalse(feedingBaby1.isMatching(TimerSessionType.FEEDING, 2))
        assertFalse(feedingBaby1.isMatching(TimerSessionType.SLEEPING, 1))
    }
}
