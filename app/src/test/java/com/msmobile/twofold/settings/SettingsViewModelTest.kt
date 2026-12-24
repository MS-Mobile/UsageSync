package com.msmobile.twofold.settings

import com.msmobile.twofold.device.Device
import com.msmobile.twofold.device.DeviceChecks
import com.msmobile.twofold.device.DeviceKind
import com.msmobile.twofold.device.OwnDevice
import com.msmobile.twofold.refresh.Refresher
import com.msmobile.twofold.settings.SettingsViewModel.OtherDevice
import com.msmobile.twofold.settings.SettingsViewModel.UiEvent
import com.msmobile.twofold.settings.SettingsViewModel.UiEventState
import com.msmobile.twofold.storage.AppState
import com.msmobile.twofold.storage.SessionStore
import com.msmobile.twofold.sync.SyncEngine
import com.msmobile.twofold.sync.SyncStatus
import com.msmobile.twofold.util.DateTimeProvider
import com.msmobile.twofold.util.MainDispatcherRule
import com.msmobile.twofold.util.MockReferenceHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking
import java.io.IOException
import java.time.ZoneOffset

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val tablet = OtherDevice("bb", "Tablet", "01/01 00:00")

    @Test
    fun `onEvent with Resumed shows checks and devices`() {
        val viewModel = createViewModel(hasUsageAccess = true, status = SyncStatus.OK)
        viewModel.onEvent(UiEvent.Resumed)
        val state = viewModel.uiState.value
        assertTrue(state.hasUsageAccess)
        assertTrue(state.isDriveConnected)
        assertEquals("Phone", state.deviceName)
        assertEquals(listOf(tablet), state.otherDevices)
    }

    @Test
    fun `Drive counts as connected only after it has answered`() {
        listOf(SyncStatus.NEVER, SyncStatus.NEEDS_SIGN_IN).forEach { status ->
            val viewModel = createViewModel(status = status)
            viewModel.onEvent(UiEvent.Resumed)
            assertFalse(viewModel.uiState.value.isDriveConnected)
        }
    }

    @Test
    fun `removing a device needs confirmation`() {
        val engineRef = MockReferenceHolder<SyncEngine>()
        val viewModel = createViewModel(engineRef = engineRef)
        viewModel.onEvent(UiEvent.RemoveClicked(tablet))
        assertEquals(tablet, viewModel.uiState.value.deviceToRemove)
        viewModel.onEvent(UiEvent.RemoveConfirmed)
        assertNull(viewModel.uiState.value.deviceToRemove)
        verifyBlocking(requireNotNull(engineRef.value)) { removeDevice("bb") }
    }

    @Test
    fun `failed removal is reported`() {
        val viewModel = createViewModel(removalFails = true)
        viewModel.onEvent(UiEvent.RemoveClicked(tablet))
        viewModel.onEvent(UiEvent.RemoveConfirmed)
        assertEquals(UiEventState.RemoveFailed, viewModel.uiState.value.eventState)
    }

    private fun createViewModel(
        hasUsageAccess: Boolean = false,
        status: SyncStatus = SyncStatus.NEVER,
        removalFails: Boolean = false,
        engineRef: MockReferenceHolder<SyncEngine>? = null,
    ): SettingsViewModel {
        val checks = mock<DeviceChecks> { on { hasUsageAccess() } doReturn hasUsageAccess }
        val store = mock<SessionStore> {
            onBlocking { state() } doReturn AppState(syncStatus = status)
            onBlocking { devices() } doReturn listOf(Device("bb", "Tablet", DeviceKind.TABLET, 5))
        }
        val ownDevice = mock<OwnDevice> {
            onBlocking { current() } doReturn Device("aa", "Phone", DeviceKind.PHONE, 1)
        }
        val engine = mock<SyncEngine> {
            onBlocking { removeDevice(any()) } doSuspendableAnswer { if (removalFails) throw IOException() }
        }
        engineRef?.value = engine
        val refresher = mock<Refresher> { onBlocking { refresh() } doReturn status }
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        return SettingsViewModel(checks, store, ownDevice, engine, refresher, time)
    }
}
