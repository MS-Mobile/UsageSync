package com.msmobile.usagesync.totals

import com.msmobile.usagesync.apps.AppSlice
import com.msmobile.usagesync.apps.TopApps
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.sync.SyncStatus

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
    /** When Drive was last read successfully. */
    val lastSyncAt: Long? = null,
    val topApps: TopApps = TopApps(),
) {
    /** [usage] is when the device was in use, [slices] the same time split by app. */
    data class DeviceTotal(
        val device: Device,
        val total: Long,
        val usage: List<Interval>,
        val slices: List<AppSlice> = emptyList(),
    )
}
