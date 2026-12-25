package com.msmobile.usagesync.home

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.home.HomeViewModel.UiEvent
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.today.TodayUiStateMapper
import com.msmobile.usagesync.totals.TodaySummary
import com.msmobile.usagesync.totals.TotalsRepository
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.MainDispatcherRule
import com.msmobile.usagesync.util.MockReferenceHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    private val minute = 60_000L
    private val dayStart = 10 * 24 * 60 * minute
    private val now = dayStart + 20 * 60 * minute
    private val refresher = MockReferenceHolder<Refresher>()

    @Test
    fun `new totals appear as they arrive`() {
        val viewModel = createViewModel(stored = summary(collectedAt = now))
        viewModel.onEvent(UiEvent.Resumed)
        assertEquals("1h 15m", viewModel.uiState.value.today?.combined)
    }

    @Test
    fun `opening the app shows stored numbers without refreshing`() {
        val viewModel = createViewModel(stored = summary(collectedAt = now - 60 * minute))
        viewModel.onEvent(UiEvent.Resumed)
        verifyRefreshes(0)
    }

    @Test
    fun `opening the app refreshes numbers older than an hour`() {
        val viewModel = createViewModel(stored = summary(collectedAt = now - 61 * minute))
        viewModel.onEvent(UiEvent.Resumed)
        verifyRefreshes(1)
    }

    @Test
    fun `the first opening of the day refreshes`() {
        val early = dayStart + 10 * minute
        val viewModel = createViewModel(stored = summary(collectedAt = dayStart - minute).copy(calculatedAt = early))
        viewModel.onEvent(UiEvent.Resumed)
        verifyRefreshes(1)
    }

    @Test
    fun `allowing usage access refreshes`() {
        val stored = summary(collectedAt = now)
        val viewModel = createViewModel(stored = stored, shown = stored.copy(hasUsageAccess = false))
        viewModel.onEvent(UiEvent.Resumed)
        verifyRefreshes(1)
    }

    @Test
    fun `a problem that may be fixed by now is checked again`() {
        val viewModel = createViewModel(stored = summary(collectedAt = now).copy(syncStatus = SyncStatus.DRIVE_FULL))
        viewModel.onEvent(UiEvent.Resumed)
        verifyRefreshes(1)
    }

    @Test
    fun `connecting Drive refreshes, but not while a refresh is running`() {
        val running = CompletableDeferred<SyncStatus>()
        val viewModel = createViewModel(stored = summary(collectedAt = now), running = running)
        viewModel.onEvent(UiEvent.DriveConnected)
        viewModel.onEvent(UiEvent.DriveConnected)
        verifyRefreshes(1)
        running.complete(SyncStatus.OK)
        viewModel.onEvent(UiEvent.DriveConnected)
        verifyRefreshes(2)
    }

    @Test
    fun `stalled updates are reported only when battery settings can explain them`() {
        val stalled = summary(collectedAt = now - 13 * 60 * minute)
        assertTrue(isBlocked(stalled, isBatteryUnrestricted = false))
        assertFalse(isBlocked(stalled, isBatteryUnrestricted = true))
        assertFalse(isBlocked(summary(collectedAt = now - 11 * 60 * minute), isBatteryUnrestricted = false))
        assertFalse(isBlocked(summary(collectedAt = 0), isBatteryUnrestricted = false))
        assertFalse(isBlocked(stalled.copy(hasUsageAccess = false), isBatteryUnrestricted = false))
    }

    private fun isBlocked(stored: TodaySummary, isBatteryUnrestricted: Boolean): Boolean {
        val viewModel = createViewModel(stored = stored, isBatteryUnrestricted = isBatteryUnrestricted)
        viewModel.onEvent(UiEvent.Resumed)
        return viewModel.uiState.value.isBackgroundBlocked
    }

    private fun verifyRefreshes(count: Int) =
        verifyBlocking(requireNotNull(refresher.value), times(count)) { refresh() }

    /** [shown] is what was loaded before, [stored] is what a reload finds. */
    private fun createViewModel(
        stored: TodaySummary,
        shown: TodaySummary? = null,
        isBatteryUnrestricted: Boolean = true,
        running: CompletableDeferred<SyncStatus> = CompletableDeferred(SyncStatus.OK),
    ): HomeViewModel {
        val today = MutableStateFlow(shown)
        val totals = mock<TotalsRepository> {
            on { this.today } doReturn today
            onBlocking { reload() } doSuspendableAnswer { today.value = stored }
        }
        val refresher = mock<Refresher> { onBlocking { refresh() } doSuspendableAnswer { running.await() } }
        this.refresher.value = refresher
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        val checks = mock<DeviceChecks> { on { this.isBatteryUnrestricted() } doReturn isBatteryUnrestricted }
        return HomeViewModel(refresher, totals, TodayUiStateMapper(), time, checks)
    }

    private fun summary(collectedAt: Long) = TodaySummary(
        combined = 75 * minute,
        overlap = 0,
        shared = emptyList(),
        devices = listOf(
            TodaySummary.DeviceTotal(Device("aa", "Phone", DeviceKind.PHONE, collectedAt), 75 * minute, emptyList()),
        ),
        dayStart = dayStart,
        calculatedAt = now,
        hasUsageAccess = true,
        syncStatus = SyncStatus.OK,
    )
}
