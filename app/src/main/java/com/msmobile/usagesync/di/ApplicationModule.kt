package com.msmobile.usagesync.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.msmobile.usagesync.storage.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@InstallIn(SingletonComponent::class)
@Module(includes = [SharedModule::class])
class ApplicationModule {
    @Provides
    fun appDatabase(@ApplicationContext context: Context): RoomDatabase.Builder<AppDatabase> =
        Room.databaseBuilder(context, AppDatabase::class.java, "usagesync.db")
}
