package com.msmobile.twofold.totals

import com.msmobile.twofold.device.Device
import com.msmobile.twofold.sync.SyncStatus

/** Everything the widget needs. This device is always first in [devices]. */
data class TodaySummary(
    val combined: Long,
    val overlap: Long,
    val devices: List<DeviceTotal>,
    val shared: List<Interval>,
    val dayStart: Long,
    val calculatedAt: Long,
    val hasUsageAccess: Boolean,
    val syncStatus: SyncStatus,
) {
    data class DeviceTotal(val device: Device, val total: Long, val usage: List<Interval>)
}
