package com.msmobile.usagesync.drive

import kotlinx.serialization.Serializable

/** [modifiedTime] is RFC 3339 in UTC, so it sorts correctly as text. */
@Serializable
data class DriveFile(val id: String, val name: String, val md5Checksum: String = "", val modifiedTime: String = "")
