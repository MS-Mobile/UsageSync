package com.msmobile.usagesync.storage

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "session", primaryKeys = ["deviceId", "app", "startMs"], indices = [Index("deviceId", "startMs")])
data class SessionEntity(val deviceId: String, val app: String, val startMs: Long, val endMs: Long, val open: Boolean)
