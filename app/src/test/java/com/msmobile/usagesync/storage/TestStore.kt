package com.msmobile.usagesync.storage

import androidx.room.Room
import org.robolectric.RuntimeEnvironment

fun testStore(): SessionStore = SessionStore(
    Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build(),
)
