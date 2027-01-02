package com.msmobile.usagesync.sync

import com.msmobile.usagesync.device.DeviceKind
import kotlinx.serialization.Serializable

@Serializable
data class DeviceFile(
    val schema: Int,
    val deviceId: String,
    val name: String,
    /** The codec falls back to this default when it doesn't know the kind in the file. */
    val kind: DeviceKind = DeviceKind.OTHER,
    val updatedAt: Long,
    /** Missing in files from older versions. */
    val model: String? = null,
)
