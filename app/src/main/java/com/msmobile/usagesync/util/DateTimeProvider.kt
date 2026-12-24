package com.msmobile.usagesync.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/** Injected instead of static clock calls so tests are deterministic. */
class DateTimeProvider {
    fun nowDate(): Date = Date()

    fun nowLocalDateTime(): LocalDateTime = LocalDateTime.now()

    fun nowLocalDate(): LocalDate = LocalDate.now()

    fun zoneId(): ZoneId = ZoneId.systemDefault()

    fun nanoTime(): Long = System.nanoTime()
}
