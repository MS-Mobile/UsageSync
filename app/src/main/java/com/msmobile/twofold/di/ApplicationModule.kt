package com.msmobile.twofold.di

import com.msmobile.twofold.util.DateTimeProvider
import com.msmobile.twofold.util.DispatcherProvider
import com.msmobile.twofold.util.IdProvider
import com.msmobile.twofold.util.LocaleProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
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
}
