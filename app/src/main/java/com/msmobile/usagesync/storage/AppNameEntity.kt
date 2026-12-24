package com.msmobile.usagesync.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Name of an app used on another device, which may not be installed here. */
@Entity(tableName = "app_name")
data class AppNameEntity(@PrimaryKey val app: String, val name: String)
