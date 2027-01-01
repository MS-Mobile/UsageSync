package com.msmobile.usagesync.apps

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TodaySummary
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.time.ZoneOffset

class DeviceAppsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val minute = 60_000L
    private val today = MutableStateFlow<TodaySummary?>(null)

    @Test
    fun `shows the chosen device and its apps, loading totals when missing`() {
        val apps = listOf(
            AppUsage("a", "YouTube", null, 80 * minute),
            AppUsage("b", "Chrome", null, 20 * minute),
            AppUsage("c", "Camera", null, 5_000),
        )
        val state = createViewModel("bb", apps).uiState.value

        assertEquals("Tablet", state.device?.name)
        assertEquals(listOf("1h 20m", "20m", "<1m"), state.apps?.map { it.time })
        assertEquals(listOf(1f, 0.25f), state.apps?.take(2)?.map { it.share })
        assertEquals(listOf(1, 0, null), state.apps?.map { it.rank })
    }

    @Test
    fun `a device without usage has an empty list`() {
        assertEquals(emptyList<Any>(), createViewModel("bb", emptyList()).uiState.value.apps)
    }

    @Test
    fun `without a device it shows the combined time and apps from all of them`() {
        val state = createViewModel(null, listOf(AppUsage("a", "YouTube", null, minute))).uiState.value
        assertEquals("1h 40m", state.combined)
        assertEquals(listOf("YouTube"), state.apps?.map { it.name })
    }

    private fun createViewModel(deviceId: String?, apps: List<AppUsage>): DeviceAppsViewModel {
        val totals = mock<TotalsRepository> {
            on { this.today } doReturn this@DeviceAppsViewModelTest.today
            onBlocking { reload() } doSuspendableAnswer { this@DeviceAppsViewModelTest.today.value = summary() }
        }
        val usage = mock<AppUsageRepository> { onBlocking { today(deviceId?.let(::listOf) ?: listOf("aa", "bb")) } doReturn apps }
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        return DeviceAppsViewModel(deviceId, totals, usage, TodayUiStateMapper(), time)
    }

    private fun summary() = TodaySummary(
        combined = 100 * minute,
        overlap = 0,
        devices = listOf(
            TodaySummary.DeviceTotal(Device("aa", "Phone", DeviceKind.PHONE, minute), 0, emptyList()),
            TodaySummary.DeviceTotal(Device("bb", "Tablet", DeviceKind.TABLET, minute), 100 * minute, emptyList()),
        ),
        shared = emptyList(),
        dayStart = 0,
        calculatedAt = minute,
        hasUsageAccess = true,
        syncStatus = SyncStatus.OK,
        topApps = TopApps(listOf(TopApps.AppTime("b", "Chrome", 90 * minute), TopApps.AppTime("a", "YouTube", 80 * minute))),
    )
}
