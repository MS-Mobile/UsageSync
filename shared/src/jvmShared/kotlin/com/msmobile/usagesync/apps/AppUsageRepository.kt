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
    private val matcher: AppMatcher,
    private val merger: IntervalMerger,
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) {
    /** Every app used, most used first. */
    suspend fun today(deviceIds: List<String>): List<AppUsage> = withContext(dispatcherProvider.io) {
        usage(deviceIds).map { AppUsage(it.app, it.name, it.ids.firstNotNullOfOrNull(catalog::icon), it.time) }
    }

    suspend fun top(deviceIds: List<String>, count: Int): TopApps = withContext(dispatcherProvider.io) {
        val usage = usage(deviceIds)
        TopApps(
            apps = usage.take(count).map { TopApps.AppTime(it.app, it.name, it.time, it.ids.toSet()) },
            otherTime = merger.union(usage.drop(count).flatMap { it.intervals }).sumOf { it.length },
        )
    }

    /** What was used on one device, in the order it was opened. */
    suspend fun slices(deviceId: String): List<AppSlice> = withContext(dispatcherProvider.io) {
        usage(listOf(deviceId))
            .flatMap { used -> used.intervals.map { AppSlice(used.app, used.name, it) } }
            .sortedBy { it.interval.start }
    }

    private suspend fun usage(deviceIds: List<String>): List<UsedApp> {
        val day = DayRange.local(dateTimeProvider.nowDate().time, dateTimeProvider.zoneId())
        val intervals = deviceIds.flatMap { store.sessions(it, day) }
            .groupBy({ it.app }, { it.interval })
            .mapValues { (_, used) -> merger.union(used.mapNotNull { it.clipTo(day) }) }
        val syncedNames = store.appNames()
        val installedNames = intervals.keys.associateWith(catalog::name)
        val names = installedNames.mapValues { (app, name) -> name ?: syncedNames[app] ?: app }

        // An app is shown the way this device knows it, or else the way it is used most.
        val preferred = compareBy<String> { installedNames[it] == null }
            .thenByDescending { app -> intervals.getValue(app).sumOf { it.length } }
            .thenBy { it }
        return matcher.group(names)
            .map { it.sortedWith(preferred) }
            .map { ids -> UsedApp(ids, names.getValue(ids.first()), merger.union(ids.flatMap(intervals::getValue))) }
            .sortedWith(compareByDescending(UsedApp::time).thenBy(UsedApp::app))
    }

    /** [ids] has more than one when the app has another ID on another device. */
    private class UsedApp(val ids: List<String>, val name: String, val intervals: List<Interval>) {
        val app = ids.first()
        val time = intervals.sumOf { it.length }
    }
}
