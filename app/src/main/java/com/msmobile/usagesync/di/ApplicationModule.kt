package com.msmobile.usagesync.di

import android.content.Context
import androidx.room.Room
import com.msmobile.usagesync.drive.AccessTokenProvider
import com.msmobile.usagesync.drive.DriveClient
import com.msmobile.usagesync.drive.RestDriveClient
import com.msmobile.usagesync.storage.AppDatabase
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import com.msmobile.usagesync.util.IdProvider
import com.msmobile.usagesync.util.LocaleProvider
import com.msmobile.usagesync.util.Logger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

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
        Room.databaseBuilder(context, AppDatabase::class.java, "usagesync.db").build()

    @Singleton
    @Provides
    fun driveClient(
        tokens: AccessTokenProvider,
        dispatcherProvider: DispatcherProvider,
        logger: Logger,
    ): DriveClient =
        RestDriveClient(
            // The default of 10 seconds has been too short for some Drive answers.
            http = OkHttpClient.Builder().readTimeout(30.seconds).build(),
            tokens = tokens,
            baseUrl = "https://www.googleapis.com/".toHttpUrl(),
            dispatcher = dispatcherProvider.io,
            logger = logger,
        )
}
