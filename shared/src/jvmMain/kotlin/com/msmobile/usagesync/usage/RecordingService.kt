package com.msmobile.usagesync.usage

import com.msmobile.usagesync.apps.SeenAppCatalog
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Records usage for as long as [run] is active. */
class RecordingService @Inject constructor(
    private val monitor: UsageMonitor,
    private val recorder: UsageRecorder,
    private val catalog: SeenAppCatalog,
    private val dateTimeProvider: DateTimeProvider,
) {
    suspend fun run() = coroutineScope {
        val signals = Channel<UsageSignal>(Channel.UNLIMITED)
        catalog.load()
        recorder.start(now())
        monitor.start { signals.trySend(it) }
        launch {
            while (true) {
                delay(TICK_MS)
                signals.send(UsageSignal.Tick(now(), monitor.lastInput(), monitor.isDisplayKeptOn()))
                // The app behind a window is not always known the moment it opens, so look again.
                signals.send(UsageSignal.ForegroundChanged(now(), monitor.currentApp()))
            }
        }
        for (signal in signals) recorder.accept(signal)
    }

    private fun now(): Long = dateTimeProvider.nowDate().time

    private companion object {
        const val TICK_MS = 10_000L
    }
}
