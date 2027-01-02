package com.msmobile.usagesync.usage

import androidx.room.Database
import androidx.room.RoomDatabase
import com.msmobile.usagesync.apps.SeenApp

/** What Windows reported. Separate from AppDatabase, which every platform shares. */
@Database(entities = [RecordedEventEntity::class, SeenApp::class], version = 1)
abstract class RecorderDatabase : RoomDatabase() {
    abstract fun recorderDao(): RecorderDao
}
