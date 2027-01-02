package com.msmobile.usagesync.settings

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.refresh.WidgetUpdater
import com.msmobile.usagesync.settings.SettingsViewModel.OtherDevice
import com.msmobile.usagesync.settings.SettingsViewModel.UiEvent
import com.msmobile.usagesync.settings.SettingsViewModel.UiEventState
import com.msmobile.usagesync.storage.AppState
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.DateTimeProvider
import com.msmobile.usagesync.util.MainDispatcherRule
import com.msmobile.usagesync.util.MockReferenceHolder
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doReturnConsecutively
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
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
    fun `a device shows progress until its removal ends`() {
        val deletion = CompletableDeferred<Unit>()
        val viewModel = createViewModel(deletion = deletion)
        viewModel.onEvent(UiEvent.Resumed)
        viewModel.onEvent(UiEvent.RemoveClicked(tablet))
        viewModel.onEvent(UiEvent.RemoveConfirmed)
        assertTrue(viewModel.uiState.value.otherDevices.single().isRemoving)
        viewModel.onEvent(UiEvent.Resumed)
        assertTrue(viewModel.uiState.value.otherDevices.single().isRemoving)
        deletion.completeExceptionally(IOException())
        assertFalse(viewModel.uiState.value.otherDevices.single().isRemoving)
    }

    @Test
    fun `failed removal is reported`() {
        val viewModel = createViewModel(removalFails = true)
        viewModel.onEvent(UiEvent.RemoveClicked(tablet))
        viewModel.onEvent(UiEvent.RemoveConfirmed)
        assertEquals(UiEventState.RemoveFailed, viewModel.uiState.value.eventState)
    }

    @Test
    fun `changing the opacity redraws the widget`() {
        val widgetRef = MockReferenceHolder<WidgetUpdater>()
        val viewModel = createViewModel(widgetRef = widgetRef)
        viewModel.onEvent(UiEvent.WidgetOpacityChanged(40))
        assertEquals(40, viewModel.uiState.value.widgetOpacity)
        verifyBlocking(requireNotNull(widgetRef.value)) { update() }
    }

    @Test
    fun `autostart shows what the system says, or else whether it was opened`() {
        fun isOn(system: Boolean?, opened: Boolean): Boolean {
            val viewModel = createViewModel(isAutostartOn = system, autostartOpened = opened)
            viewModel.onEvent(UiEvent.Resumed)
            return viewModel.uiState.value.isAutostartOn
        }
        assertFalse(isOn(system = false, opened = true))
        assertTrue(isOn(system = true, opened = false))
        assertTrue(isOn(system = null, opened = true))
    }

    @Test
    fun `this device is on Drive only when added and connected`() {
        fun isOnDrive(status: SyncStatus, isAdded: Boolean): Boolean {
            val viewModel = createViewModel(status = status, isDeviceAdded = isAdded)
            viewModel.onEvent(UiEvent.Resumed)
            return viewModel.uiState.value.isDeviceOnDrive
        }
        assertTrue(isOnDrive(SyncStatus.OK, isAdded = true))
        assertFalse(isOnDrive(SyncStatus.OK, isAdded = false))
        assertFalse(isOnDrive(SyncStatus.NEVER, isAdded = true))
    }

    @Test
    fun `removing this device needs confirmation`() {
        val refresherRef = MockReferenceHolder<Refresher>()
        val viewModel = createViewModel(status = SyncStatus.OK, refresherRef = refresherRef)
        viewModel.onEvent(UiEvent.Resumed)
        viewModel.onEvent(UiEvent.RemoveOwnClicked)
        assertTrue(viewModel.uiState.value.isConfirmingOwnRemoval)
        verifyBlocking(requireNotNull(refresherRef.value), never()) { refresh() }
        viewModel.onEvent(UiEvent.RemoveOwnConfirmed)
        assertFalse(viewModel.uiState.value.isConfirmingOwnRemoval)
        assertFalse(viewModel.uiState.value.isDeviceOnDrive)
        verifyBlocking(requireNotNull(refresherRef.value)) { refresh() }
    }

    @Test
    fun `adding this device back syncs it`() {
        val refresherRef = MockReferenceHolder<Refresher>()
        val viewModel = createViewModel(status = SyncStatus.OK, isDeviceAdded = false, refresherRef = refresherRef)
        viewModel.onEvent(UiEvent.Resumed)
        viewModel.onEvent(UiEvent.AddOwnClicked)
        assertTrue(viewModel.uiState.value.isDeviceOnDrive)
        verifyBlocking(requireNotNull(refresherRef.value)) { refresh() }
    }

    @Test
    fun `an added widget is noticed`() {
        val viewModel = createViewModel(hasWidget = listOf(false, true))
        viewModel.onEvent(UiEvent.Resumed)
        assertFalse(viewModel.uiState.value.hasWidget)
        viewModel.onEvent(UiEvent.WidgetAdded)
        assertTrue(viewModel.uiState.value.hasWidget)
    }

    private fun createViewModel(
        hasUsageAccess: Boolean = false,
        status: SyncStatus = SyncStatus.NEVER,
        removalFails: Boolean = false,
        isAutostartOn: Boolean? = null,
        autostartOpened: Boolean = false,
        hasWidget: List<Boolean> = listOf(false),
        isDeviceAdded: Boolean = true,
        refresherRef: MockReferenceHolder<Refresher>? = null,
        deletion: CompletableDeferred<Unit> = CompletableDeferred(Unit),
        engineRef: MockReferenceHolder<SyncEngine>? = null,
        widgetRef: MockReferenceHolder<WidgetUpdater>? = null,
    ): SettingsViewModel {
        val checks = mock<DeviceChecks> {
            on { hasUsageAccess() } doReturn hasUsageAccess
            on { this.isAutostartOn() } doReturn isAutostartOn
            on { this.hasWidget() } doReturnConsecutively hasWidget
        }
        var state = AppState(syncStatus = status, autostartOpened = autostartOpened, isDeviceAdded = isDeviceAdded)
        val store = mock<SessionStore> {
            onBlocking { state() } doSuspendableAnswer { state }
            onBlocking { updateState(any()) } doSuspendableAnswer {
                state = it.getArgument<(AppState) -> AppState>(0)(state)
            }
            onBlocking { devices() } doReturn listOf(Device("bb", "Tablet", DeviceKind.TABLET, 5))
        }
        val ownDevice = mock<OwnDevice> {
            onBlocking { current() } doReturn Device("aa", "Phone", DeviceKind.PHONE, 1)
        }
        val engine = mock<SyncEngine> {
            onBlocking { removeDevice(any()) } doSuspendableAnswer {
                deletion.await()
                if (removalFails) throw IOException()
            }
        }
        engineRef?.value = engine
        val refresher = mock<Refresher> { onBlocking { refresh() } doReturn status }
        refresherRef?.value = refresher
        val widget = mock<WidgetUpdater>()
        widgetRef?.value = widget
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        return SettingsViewModel(checks, store, ownDevice, engine, refresher, widget, time)
    }
}
