package com.msmobile.twofold.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.twofold.device.DeviceKind

@Entity(tableName = "device")
data class DeviceEntity(@PrimaryKey val id: String, val name: String, val kind: DeviceKind, val updatedAt: Long)
