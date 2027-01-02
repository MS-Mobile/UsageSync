package com.msmobile.usagesync.totals

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DayRangeTest {
    private val hour = 3_600_000L

    @Test
    fun `local day starts at local midnight`() {
        val now = Instant.parse("2026-12-23T01:30:00Z").toEpochMilli()
        val day = DayRange.local(now, ZoneId.of("America/Sao_Paulo"))
        assertEquals(Instant.parse("2026-12-22T03:00:00Z").toEpochMilli(), day.start)
        assertEquals(24 * hour, day.length)
    }

    @Test
    fun `clock changes give 23 and 25 hour days`() {
        val zone = ZoneId.of("Europe/Lisbon")
        assertEquals(23 * hour, DayRange.local(Instant.parse("2026-03-29T12:00:00Z").toEpochMilli(), zone).length)
        assertEquals(25 * hour, DayRange.local(Instant.parse("2026-10-25T12:00:00Z").toEpochMilli(), zone).length)
    }

    @Test
    fun `utc day round trips`() {
        val date = LocalDate.of(2026, 12, 23)
        val range = DayRange.utc(date)
        assertEquals(date, DayRange.utcDate(range.start))
        assertEquals(date, DayRange.utcDate(range.end - 1))
        assertEquals(date.plusDays(1), DayRange.utcDate(range.end))
    }
}
