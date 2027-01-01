package com.msmobile.usagesync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Checksum of the last version of another device's file that was imported. */
@Entity(tableName = "remote_file")
data class RemoteFileEntity(@PrimaryKey val name: String, val deviceId: String, val md5: String)
