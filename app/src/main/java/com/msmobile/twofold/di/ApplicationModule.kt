package com.msmobile.twofold.di

import android.content.Context
import androidx.room.Room
import com.msmobile.twofold.drive.AccessTokenProvider
import com.msmobile.twofold.drive.DriveClient
import com.msmobile.twofold.drive.RestDriveClient
import com.msmobile.twofold.storage.AppDatabase
import com.msmobile.twofold.util.DateTimeProvider
import com.msmobile.twofold.util.DispatcherProvider
import com.msmobile.twofold.util.IdProvider
import com.msmobile.twofold.util.LocaleProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
class ApplicationModule {
    @Singleton
    @Provides
    fun dispatcherProvider(): DispatcherProvider = DispatcherProvider()

    @Singleton
    @Provides
    fun dateTimeProvider(): DateTimeProvider = DateTimeProvider()

    @Singleton
    @Provides
    fun idProvider(): IdProvider = IdProvider()

    @Singleton
    @Provides
    fun localeProvider(): LocaleProvider = LocaleProvider()

    @Singleton
    @Provides
    fun appDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "twofold.db").build()

    @Singleton
    @Provides
    fun driveClient(tokens: AccessTokenProvider, dispatcherProvider: DispatcherProvider): DriveClient =
        RestDriveClient(OkHttpClient(), tokens, "https://www.googleapis.com/".toHttpUrl(), dispatcherProvider.io)
}
