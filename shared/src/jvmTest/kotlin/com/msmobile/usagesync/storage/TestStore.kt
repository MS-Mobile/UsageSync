package com.msmobile.usagesync.storage

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

fun testStore(): SessionStore = SessionStore(
    Room.inMemoryDatabaseBuilder<AppDatabase>().setDriver(BundledSQLiteDriver()).build(),
)
