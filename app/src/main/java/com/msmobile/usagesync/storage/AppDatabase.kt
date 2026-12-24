package com.msmobile.usagesync.storage

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, DeviceEntity::class, RemoteFileEntity::class, AppNameEntity::class, AppState::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao
}
