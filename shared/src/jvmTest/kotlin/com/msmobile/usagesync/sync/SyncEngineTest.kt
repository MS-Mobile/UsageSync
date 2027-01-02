package com.msmobile.usagesync.sync

import com.msmobile.usagesync.apps.AppCatalog
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.drive.DriveAuthException
import com.msmobile.usagesync.drive.DriveFullException
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.usage.Session
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.IOException
import java.time.LocalDate

class SyncEngineTest {
    private val drive = FakeDrive()
    private val codec = SyncCodec()
    private val catalog = mock<AppCatalog> { on { name("app") } doReturn "My app" }
    private val date = LocalDate.of(2026, 12, 23)
    private val start = DayRange.utc(date).start
    private val now = start + 10_000
    private val everything = Interval(0, Long.MAX_VALUE)
    private val phone = Device("aa", "Phone", DeviceKind.PHONE, now)
    private val tablet = Device("bb", "Tablet", DeviceKind.TABLET, now)

    @Test
    fun `two devices see each other's sessions`() = runBlocking {
        val phoneStore = storeWith(phone, session(100, 200))
        val tabletStore = storeWith(tablet, session(150, 300))

        assertEquals(SyncStatus.OK, engine(phoneStore).sync(phone, now))
        engine(tabletStore).sync(tablet, now)
        engine(phoneStore).sync(phone, now)

        assertEquals(listOf(session(150, 300)), phoneStore.sessions("bb", everything))
        assertEquals(listOf(session(100, 200)), tabletStore.sessions("aa", everything))
        assertEquals(listOf(tablet), phoneStore.devices())
        assertEquals(mapOf("app" to "My app"), phoneStore.appNames())
        assertNull(phoneStore.state().dirtyFrom)
    }

    @Test
    fun `unchanged data is neither uploaded nor downloaded again`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        drive.put("usage_bb_$date.json", codec.encodeUsage("bb", date, listOf(session(1, 2))))
        engine(store).sync(phone, now)
        val writes = drive.writes
        val downloads = drive.downloads

        store.updateState { it.copy(dirtyFrom = start) }
        engine(store).sync(phone, now)

        assertEquals(writes, drive.writes)
        assertEquals(downloads, drive.downloads)
    }

    @Test
    fun `a device is new until the next sync`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        val engine = engine(store)
        engine.sync(phone, now)
        assertFalse(engine.hasNewDevice(phone.id))

        engine(storeWith(tablet, session(150, 300))).sync(tablet, now)
        assertTrue(engine.hasNewDevice(phone.id))

        engine.sync(phone, now)
        assertFalse(engine.hasNewDevice(phone.id))
    }

    @Test
    fun `looking for a new device while offline or signed out finds none`() = runBlocking {
        val engine = engine(storeWith(phone, session(100, 200)))
        drive.failure = IOException()
        assertFalse(engine.hasNewDevice(phone.id))
        drive.failure = DriveAuthException()
        assertFalse(engine.hasNewDevice(phone.id))
    }

    @Test
    fun `days recorded offline are uploaded later`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        engine(store).sync(phone, now)

        val nextDay = DayRange.utc(date.plusDays(1)).start
        store.saveCollected("aa", now, listOf(Session("app", nextDay + 5, nextDay + 9))) { it.copy(dirtyFrom = now) }
        drive.failure = IOException()
        assertEquals(SyncStatus.NETWORK_ERROR, engine(store).sync(phone, nextDay + 20))
        assertNotNull(store.state().dirtyFrom)

        drive.failure = null
        engine(store).sync(phone, nextDay + 20)
        assertNotNull(drive.content("usage_aa_${date.plusDays(1)}.json"))
    }

    @Test
    fun `reinstall restores history before uploading`() = runBlocking {
        val oldDate = date.minusDays(30)
        val old = DayRange.utc(oldDate).start.let { Session("app", it, it + 50) }
        drive.put("usage_aa_$oldDate.json", codec.encodeUsage("aa", oldDate, listOf(old)))
        drive.put("usage_aa_$date.json", codec.encodeUsage("aa", date, listOf(session(10, 20), session(100, 200))))

        val reinstalled = storeWith(phone, session(100, 200), session(300, 400))
        engine(reinstalled).sync(phone, now)

        val expected = listOf(old, session(10, 20), session(100, 200), session(300, 400))
        assertEquals(expected, reinstalled.sessions("aa", everything))
        assertEquals(expected.drop(1), codec.decodeUsage(drive.content("usage_aa_$date.json")!!))
    }

    @Test
    fun `a day that became empty is cleared on Drive`() = runBlocking {
        val store = storeWith(phone, session(100, 200))
        engine(store).sync(phone, now)
        store.saveCollected("aa", start, emptyList()) { it.copy(dirtyFrom = start) }
        engine(store).sync(phone, now)
        assertEquals(emptyList<Session>(), codec.decodeUsage(drive.content("usage_aa_$date.json")!!))
    }

    @Test
    fun `own duplicate files are reduced to the newest`() = runBlocking {
        repeat(2) { drive.put("usage_aa_$date.json", codec.encodeUsage("aa", date, listOf(session(100, 200)))) }
        engine(storeWith(phone, session(100, 200))).sync(phone, now)
        assertEquals(1, drive.count("usage_aa_$date.json"))
    }

    @Test
    fun `damaged or newer files keep the last good copy`() = runBlocking {
        val store = storeWith(phone)
        drive.put("usage_bb_$date.json", codec.encodeUsage("bb", date, listOf(session(1, 2))))
        engine(store).sync(phone, now)

        drive.put("usage_bb_$date.json", "broken")
        assertEquals(SyncStatus.UNREADABLE_FILE, engine(store).sync(phone, now))
        drive.put("usage_bb_$date.json", """{"schema":9}""")
        assertEquals(SyncStatus.UPDATE_REQUIRED, engine(store).sync(phone, now))
        assertEquals(listOf(session(1, 2)), store.sessions("bb", everything))
    }

    @Test
    fun `sign-in and storage problems are reported`() = runBlocking {
        val store = storeWith(phone)
        drive.failure = DriveAuthException()
        assertEquals(SyncStatus.NEEDS_SIGN_IN, engine(store).sync(phone, now))
        drive.failure = DriveFullException()
        assertEquals(SyncStatus.DRIVE_FULL, engine(store).sync(phone, now))
        assertNull(store.state().lastSyncAt)
    }

    @Test
    fun `removing a device clears it everywhere`() = runBlocking {
        val phoneStore = storeWith(phone, session(100, 200))
        val tabletStore = storeWith(tablet, session(150, 300))
        engine(tabletStore).sync(tablet, now)
        engine(phoneStore).sync(phone, now)
        engine(tabletStore).sync(tablet, now)

        engine(phoneStore).removeDevice("bb")

        assertEquals(emptyList<Device>(), phoneStore.devices())
        assertNull(drive.content("device_bb.json"))
        assertNull(drive.content("usage_bb_$date.json"))

        engine(tabletStore).removeDevice("aa")
        assertEquals(emptyList<Device>(), tabletStore.devices())
    }

    @Test
    fun `a device taken off Drive keeps its history and uploads all of it when added again`() = runBlocking {
        val oldDate = date.minusDays(3)
        val old = DayRange.utc(oldDate).start.let { Session("app", it, it + 50) }
        val store = storeWith(phone, old, session(100, 200))
        engine(storeWith(tablet, session(150, 300))).sync(tablet, now)
        engine(store).sync(phone, now)

        store.updateState { it.copy(isDeviceAdded = false) }
        assertEquals(SyncStatus.OK, engine(store).sync(phone, now))
        assertNull(drive.content("device_aa.json"))
        assertNull(drive.content("usage_aa_$date.json"))
        assertEquals(listOf(old, session(100, 200)), store.sessions("aa", everything))
        assertEquals(listOf(tablet), store.devices())

        store.updateState { it.copy(isDeviceAdded = true) }
        engine(store).sync(phone, now)
        assertNotNull(drive.content("device_aa.json"))
        assertNotNull(drive.content("usage_aa_$oldDate.json"))
        assertNotNull(drive.content("usage_aa_$date.json"))
    }

    private fun engine(store: SessionStore) = SyncEngine(drive, store, codec, catalog) { _, _ -> }

    private fun session(from: Long, to: Long) = Session("app", start + from, start + to)

    private suspend fun storeWith(device: Device, vararg sessions: Session) = testStore().also { store ->
        store.saveCollected(device.id, 0, sessions.toList()) { state ->
            state.copy(collectedAt = now, dirtyFrom = sessions.minOfOrNull { it.start })
        }
    }
}
