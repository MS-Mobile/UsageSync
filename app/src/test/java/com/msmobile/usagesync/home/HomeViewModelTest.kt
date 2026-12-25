package com.msmobile.usagesync.home

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.home.HomeViewModel.UiEvent
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TodaySummary
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import java.time.ZoneOffset

class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = MutableStateFlow<TodaySummary?>(null)

    @Test
    fun `new totals appear as they arrive`() {
        val viewModel = createViewModel(mock())
        val device = Device("aa", "Phone", DeviceKind.PHONE, 90 * 60_000L)
        today.value = TodaySummary(
            combined = 75 * 60_000L,
            overlap = 0,
            shared = emptyList(),
            devices = listOf(TodaySummary.DeviceTotal(device, 75 * 60_000L, emptyList())),
            dayStart = 0,
            calculatedAt = 90 * 60_000L,
            hasUsageAccess = true,
            syncStatus = SyncStatus.OK,
        )
        assertEquals("1h 15m", viewModel.uiState.value.today?.combined)
    }

    @Test
    fun `a second refresh does not start while one is running`() {
        val running = CompletableDeferred<SyncStatus>()
        val refresher = mock<Refresher> { onBlocking { refresh() } doSuspendableAnswer { running.await() } }
        val viewModel = createViewModel(refresher)
        viewModel.onEvent(UiEvent.Resumed)
        viewModel.onEvent(UiEvent.DriveConnected)
        verifyBlocking(refresher, times(1)) { refresh() }
        running.complete(SyncStatus.OK)
        viewModel.onEvent(UiEvent.Resumed)
        verifyBlocking(refresher, times(2)) { refresh() }
    }

    private fun createViewModel(refresher: Refresher): HomeViewModel {
        val totals = mock<TotalsRepository> { on { this.today } doReturn this@HomeViewModelTest.today }
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        return HomeViewModel(refresher, totals, TodayUiStateMapper(), time)
    }
}
