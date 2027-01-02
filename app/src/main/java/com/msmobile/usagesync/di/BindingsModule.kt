package com.msmobile.usagesync.di

import com.msmobile.usagesync.apps.AppCatalog
import com.msmobile.usagesync.apps.SystemAppCatalog
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceIdentity
import com.msmobile.usagesync.device.SystemDeviceChecks
import com.msmobile.usagesync.device.SystemDeviceIdentity
import com.msmobile.usagesync.drive.AccessTokenProvider
import com.msmobile.usagesync.drive.DriveSignIn
import com.msmobile.usagesync.drive.GoogleAuthorization
import com.msmobile.usagesync.platform.AutoStart
import com.msmobile.usagesync.platform.SystemAutoStart
import com.msmobile.usagesync.refresh.RefreshScheduler
import com.msmobile.usagesync.refresh.WidgetUpdater
import com.msmobile.usagesync.refresh.WorkRefreshScheduler
import com.msmobile.usagesync.usage.SystemUsageEventSource
import com.msmobile.usagesync.usage.UsageEventSource
import com.msmobile.usagesync.util.Logger
import com.msmobile.usagesync.util.SystemLogger
import com.msmobile.usagesync.widget.GlanceWidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@InstallIn(SingletonComponent::class)
@Module
interface BindingsModule {
    @Binds
    fun usageEventSource(source: SystemUsageEventSource): UsageEventSource

    @Binds
    fun accessTokenProvider(authorization: GoogleAuthorization): AccessTokenProvider

    @Binds
    fun driveSignIn(authorization: GoogleAuthorization): DriveSignIn

    @Binds
    fun widgetUpdater(updater: GlanceWidgetUpdater): WidgetUpdater

    @Binds
    fun appCatalog(catalog: SystemAppCatalog): AppCatalog

    @Binds
    fun deviceChecks(checks: SystemDeviceChecks): DeviceChecks

    @Binds
    fun deviceIdentity(identity: SystemDeviceIdentity): DeviceIdentity

    @Binds
    fun refreshScheduler(scheduler: WorkRefreshScheduler): RefreshScheduler

    @Binds
    fun logger(logger: SystemLogger): Logger

    @Binds
    fun autoStart(autoStart: SystemAutoStart): AutoStart
}
