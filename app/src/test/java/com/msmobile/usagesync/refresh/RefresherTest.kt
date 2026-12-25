package com.msmobile.usagesync.refresh

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class RefresherTest {
    private var redraws = 0
    private val syncResult = CompletableDeferred<SyncStatus>()

    @Test
    fun `the widget redraws before and after the sync`() = runTest(UnconfinedTestDispatcher()) {
        val refresher = createRefresher()
        val job = launch { refresher.refresh() }
        assertEquals(1, redraws)
        syncResult.complete(SyncStatus.OK)
        job.join()
        assertEquals(2, redraws)
    }

    private fun createRefresher(): Refresher {
        val device = Device("aa", "Phone", DeviceKind.PHONE, 0)
        val engine = mock<SyncEngine> { onBlocking { sync(any(), any()) } doSuspendableAnswer { syncResult.await() } }
        val ownDevice = mock<OwnDevice> {
            on { id } doReturn "aa"
            onBlocking { current() } doReturn device
        }
        val time = mock<DateTimeProvider> { on { nowDate() } doReturn Date(0) }
        return Refresher(mock(), engine, ownDevice, mock(), { redraws++ }, time)
    }
}
