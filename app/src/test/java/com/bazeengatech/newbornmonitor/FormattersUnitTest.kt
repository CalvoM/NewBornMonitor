package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

class FormattersUnitTest {

    @Test
    fun formatCompactDuration_formatsSecondsMinutesHours() {
        assertEquals("0s", formatCompactDuration(Duration.ZERO))
        assertEquals("45s", formatCompactDuration(Duration.ofSeconds(45)))
        assertEquals("20m", formatCompactDuration(Duration.ofMinutes(20)))
        assertEquals("20m 15s", formatCompactDuration(Duration.ofSeconds(20 * 60 + 15)))
        assertEquals("2h", formatCompactDuration(Duration.ofHours(2)))
        assertEquals("1h 15m", formatCompactDuration(Duration.ofMinutes(75)))
        assertEquals("0s", formatCompactDuration(Duration.ofSeconds(-5)))
    }

    @Test
    fun formatRelativeDate_labelsTodayYesterdayAndOlder() {
        val today = LocalDate.of(2026, 12, 27)
        assertEquals("Today", formatRelativeDate(today, today))
        assertEquals("Yesterday", formatRelativeDate(today.minusDays(1), today))
        assertEquals("25 Dec 2026", formatRelativeDate(today.minusDays(2), today))
    }

    @Test
    fun formatTimeAgo_formatsExpectedBuckets() {
        val now = LocalDateTime.of(2026, 12, 27, 14, 0)
        assertEquals("Just now", formatTimeAgo(now.minusSeconds(30), now))
        assertEquals("12m ago", formatTimeAgo(now.minusMinutes(12), now))
        assertEquals("2h ago", formatTimeAgo(now.minusHours(2), now))
        assertEquals("2h 15m ago", formatTimeAgo(now.minusMinutes(135), now))
        assertEquals("Yesterday", formatTimeAgo(now.minusHours(26), now))
        assertEquals("3d ago", formatTimeAgo(now.minusDays(3), now))
    }

    @Test
    fun formatTimeRange_sameDayOmitsDuplicateDate() {
        val start = LocalDateTime.of(2026, 12, 27, 9, 5)
        val stop = LocalDateTime.of(2026, 12, 27, 9, 27)
        assertEquals("9:05 AM – 9:27 AM", formatTimeRange(start, stop))
    }

    @Test
    fun greetingForHour_returnsCalmContextualGreeting() {
        assertEquals("Up in the quiet hours? You've got this.", greetingForHour(3))
        assertEquals("Good morning, parents.", greetingForHour(8))
        assertEquals("Good afternoon, parents.", greetingForHour(14))
        assertEquals("Good evening, parents.", greetingForHour(19))
        assertEquals("Winding down for the night.", greetingForHour(22))
    }
}
