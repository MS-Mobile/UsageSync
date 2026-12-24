package com.msmobile.twofold.sync

import com.msmobile.twofold.device.DeviceKind
import kotlinx.serialization.Serializable

@Serializable
data class DeviceFile(val schema: Int, val deviceId: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
