package com.msmobile.usagesync.usage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recorded_event", indices = [Index("timestamp")])
data class RecordedEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val type: UsageEventType,
    val app: String = "",
)
