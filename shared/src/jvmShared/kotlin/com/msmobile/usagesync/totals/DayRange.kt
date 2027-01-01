package com.msmobile.usagesync.totals

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

object DayRange {
    /** The local calendar day containing [now]; 23 or 25 hours long when clocks change. */
    fun local(now: Long, zone: ZoneId): Interval = of(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)

    fun utc(date: LocalDate): Interval = of(date, ZoneOffset.UTC)

    fun utcDate(timestamp: Long): LocalDate = Instant.ofEpochMilli(timestamp).atZone(ZoneOffset.UTC).toLocalDate()

    private fun of(date: LocalDate, zone: ZoneId) = Interval(
        date.atStartOfDay(zone).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}
