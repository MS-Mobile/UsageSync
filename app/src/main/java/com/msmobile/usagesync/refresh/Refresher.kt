package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.usage.UsageCollector
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Collect, sync, redraw. The lock keeps the periodic job and a manual refresh from overlapping. */
@Singleton
class Refresher @Inject constructor(
    private val collector: UsageCollector,
    private val syncEngine: SyncEngine,
    private val ownDevice: OwnDevice,
    private val totals: TotalsRepository,
    private val widgetUpdater: WidgetUpdater,
    private val dateTimeProvider: DateTimeProvider,
) {
    private val lock = Mutex()

    suspend fun refresh(): SyncStatus = lock.withLock {
        try {
            val now = dateTimeProvider.nowDate().time
            collector.collect(ownDevice.id, now)
            redraw() // Local numbers appear without waiting for the network.
            syncEngine.sync(ownDevice.current(), now)
        } finally {
            redraw()
        }
    }

    private suspend fun redraw() {
        totals.reload()
        widgetUpdater.update()
    }
}
