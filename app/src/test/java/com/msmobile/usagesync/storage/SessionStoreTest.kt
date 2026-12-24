package com.msmobile.usagesync.storage

import android.app.Application
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.usage.Session
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SessionStoreTest {
    private val store = testStore()
    private val all = Interval(0, 10_000)

    @Test
    fun `saveCollected replaces only sessions starting at or after the point`() = runBlocking {
        store.saveCollected("a", 0, listOf(Session("x", 10, 40), Session("y", 20, 50, open = true))) { it }
        store.saveCollected("a", 20, listOf(Session("y", 20, 90))) { it.copy(collectedAt = 90) }

        assertEquals(listOf(Session("x", 10, 40), Session("y", 20, 90)), store.sessions("a", all))
        assertEquals(90L, store.state().collectedAt)
    }

    @Test
    fun `sessions returns those overlapping the range`() = runBlocking {
        store.insert("a", listOf(Session("x", 0, 10), Session("x", 5, 15), Session("x", 20, 30)))
        assertEquals(listOf(Session("x", 5, 15)), store.sessions("a", Interval(10, 20)))
    }

    @Test
    fun `replaceRemoteDay swaps that day and records the checksum`() = runBlocking {
        store.insert("b", listOf(Session("x", 5, 9), Session("x", 100, 110)))
        store.replaceRemoteDay("b", Interval(0, 50), listOf(Session("z", 7, 8)), mapOf("z" to "Zed"), "file", "md5")

        assertEquals(listOf(Session("z", 7, 8), Session("x", 100, 110)), store.sessions("b", all))
        assertEquals(mapOf("file" to "md5"), store.remoteChecksums())
        assertEquals(mapOf("z" to "Zed"), store.appNames())
    }

    @Test
    fun `widget opacity starts solid and follows changes`() = runBlocking {
        assertEquals(100, store.widgetOpacity.first())
        store.updateState { it.copy(widgetOpacity = 40) }
        assertEquals(40, store.widgetOpacity.first())
    }

    @Test
    fun `deleteDevice removes everything about it`() = runBlocking {
        store.insert("b", listOf(Session("x", 5, 9)))
        store.saveDevice(Device("b", "Tablet", DeviceKind.TABLET, 1), "file", "md5")
        store.deleteDevice("b")

        assertEquals(emptyList<Session>(), store.sessions("b", all))
        assertEquals(emptyList<Device>(), store.devices())
        assertEquals(emptyMap<String, String>(), store.remoteChecksums())
    }
}
