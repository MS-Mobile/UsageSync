package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class RefresherTest {
    /** What the widget showed at each redraw: true while refreshing. */
    private val drawn = mutableListOf<Boolean>()
    private val syncResult = CompletableDeferred<SyncStatus>()

    @Test
    fun `the widget shows progress until the refresh ends`() = runTest(UnconfinedTestDispatcher()) {
        val refresher = createRefresher()
        val job = launch { refresher.refresh() }
        assertEquals(listOf(true, true), drawn)
        syncResult.complete(SyncStatus.OK)
        job.join()
        assertEquals(listOf(true, true, false), drawn)
    }

    @Test
    fun `a cancelled refresh does not leave the widget showing progress`() = runTest(UnconfinedTestDispatcher()) {
        val refresher = createRefresher()
        launch { refresher.refresh() }.cancelAndJoin()
        assertEquals(false, drawn.last())
    }

    private fun createRefresher(): Refresher {
        val device = Device("aa", "Phone", DeviceKind.PHONE, 0)
        val engine = mock<SyncEngine> { onBlocking { sync(any(), any()) } doSuspendableAnswer { syncResult.await() } }
        val ownDevice = mock<OwnDevice> {
            on { id } doReturn "aa"
            onBlocking { current() } doReturn device
        }
        val time = mock<DateTimeProvider> { on { nowDate() } doReturn Date(0) }
        lateinit var refresher: Refresher
        // A real redraw suspends, and so fails when the coroutine is already cancelled.
        val updater = WidgetUpdater {
            yield()
            drawn += refresher.isRefreshing.value
        }
        refresher = Refresher(mock(), engine, ownDevice, mock(), updater, time)
        return refresher
    }
}
