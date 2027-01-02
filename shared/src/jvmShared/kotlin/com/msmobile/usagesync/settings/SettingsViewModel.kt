package com.msmobile.usagesync.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.drive.DriveAuthException
import com.msmobile.usagesync.refresh.Refresher
import com.msmobile.usagesync.refresh.WidgetUpdater
import com.msmobile.usagesync.storage.SessionStore
import com.msmobile.usagesync.sync.SyncEngine
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class SettingsViewModel @Inject constructor(
    private val checks: DeviceChecks,
    private val store: SessionStore,
    private val ownDevice: OwnDevice,
    private val syncEngine: SyncEngine,
    private val refresher: Refresher,
    private val widgetUpdater: WidgetUpdater,
    private val dateTimeProvider: DateTimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    /** Devices whose files are still being deleted from Drive. */
    private val removing = mutableSetOf<String>()

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed -> viewModelScope.launch { load() }
            UiEvent.WidgetAdded -> viewModelScope.launch { load() }
            UiEvent.DriveConnected -> viewModelScope.launch { refresh() }
            UiEvent.AutostartOpened -> onAutostartOpened()
            UiEvent.AddOwnClicked -> onAddOwnClicked()
            UiEvent.RemoveOwnClicked -> _uiState.update { it.copy(isConfirmingOwnRemoval = true) }
            UiEvent.RemoveOwnConfirmed -> onRemoveOwnConfirmed()
            is UiEvent.WidgetOpacityChanged -> onWidgetOpacityChanged(event.percent)
            is UiEvent.RemoveClicked -> _uiState.update { it.copy(deviceToRemove = event.device) }
            UiEvent.RemoveCancelled -> onRemoveCancelled()
            UiEvent.RemoveConfirmed -> onRemoveConfirmed()
            UiEvent.EventStateHandled -> _uiState.update { it.copy(eventState = UiEventState.Idle) }
        }
    }

    private fun onAutostartOpened() {
        viewModelScope.launch {
            store.updateState { it.copy(autostartOpened = true) }
            load()
        }
    }

    /** Without Drive, the sync follows once the user has connected it. */
    private fun onAddOwnClicked() {
        if (_uiState.value.isDriveConnected) {
            changeOwnDevice(isAdded = true)
        } else {
            viewModelScope.launch { store.updateState { it.copy(isDeviceAdded = true) } }
        }
    }

    private fun onRemoveOwnConfirmed() {
        _uiState.update { it.copy(isConfirmingOwnRemoval = false) }
        changeOwnDevice(isAdded = false)
    }

    private fun onRemoveCancelled() {
        _uiState.update { it.copy(deviceToRemove = null, isConfirmingOwnRemoval = false) }
    }

    /** The sync uploads or deletes the files. If it fails, the next one tries again. */
    private fun changeOwnDevice(isAdded: Boolean) {
        _uiState.update { it.copy(isDeviceAdded = isAdded, isChangingDevice = true) }
        viewModelScope.launch {
            try {
                store.updateState { it.copy(isDeviceAdded = isAdded) }
                refresh()
            } finally {
                _uiState.update { it.copy(isChangingDevice = false) }
            }
        }
    }

    private fun onWidgetOpacityChanged(percent: Int) {
        _uiState.update { it.copy(widgetOpacity = percent) }
        viewModelScope.launch {
            store.updateState { it.copy(widgetOpacity = percent) }
            widgetUpdater.update()
        }
    }

    private fun onRemoveConfirmed() {
        val device = _uiState.value.deviceToRemove ?: return
        _uiState.update { it.copy(deviceToRemove = null) }
        setRemoving(device.id, true)
        viewModelScope.launch {
            try {
                syncEngine.removeDevice(device.id)
                refresh()
            } catch (_: IOException) {
                _uiState.update { it.copy(eventState = UiEventState.RemoveFailed) }
            } catch (_: DriveAuthException) {
                _uiState.update { it.copy(eventState = UiEventState.RemoveFailed) }
            } finally {
                setRemoving(device.id, false)
            }
        }
    }

    private fun setRemoving(deviceId: String, isRemoving: Boolean) {
        if (isRemoving) removing += deviceId else removing -= deviceId
        _uiState.update { state ->
            state.copy(otherDevices = state.otherDevices.map { it.copy(isRemoving = it.id in removing) })
        }
    }

    private suspend fun refresh() {
        load()
        refresher.refresh()
        load()
    }

    private suspend fun load() {
        val state = store.state()
        val own = ownDevice.current()
        val others = store.devices().map { OtherDevice(it.id, it.name, format(it), it.id in removing, it.detail) }
        _uiState.update {
            it.copy(
                needsSetup = checks.needsSetup,
                hasUsageAccess = checks.hasUsageAccess(),
                isBatteryUnrestricted = checks.isBatteryUnrestricted(),
                showAutostart = checks.hasAutostartSetting(),
                isAutostartOn = checks.isAutostartOn() ?: state.autostartOpened,
                hasAutomaticTime = checks.hasAutomaticTime(),
                hasWidget = checks.hasWidget(),
                deviceName = own.name,
                deviceModel = own.detail,
                isDeviceAdded = state.isDeviceAdded,
                widgetOpacity = state.widgetOpacity,
                otherDevices = others,
                syncStatus = state.syncStatus,
                lastSyncAt = state.lastSyncAt?.let(::format).orEmpty(),
            )
        }
    }

    private fun format(device: Device): String = format(device.updatedAt)

    private fun format(timestamp: Long): String =
        DATE_TIME.format(Instant.ofEpochMilli(timestamp).atZone(dateTimeProvider.zoneId()))

    private companion object {
        val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")
    }

    // --- Nested types stay at the bottom of the file ---

    sealed class UiEvent {
        data object Resumed : UiEvent()
        data object WidgetAdded : UiEvent()
        data object DriveConnected : UiEvent()
        data object AutostartOpened : UiEvent()
        data object AddOwnClicked : UiEvent()
        data object RemoveOwnClicked : UiEvent()
        data object RemoveOwnConfirmed : UiEvent()
        data class WidgetOpacityChanged(val percent: Int) : UiEvent()
        data class RemoveClicked(val device: OtherDevice) : UiEvent()
        data object RemoveCancelled : UiEvent()
        data object RemoveConfirmed : UiEvent()
        data object EventStateHandled : UiEvent()
    }

    sealed class UiEventState {
        data object Idle : UiEventState()
        data object RemoveFailed : UiEventState()
    }

    data class OtherDevice(
        val id: String,
        val name: String,
        val updatedAt: String,
        val isRemoving: Boolean = false,
        val model: String? = null,
    )

    /** Without [needsSetup] there are no system settings to change. */
    data class UiState(
        val needsSetup: Boolean = true,
        val hasUsageAccess: Boolean = false,
        val isBatteryUnrestricted: Boolean = false,
        val showAutostart: Boolean = false,
        val isAutostartOn: Boolean = false,
        val hasAutomaticTime: Boolean = false,
        val hasWidget: Boolean = false,
        val deviceName: String = "",
        val deviceModel: String? = null,
        val isDeviceAdded: Boolean = true,
        val isChangingDevice: Boolean = false,
        val isConfirmingOwnRemoval: Boolean = false,
        val widgetOpacity: Int = 100,
        val otherDevices: List<OtherDevice> = emptyList(),
        val syncStatus: SyncStatus = SyncStatus.NEVER,
        val lastSyncAt: String = "",
        val deviceToRemove: OtherDevice? = null,
        val eventState: UiEventState = UiEventState.Idle,
    ) {
        val isDriveConnected: Boolean
            get() = syncStatus.isDriveConnected

        val isDeviceOnDrive: Boolean
            get() = isDeviceAdded && isDriveConnected
    }
}
