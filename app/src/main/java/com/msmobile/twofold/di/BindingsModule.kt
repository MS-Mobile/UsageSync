package com.msmobile.twofold.di

import com.msmobile.twofold.drive.AccessTokenProvider
import com.msmobile.twofold.drive.GoogleAuthorization
import com.msmobile.twofold.refresh.WidgetUpdater
import com.msmobile.twofold.usage.SystemUsageEventSource
import com.msmobile.twofold.usage.UsageEventSource
import com.msmobile.twofold.widget.GlanceWidgetUpdater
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
