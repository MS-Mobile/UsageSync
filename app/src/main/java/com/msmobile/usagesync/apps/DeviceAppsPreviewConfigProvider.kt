package com.msmobile.usagesync.apps

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.apps.DeviceAppsViewModel.AppRow
import com.msmobile.usagesync.apps.DeviceAppsViewModel.UiState
import com.msmobile.usagesync.today.previewTodayUiState

class DeviceAppsPreviewConfigProvider : PreviewParameterProvider<DeviceAppsPreviewConfig> {
    private val shared = UiState(
        device = previewTodayUiState.devices.first(),
        apps = listOf(
            AppRow("a", "YouTube", null, "58m", 1f),
            AppRow("b", "Chrome", null, "41m", 0.71f),
            AppRow("c", "WhatsApp", null, "22m", 0.38f),
            AppRow("d", "An app with a very long name that does not fit", null, "8m", 0.14f),
            AppRow("e", "Camera", null, "<1m", 0.01f),
        ),
    )

    override val values = sequenceOf(
        DeviceAppsPreviewConfig("Apps", shared),
        DeviceAppsPreviewConfig("Other device", shared.copy(device = previewTodayUiState.devices.last())),
        DeviceAppsPreviewConfig(
            "No data",
            UiState(previewTodayUiState.devices.last().copy(total = null, isStale = true), apps = emptyList()),
        ),
        DeviceAppsPreviewConfig("All devices", shared.copy(device = null, combined = previewTodayUiState.combined)),
    )
}
