package com.msmobile.usagesync.storage

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec

@Database(
    entities = [SessionEntity::class, DeviceEntity::class, RemoteFileEntity::class, AppNameEntity::class, AppState::class],
    version = 5,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = AppDatabase.DeviceNameRemoval::class),
    ],
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeDao(): StoreDao

    /** The name comes from the system settings only. */
    @DeleteColumn(tableName = "app_state", columnName = "deviceName")
    class DeviceNameRemoval : AutoMigrationSpec
}
