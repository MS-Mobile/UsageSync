package com.msmobile.usagesync.totals

import com.msmobile.usagesync.apps.AppUsageRepository
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TotalsRepository @Inject constructor(
    private val store: SessionStore,
    private val ownDevice: OwnDevice,
    private val checks: DeviceChecks,
    private val merger: IntervalMerger,
    private val dateTimeProvider: DateTimeProvider,
    private val appUsage: AppUsageRepository,
) {
    private val _today = MutableStateFlow<TodaySummary?>(null)
    val today: StateFlow<TodaySummary?> = _today

    suspend fun reload() {
        val now = dateTimeProvider.nowDate().time
        val day = DayRange.local(now, dateTimeProvider.zoneId())
        val devices = listOf(ownDevice.current()) + store.devices()
        val totals = merger.totals(
            devices.associate { device -> device.id to store.sessions(device.id, day).map { it.interval } },
            day,
        )
        val state = store.state()
        _today.value = TodaySummary(
            combined = totals.combined,
            overlap = totals.overlap,
            devices = devices.map {
                TodaySummary.DeviceTotal(
                    device = it,
                    total = totals.perDevice.getValue(it.id),
                    usage = totals.usage.getValue(it.id),
                    slices = appUsage.slices(it.id),
                )
            },
            shared = totals.shared,
            dayStart = day.start,
            calculatedAt = now,
            hasUsageAccess = checks.hasUsageAccess(),
            syncStatus = state.syncStatus,
            lastSyncAt = state.lastSyncAt,
            topApps = appUsage.top(devices.map { it.id }, TOP_APPS),
        )
    }

    private companion object {
        const val TOP_APPS = 3
    }
}
