package com.msmobile.usagesync.totals

import android.app.Application
import com.msmobile.usagesync.apps.AppCatalog
import com.msmobile.usagesync.apps.AppUsageRepository
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.storage.testStore
import com.msmobile.usagesync.usage.Session
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.DispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TotalsRepositoryTest {
    private val minute = 60_000L

    @Test
    fun `reload merges both devices for the local day`() = runBlocking {
        val now = Instant.parse("2026-12-24T01:00:00Z").toEpochMilli() // 22:00 in Sao Paulo
        val evening = now - 120 * minute
        val phone = Device("aa", "Phone", DeviceKind.PHONE, now)
        val tablet = Device("bb", "Tablet", DeviceKind.TABLET, now)
        val store = testStore()
        store.insert("bb", listOf(Session("youtube", evening, evening + 60 * minute)))
        store.insert("aa", listOf(Session("browser", evening + 40 * minute, evening + 90 * minute)))
        store.saveDevice(tablet, "device_bb.json", "x")

        val ownDevice = mock<OwnDevice> { onBlocking { current() } doReturn phone }
        val checks = mock<DeviceChecks> { on { hasUsageAccess() } doReturn true }
        val time = mock<DateTimeProvider> {
            on { nowDate() } doReturn Date(now)
            on { zoneId() } doReturn ZoneId.of("America/Sao_Paulo")
        }
        val dispatchers = DispatcherProvider(Dispatchers.Unconfined, Dispatchers.Unconfined)
        val appUsage = AppUsageRepository(store, mock<AppCatalog>(), IntervalMerger(), time, dispatchers)
        val repository = TotalsRepository(store, ownDevice, checks, IntervalMerger(), time, appUsage)
        repository.reload()

        val summary = requireNotNull(repository.today.value)
        assertEquals(90 * minute, summary.combined)
        assertEquals(20 * minute, summary.overlap)
        assertEquals(listOf(50 * minute, 60 * minute), summary.devices.map { it.total })
        assertEquals(listOf("youtube", "browser"), summary.topApps.apps.map { it.name })
        assertEquals(listOf(phone, tablet), summary.devices.map { it.device })
    }
}
