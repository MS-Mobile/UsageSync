package com.msmobile.usagesync.totals

/**
 * Durations in milliseconds. [overlap] is the sum of [perDevice] minus [combined].
 * [usage] holds each device's merged intervals and [shared] the periods with two or more devices in use.
 */
data class Totals(
    val combined: Long,
    val perDevice: Map<String, Long>,
    val overlap: Long,
    val usage: Map<String, List<Interval>>,
    val shared: List<Interval>,
)
