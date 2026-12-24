package com.msmobile.usagesync.today

/** Whole hours and minutes, such as "2h 10m" or "45m". */
fun durationText(millis: Long): String {
    val minutes = millis / 60_000L
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}
