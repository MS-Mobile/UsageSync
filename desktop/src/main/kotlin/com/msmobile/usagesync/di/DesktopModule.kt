package com.msmobile.usagesync.di

import androidx.compose.ui.window.TrayState
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.msmobile.usagesync.AppDirectories
import com.msmobile.usagesync.apps.AppCatalog
import com.msmobile.usagesync.apps.SeenAppCatalog
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceIdentity
import com.msmobile.usagesync.device.WindowsDeviceChecks
import com.msmobile.usagesync.device.WindowsDeviceIdentity
import com.msmobile.usagesync.drive.AccessTokenProvider
import com.msmobile.usagesync.drive.Consent
import com.msmobile.usagesync.drive.DriveAuthException
import com.msmobile.usagesync.drive.DriveSignIn
import com.msmobile.usagesync.platform.DesktopPlatform
import com.msmobile.usagesync.platform.Platform
import com.msmobile.usagesync.refresh.RefreshLoop
import com.msmobile.usagesync.refresh.RefreshScheduler
import com.msmobile.usagesync.refresh.WidgetUpdater
import com.msmobile.usagesync.storage.AppDatabase
import com.msmobile.usagesync.usage.RecordedUsageEventSource
import com.msmobile.usagesync.usage.RecorderDao
import com.msmobile.usagesync.usage.RecorderDatabase
import com.msmobile.usagesync.usage.UsageEventSource
import com.msmobile.usagesync.usage.UsageMonitor
import com.msmobile.usagesync.usage.WindowsUsageMonitor
import com.msmobile.usagesync.util.Logger
import dagger.Binds
import dagger.Module
import dagger.Provides
import java.io.IOException
import javax.inject.Singleton

@Module(includes = [SharedModule::class])
interface DesktopModule {
    @Binds fun usageMonitor(monitor: WindowsUsageMonitor): UsageMonitor
    @Binds fun usageEventSource(source: RecordedUsageEventSource): UsageEventSource
    @Binds fun appCatalog(catalog: SeenAppCatalog): AppCatalog
    @Binds fun deviceChecks(checks: WindowsDeviceChecks): DeviceChecks
    @Binds fun deviceIdentity(identity: WindowsDeviceIdentity): DeviceIdentity
    @Binds fun refreshScheduler(loop: RefreshLoop): RefreshScheduler
    @Binds fun platform(platform: DesktopPlatform): Platform

    companion object {
        /** The widget follows the totals by itself. */
        @Provides fun widgetUpdater() = WidgetUpdater { }

        @Provides @Singleton fun trayState() = TrayState()

        @Provides
        fun logger() = Logger { message, cause ->
            System.err.println(message)
            cause?.printStackTrace()
        }

        @Provides
        fun appDatabase(directories: AppDirectories): RoomDatabase.Builder<AppDatabase> =
            Room.databaseBuilder<AppDatabase>(directories.data.resolve("usagesync.db").toString())
                .setDriver(BundledSQLiteDriver())

        @Provides
        @Singleton
        fun recorderDao(directories: AppDirectories): RecorderDao =
            Room.databaseBuilder<RecorderDatabase>(directories.data.resolve("usage_events.db").toString())
                .setDriver(BundledSQLiteDriver())
                .build()
                .recorderDao()

        @Provides
        fun accessTokenProvider(): AccessTokenProvider = object : AccessTokenProvider {
            override suspend fun token(): String = throw DriveAuthException()
            override suspend fun invalidate(token: String) = Unit
        }

        @Provides
        fun driveSignIn(): DriveSignIn = object : DriveSignIn {
            override suspend fun connect(): Consent? = throw IOException("Not available yet")
        }
    }
}
