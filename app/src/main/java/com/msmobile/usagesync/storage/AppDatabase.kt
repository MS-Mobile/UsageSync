package com.msmobile.usagesync.storage

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, DeviceEntity::class, RemoteFileEntity::class, AppState::class],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao
}
