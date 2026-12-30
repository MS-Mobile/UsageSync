package com.msmobile.usagesync.apps

import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.IntervalMerger
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Today's time per app on one or more devices. The same app on two devices at once counts once. */
class AppUsageRepository @Inject constructor(
    private val store: SessionStore,
    private val catalog: AppCatalog,
    private val merger: IntervalMerger,
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) {
    /** Every app used, most used first. */
    suspend fun today(deviceIds: List<String>): List<AppUsage> = withContext(dispatcherProvider.io) {
        val syncedNames = store.appNames()
        usage(deviceIds).map { (app, intervals) ->
            AppUsage(app, name(app, syncedNames), catalog.icon(app), intervals.sumOf { it.length })
        }
    }

    suspend fun top(deviceIds: List<String>, count: Int): TopApps = withContext(dispatcherProvider.io) {
        val syncedNames = store.appNames()
        val usage = usage(deviceIds)
        TopApps(
            apps = usage.take(count).map { (app, intervals) ->
                TopApps.AppTime(app, name(app, syncedNames), intervals.sumOf { it.length })
            },
            otherTime = merger.union(usage.drop(count).flatMap { it.second }).sumOf { it.length },
        )
    }

    /** What was used on one device, in the order it was opened. */
    suspend fun slices(deviceId: String): List<AppSlice> = withContext(dispatcherProvider.io) {
        val syncedNames = store.appNames()
        usage(listOf(deviceId))
            .flatMap { (app, intervals) -> intervals.map { AppSlice(app, name(app, syncedNames), it) } }
            .sortedBy { it.interval.start }
    }

    private suspend fun usage(deviceIds: List<String>): List<Pair<String, List<Interval>>> {
        val day = DayRange.local(dateTimeProvider.nowDate().time, dateTimeProvider.zoneId())
        return deviceIds.flatMap { store.sessions(it, day) }
            .groupBy({ it.app }, { it.interval })
            .map { (app, intervals) -> app to merger.union(intervals.mapNotNull { it.clipTo(day) }) }
            .sortedWith(compareByDescending<Pair<String, List<Interval>>> { (_, used) -> used.sumOf { it.length } }.thenBy { it.first })
    }

    private fun name(app: String, syncedNames: Map<String, String>) = catalog.name(app) ?: syncedNames[app] ?: app
}
