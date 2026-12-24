package com.msmobile.usagesync.di

import com.msmobile.usagesync.drive.AccessTokenProvider
import com.msmobile.usagesync.drive.GoogleAuthorization
import com.msmobile.usagesync.refresh.WidgetUpdater
import com.msmobile.usagesync.usage.SystemUsageEventSource
import com.msmobile.usagesync.usage.UsageEventSource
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
    fun widgetUpdater(updater: GlanceWidgetUpdater): WidgetUpdater
}
