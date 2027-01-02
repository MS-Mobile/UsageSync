package com.msmobile.usagesync.storage

import androidx.room.RoomDatabaseConstructor

/** Room generates the actual objects. */
@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
