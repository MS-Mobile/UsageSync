package com.msmobile.usagesync.today

/** Today's numbers, ready to draw in the app and the widget. */
data class TodayUiState(
    val combined: String,
    /** Time with two devices in use, or null when there was none. */
    val shared: String?,
    /** This device is always first. */
    val devices: List<DeviceRow>,
    /** Share of the combined time spent on two devices at once, from 0 to 1. */
    val sharedShare: Float,
    val timeline: Timeline?,
    val notice: Notice,
) {
    /**
     * [total] is null when the device has sent nothing today.
     * [ownShare] is the part of the combined time spent on this device alone, from 0 to 1.
     */
    data class DeviceRow(
        val id: String,
        val name: String,
        val accent: DeviceAccent,
        val total: String?,
        val updatedAt: String,
        val isStale: Boolean,
        val ownShare: Float,
    )

    data class Timeline(
        val startLabel: String,
        val endLabel: String,
        val lanes: List<Lane>,
        val shared: List<Span>,
    )

    data class Lane(val name: String, val accent: DeviceAccent, val spans: List<Span>)

    /** Position and width as fractions of the timeline. */
    data class Span(val start: Float, val width: Float)

    enum class Notice { NONE, USAGE_ACCESS, CONNECT_DRIVE, OTHER_DEVICE }
}
