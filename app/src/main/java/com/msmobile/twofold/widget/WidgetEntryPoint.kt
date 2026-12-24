package com.msmobile.twofold.widget

import com.msmobile.twofold.refresh.RefreshScheduler
import com.msmobile.twofold.today.TodayUiStateMapper
import com.msmobile.twofold.totals.TotalsRepository
import com.msmobile.twofold.util.DateTimeProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun totalsRepository(): TotalsRepository
    fun mapper(): TodayUiStateMapper
    fun dateTimeProvider(): DateTimeProvider
    fun refreshScheduler(): RefreshScheduler
}
