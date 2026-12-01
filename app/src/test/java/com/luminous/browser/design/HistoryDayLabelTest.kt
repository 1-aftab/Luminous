package com.luminous.browser.design

import com.luminous.browser.ui.screens.historyDayLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** History day headings are a pure function of the visit time and the clock. */
class HistoryDayLabelTest {

    private val zone = ZoneOffset.UTC

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun visitsOnTheCurrentDayAreToday() {
        val now = at(2026, 12, 1, 23, 30)
        assertEquals("Today", historyDayLabel(at(2026, 12, 1, 0, 5), now, zone))
        assertEquals("Today", historyDayLabel(at(2026, 12, 1, 12, 0), now, zone))
    }

    @Test
    fun visitsOnThePreviousDayAreYesterday() {
        val now = at(2026, 12, 1, 8, 0)
        assertEquals("Yesterday", historyDayLabel(at(2026, 11, 30, 23, 59), now, zone))
        assertEquals("Yesterday", historyDayLabel(at(2026, 11, 30, 0, 0), now, zone))
    }

    @Test
    fun olderVisitsUseTheFullWeekdayAndDate() {
        val now = at(2026, 12, 1, 8, 0)
        val label = historyDayLabel(at(2026, 11, 28, 19, 45), now, zone)
        // Spelling is locale-dependent; the day number and month must both be present.
        val month = java.time.Instant.ofEpochMilli(at(2026, 11, 28)).atZone(zone).month
        val expected = java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.getDefault())
            .format(java.time.LocalDate.of(2026, 11, 28))
        org.junit.Assert.assertTrue("got '$label', expected to contain '$expected'", label.endsWith(expected))
        org.junit.Assert.assertEquals(java.time.Month.NOVEMBER, month)
    }

    @Test
    fun boundariesFollowTheZoneNotUtcMidnight() {
        // 23:30 UTC on Dec 1 is already Dec 2 in Kolkata; with that zone it is "Today" for a
        // clock reading 01:00 on Dec 2 local, while a UTC clock would call it yesterday's date.
        val kolkata = ZoneOffset.ofHoursMinutes(5, 30)
        val visitUtc = ZonedDateTime.of(2026, 12, 1, 23, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val nowLocal = ZonedDateTime.of(2026, 12, 2, 1, 0, 0, 0, kolkata).toInstant().toEpochMilli()
        assertEquals("Today", historyDayLabel(visitUtc, nowLocal, kolkata))
    }
}
