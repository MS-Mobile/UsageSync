package com.msmobile.usagesync.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceChecks
import com.msmobile.usagesync.device.OwnDevice
import com.msmobile.usagesync.drive.DriveAuthException
import com.msmobile.usagesync.platform.AutoStart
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
    private val autoStart: AutoStart,
    private val dateTimeProvider: DateTimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    /** Devices whose files are still being deleted from Drive. */
    private val removing = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            autoStart.isEnabled.collect { isEnabled -> _uiState.update { it.copy(opensAtSignIn = isEnabled) } }
        }
    }

    fun onEvent(event: UiEvent) {
        when (event) {
            UiEvent.Resumed -> viewModelScope.launch { load() }
            UiEvent.DriveConnected -> viewModelScope.launch { refresh() }
            UiEvent.AutostartOpened -> onAutostartOpened()
            is UiEvent.OpenAtSignInChanged -> autoStart.setEnabled(event.isEnabled)
            is UiEvent.NameSaved -> onNameSaved(event.name)
            is UiEvent.WidgetOpacityChanged -> onWidgetOpacityChanged(event.percent)
            is UiEvent.RemoveClicked -> _uiState.update { it.copy(deviceToRemove = event.device) }
            UiEvent.RemoveCancelled -> _uiState.update { it.copy(deviceToRemove = null) }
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

    private fun onNameSaved(name: String) {
        viewModelScope.launch {
            store.updateState { it.copy(deviceName = name.trim().ifEmpty { null }) }
            refresh()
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
                showAutostart = checks.isXiaomi(),
                isAutostartOpened = state.autostartOpened,
                hasAutomaticTime = checks.hasAutomaticTime(),
                deviceName = own.name,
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
        data object DriveConnected : UiEvent()
        data object AutostartOpened : UiEvent()
        data class OpenAtSignInChanged(val isEnabled: Boolean) : UiEvent()
        data class NameSaved(val name: String) : UiEvent()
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

    /** Without [needsSetup] there are no system settings to change. [opensAtSignIn] is null when it can't be changed. */
    data class UiState(
        val needsSetup: Boolean = true,
        val hasUsageAccess: Boolean = false,
        val isBatteryUnrestricted: Boolean = false,
        val showAutostart: Boolean = false,
        val isAutostartOpened: Boolean = false,
        val hasAutomaticTime: Boolean = false,
        val opensAtSignIn: Boolean? = null,
        val deviceName: String = "",
        val widgetOpacity: Int = 100,
        val otherDevices: List<OtherDevice> = emptyList(),
        val syncStatus: SyncStatus = SyncStatus.NEVER,
        val lastSyncAt: String = "",
        val deviceToRemove: OtherDevice? = null,
        val eventState: UiEventState = UiEventState.Idle,
    ) {
        val isDriveConnected: Boolean
            get() = syncStatus.isDriveConnected
    }
}
