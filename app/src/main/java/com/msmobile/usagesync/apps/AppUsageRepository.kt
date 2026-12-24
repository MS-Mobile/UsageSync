package com.msmobile.usagesync.apps

import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.totals.IntervalMerger
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject

class AppUsageRepository @Inject constructor(
    private val store: SessionStore,
    private val catalog: AppCatalog,
    private val merger: IntervalMerger,
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) {
    /** Today's apps on one device, most used first. */
    suspend fun today(deviceId: String): List<AppUsage> = withContext(dispatcherProvider.io) {
        val day = DayRange.local(dateTimeProvider.nowDate().time, dateTimeProvider.zoneId())
        val syncedNames = store.appNames()
        store.sessions(deviceId, day)
            .groupBy({ it.app }, { it.interval })
            .map { (app, intervals) ->
                AppUsage(
                    app = app,
                    name = catalog.name(app) ?: syncedNames[app] ?: app,
                    icon = catalog.icon(app),
                    time = merger.union(intervals.mapNotNull { it.clipTo(day) }).sumOf { it.length },
                )
            }
            .sortedWith(compareByDescending<AppUsage> { it.time }.thenBy { it.name })
    }
}
