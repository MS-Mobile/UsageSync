package com.msmobile.usagesync.settings

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.sync.SyncStatus

class SettingsPreviewConfigProvider : PreviewParameterProvider<SettingsPreviewConfig> {
    private val base = SettingsViewModel.UiState(showAutostart = true, deviceName = "Phone")
    private val ready = base.copy(
        hasUsageAccess = true,
        isBatteryUnrestricted = true,
        isAutostartOn = true,
        hasAutomaticTime = true,
        otherDevices = listOf(SettingsViewModel.OtherDevice("bb", "Tablet", "23/12 14:10")),
        syncStatus = SyncStatus.OK,
        lastSyncAt = "23/12 14:25",
    )

    override val values = sequenceOf(
        SettingsPreviewConfig("Nothing set up", base),
        SettingsPreviewConfig("Ready", ready),
        SettingsPreviewConfig("Drive full", ready.copy(syncStatus = SyncStatus.DRIVE_FULL)),
        SettingsPreviewConfig(
            "Removing a device",
            ready.copy(otherDevices = ready.otherDevices.map { it.copy(isRemoving = true) }),
        ),
        SettingsPreviewConfig("Nothing needs setup", ready.copy(needsSetup = false, showAutostart = false)),
        SettingsPreviewConfig(
            "Device with a model",
            ready.copy(otherDevices = ready.otherDevices.map { it.copy(name = "Sofa tablet", model = "SM-X730") }),
        ),
        SettingsPreviewConfig("Only autostart needs setup", ready.copy(needsSetup = false, isAutostartOn = false)),
        SettingsPreviewConfig("This device not added", ready.copy(deviceModel = "25113PN0EG", isDeviceAdded = false)),
        SettingsPreviewConfig("Widget added", ready.copy(hasWidget = true)),
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the settings screen. */
data class SettingsPreviewConfig(val configName: String, val uiState: SettingsViewModel.UiState)
