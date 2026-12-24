package com.msmobile.usagesync.sync

import com.msmobile.usagesync.device.DeviceKind
import kotlinx.serialization.Serializable

@Serializable
data class DeviceFile(val schema: Int, val deviceId: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
