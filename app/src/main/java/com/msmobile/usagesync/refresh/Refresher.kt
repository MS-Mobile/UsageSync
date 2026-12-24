package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.usage.UsageCollector
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    suspend fun refresh(): SyncStatus = lock.withLock {
        _isRefreshing.value = true
        try {
            widgetUpdater.update()
            val now = dateTimeProvider.nowDate().time
            collector.collect(ownDevice.id, now)
            redraw() // Local numbers appear without waiting for the network.
            syncEngine.sync(ownDevice.current(), now)
        } finally {
            _isRefreshing.value = false
            // Also when cancelled, or the widget would keep showing progress.
            withContext(NonCancellable) { redraw() }
        }
    }

    private suspend fun redraw() {
        totals.reload()
        widgetUpdater.update()
    }
}
