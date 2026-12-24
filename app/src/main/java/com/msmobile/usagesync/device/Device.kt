package com.msmobile.usagesync.device

/** [updatedAt] is when this device's usage was last known to be complete. */
data class Device(val id: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
