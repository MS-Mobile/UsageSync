package com.msmobile.usagesync.widget

import com.msmobile.usagesync.refresh.RefreshScheduler
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun totalsRepository(): TotalsRepository
    fun sessionStore(): SessionStore
    fun mapper(): TodayUiStateMapper
    fun dateTimeProvider(): DateTimeProvider
    fun refreshScheduler(): RefreshScheduler
    fun refresher(): Refresher
}
