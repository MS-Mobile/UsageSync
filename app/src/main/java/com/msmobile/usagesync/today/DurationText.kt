package com.msmobile.usagesync.today

private const val MINUTE = 60_000L

/** Whole hours and minutes, such as "2h 10m" or "45m". */
fun durationText(millis: Long): String {
    val minutes = millis / MINUTE
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

/** Like [durationText], but an app opened only briefly still shows that it was used. */
fun appTimeText(millis: Long): String = if (millis < MINUTE) "<1m" else durationText(millis)
