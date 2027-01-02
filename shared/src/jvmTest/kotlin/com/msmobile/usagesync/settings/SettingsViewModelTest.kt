package com.msmobile.usagesync.settings

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.platform.AutoStart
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
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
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
    fun `opening at sign-in is offered only where it can be changed`() {
        assertNull(createViewModel(opensAtSignIn = null).uiState.value.opensAtSignIn)
        val viewModel = createViewModel(opensAtSignIn = false)
        assertEquals(false, viewModel.uiState.value.opensAtSignIn)
        viewModel.onEvent(UiEvent.OpenAtSignInChanged(true))
        assertEquals(true, viewModel.uiState.value.opensAtSignIn)
    }

    private fun createViewModel(
        hasUsageAccess: Boolean = false,
        status: SyncStatus = SyncStatus.NEVER,
        removalFails: Boolean = false,
        deletion: CompletableDeferred<Unit> = CompletableDeferred(Unit),
        opensAtSignIn: Boolean? = null,
        engineRef: MockReferenceHolder<SyncEngine>? = null,
        widgetRef: MockReferenceHolder<WidgetUpdater>? = null,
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
            onBlocking { removeDevice(any()) } doSuspendableAnswer {
                deletion.await()
                if (removalFails) throw IOException()
            }
        }
        engineRef?.value = engine
        val refresher = mock<Refresher> { onBlocking { refresh() } doReturn status }
        val widget = mock<WidgetUpdater>()
        widgetRef?.value = widget
        val time = mock<DateTimeProvider> { on { zoneId() } doReturn ZoneOffset.UTC }
        val isEnabled = MutableStateFlow(opensAtSignIn)
        val autoStart = mock<AutoStart> {
            on { this.isEnabled } doReturn isEnabled
            on { setEnabled(any()) } doAnswer { isEnabled.value = it.getArgument<Boolean>(0) }
        }
        return SettingsViewModel(checks, store, ownDevice, engine, refresher, widget, autoStart, time)
    }
}
