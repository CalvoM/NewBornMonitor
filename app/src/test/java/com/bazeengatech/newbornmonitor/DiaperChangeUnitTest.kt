package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DiaperChangeUnitTest {

    @Test
    fun normalizeDiaperNotes_trimsOrReturnsNullForBlank() {
        assertNull(normalizeDiaperNotes(null))
        assertNull(normalizeDiaperNotes(""))
        assertNull(normalizeDiaperNotes("   \n\t  "))
        assertEquals("Applied rash cream", normalizeDiaperNotes("  Applied rash cream  "))
    }

    @Test
    fun countDiaperChangesOnDate_countsOnlyMatchingDate() {
        val today = LocalDate.of(2026, 12, 28)
        val records = listOf(
            DiaperChangeRecord(1, 1, today.atTime(1, 15)),
            DiaperChangeRecord(2, 1, today.atTime(6, 40)),
            DiaperChangeRecord(3, 1, today.minusDays(1).atTime(23, 55))
        )
        assertEquals(2, countDiaperChangesOnDate(records, today))
        assertEquals(1, countDiaperChangesOnDate(records, today.minusDays(1)))
        assertEquals(0, countDiaperChangesOnDate(records, today.plusDays(1)))
    }

    @Test
    fun formatDiaperWidgetSummary_handlesEmptySingleMultipleAndYesterday() {
        val now = LocalDateTime.of(2026, 12, 28, 10, 0)
        assertEquals("No diaper changes yet", formatDiaperWidgetSummary(null, 0, now))

        val earlierToday = DiaperChangeRecord(1, 1, now.minusMinutes(30))
        assertEquals(
            "Last: ${formatClockTime(earlierToday.recordedAt)} • 1 today",
            formatDiaperWidgetSummary(earlierToday, 1, now)
        )
        assertEquals(
            "Last: ${formatClockTime(earlierToday.recordedAt)} • 4 today",
            formatDiaperWidgetSummary(earlierToday, 4, now)
        )

        val yesterday = DiaperChangeRecord(2, 1, now.minusDays(1))
        assertEquals(
            "Last: ${formatClockTime(yesterday.recordedAt)} • None today",
            formatDiaperWidgetSummary(yesterday, 0, now)
        )
    }

    @Test
    fun formatDiaperHeroCount_handlesZeroPositiveAndJustLogged() {
        assertEquals("0 today", TimerWidgetHelper.formatDiaperHeroCount(0, justLogged = false))
        assertEquals("4 today", TimerWidgetHelper.formatDiaperHeroCount(4, justLogged = false))
        assertEquals("Logged!", TimerWidgetHelper.formatDiaperHeroCount(5, justLogged = true))
    }
}
