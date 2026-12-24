package com.msmobile.twofold.usage

import com.msmobile.twofold.totals.Interval

/** One app in the foreground during [start, end). [open] means it was still in use when recorded. */
data class Session(val app: String, val start: Long, val end: Long, val open: Boolean = false) {
    val interval: Interval get() = Interval(start, end)
}
