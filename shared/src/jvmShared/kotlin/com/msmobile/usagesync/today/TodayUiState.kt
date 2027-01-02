package com.msmobile.usagesync.today

import com.msmobile.usagesync.device.DeviceKind

/** Today's numbers, ready to draw in the app and the widget. */
data class TodayUiState(
    val combined: String,
    /** Time with more than one device in use, or null when there was none. */
    val shared: String?,
    /** From most to least used today, so the order is the same on every device. */
    val devices: List<DeviceRow>,
    /** The most used apps in order, then everything else as one entry. Empty when nothing was used. */
    val topApps: List<AppShare>,
    val timeline: Timeline?,
    val notice: Notice,
) {
    /** [name] and [rank] are null for all other apps together. The shares add up to 1. */
    data class AppShare(val name: String?, val rank: Int?, val time: String, val share: Float)

    /** [total] is null when the device has sent nothing today. */
    data class DeviceRow(
        val id: String,
        val name: String,
        val kind: DeviceKind,
        val total: String?,
        /** Set only when the device has been silent for so long that it needs attention. */
        val silence: Silence? = null,
        val model: String? = null,
    )

    /** [since] is the last day it sent anything, or null when it never did. */
    data class Silence(val since: String?)

    data class Timeline(
        val startLabel: String,
        val endLabel: String,
        val lanes: List<Lane>,
        val shared: List<Span>,
    )

    data class Lane(val deviceId: String, val name: String, val slices: List<Slice>, val model: String? = null)

    /** One period in one app. [rank] is null when the app is not among the top ones. */
    data class Slice(
        val name: String,
        val rank: Int?,
        val startedAt: Long,
        val startLabel: String,
        val endLabel: String,
        val time: String,
        val span: Span,
    )

    /** Position and width as fractions of the timeline. */
    data class Span(val start: Float, val width: Float)

    /** Only problems the user can do something about; the rest fix themselves and stay out of sight. */
    enum class Notice {
        NONE, USAGE_ACCESS, CONNECT_DRIVE, UPDATE_REQUIRED, DRIVE_FULL, FIRST_SYNC, OTHER_DEVICE, SILENT_DEVICE
    }
}
