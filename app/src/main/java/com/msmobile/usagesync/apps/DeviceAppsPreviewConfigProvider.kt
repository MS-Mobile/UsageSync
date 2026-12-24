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

    // Shown in the README gallery; the times add up to those in previewTodayUiState.
    private val galleryAllDevicesApps = listOf(
        AppRow("youtube", "YouTube", null, "1h 20m", 1f),
        AppRow("chrome", "Chrome", null, "58m", 0.72f),
        AppRow("whatsapp", "WhatsApp", null, "41m", 0.51f),
        AppRow("instagram", "Instagram", null, "24m", 0.3f),
        AppRow("maps", "Maps", null, "17m", 0.21f),
        AppRow("spotify", "Spotify", null, "12m", 0.15f),
        AppRow("camera", "Camera", null, "7m", 0.09f),
        AppRow("gmail", "Gmail", null, "3m", 0.04f),
    )
    private val galleryPhoneApps = listOf(
        AppRow("whatsapp", "WhatsApp", null, "41m", 1f),
        AppRow("chrome", "Chrome", null, "26m", 0.63f),
        AppRow("instagram", "Instagram", null, "24m", 0.59f),
        AppRow("maps", "Maps", null, "17m", 0.41f),
        AppRow("spotify", "Spotify", null, "12m", 0.29f),
        AppRow("camera", "Camera", null, "7m", 0.17f),
        AppRow("gmail", "Gmail", null, "3m", 0.07f),
    )

    override val values = sequenceOf(
        DeviceAppsPreviewConfig("Apps", shared),
        DeviceAppsPreviewConfig("Other device", shared.copy(device = previewTodayUiState.devices.last())),
        DeviceAppsPreviewConfig(
            "No data",
            UiState(previewTodayUiState.devices.last().copy(total = null, isStale = true), apps = emptyList()),
        ),
        DeviceAppsPreviewConfig("All devices", shared.copy(device = null, combined = previewTodayUiState.combined)),
        DeviceAppsPreviewConfig(
            "Gallery, all devices",
            UiState(device = null, combined = previewTodayUiState.combined, apps = galleryAllDevicesApps),
        ),
        DeviceAppsPreviewConfig("Gallery, phone", shared.copy(apps = galleryPhoneApps)),
    )
}
