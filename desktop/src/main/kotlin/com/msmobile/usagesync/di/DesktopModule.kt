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
import com.msmobile.usagesync.drive.DesktopAuthorization
import com.msmobile.usagesync.drive.DriveSignIn
import com.msmobile.usagesync.drive.EncryptedTokenVault
import com.msmobile.usagesync.drive.OAuthClient
import com.msmobile.usagesync.platform.AutoStart
import com.msmobile.usagesync.platform.DesktopPlatform
import com.msmobile.usagesync.platform.Platform
import com.msmobile.usagesync.platform.WindowsAutoStart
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
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import com.msmobile.usagesync.util.Logger
import dagger.Binds
import dagger.Module
import dagger.Provides
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.awt.Desktop
import java.net.URI
import java.util.Properties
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
    @Binds fun autoStart(autoStart: WindowsAutoStart): AutoStart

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
        @Singleton
        fun desktopAuthorization(
            directories: AppDirectories,
            dateTimeProvider: DateTimeProvider,
            dispatcherProvider: DispatcherProvider,
        ): DesktopAuthorization {
            val values = Properties().apply {
                DesktopModule::class.java.getResourceAsStream("/oauth.properties")!!.use(::load)
            }
            return DesktopAuthorization(
                http = OkHttpClient(),
                client = OAuthClient(
                    id = values.getProperty("clientId"),
                    secret = values.getProperty("clientSecret"),
                    authUrl = "https://accounts.google.com/o/oauth2/v2/auth".toHttpUrl(),
                    tokenUrl = "https://oauth2.googleapis.com/token".toHttpUrl(),
                ),
                vault = EncryptedTokenVault(directories.data.resolve("drive.token")),
                dateTimeProvider = dateTimeProvider,
                dispatcher = dispatcherProvider.io,
                openBrowser = { Desktop.getDesktop().browse(URI(it)) },
            )
        }

        @Provides
        fun accessTokenProvider(authorization: DesktopAuthorization): AccessTokenProvider = authorization

        @Provides
        fun driveSignIn(authorization: DesktopAuthorization): DriveSignIn = authorization
    }
}
