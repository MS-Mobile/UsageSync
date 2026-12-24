package com.msmobile.usagesync.totals

/** Half-open time range in UTC epoch milliseconds: [start] is included, [end] is not. */
data class Interval(val start: Long, val end: Long) {
    val length: Long get() = (end - start).coerceAtLeast(0)

    fun clipTo(range: Interval): Interval? =
        Interval(maxOf(start, range.start), minOf(end, range.end)).takeIf { it.end > it.start }
}
