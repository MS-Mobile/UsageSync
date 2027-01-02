package com.msmobile.usagesync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.msmobile.usagesync.device.DeviceKind

@Entity(tableName = "device")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: DeviceKind,
    val updatedAt: Long,
    val model: String?,
)
