package com.msmobile.usagesync.home

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.previewSlice
import com.msmobile.usagesync.today.previewTodayUiState

class HomePreviewConfigProvider : PreviewParameterProvider<HomePreviewConfig> {
    private val phoneOnly = previewTodayUiState.copy(
        combined = "2h 10m",
        shared = null,
        devices = previewTodayUiState.devices.take(1),
        timeline = previewTodayUiState.timeline?.let { it.copy(lanes = it.lanes.take(1), shared = emptyList()) },
    )
    private val models = mapOf("aa" to "25113PN0EG", "bb" to "SM-X730")
    private val unusedTablet = previewTodayUiState.devices[1].copy(total = null)

    private val fiveDevices = previewTodayUiState.copy(
        devices = previewTodayUiState.devices + listOf(
            extraDevice("cc", "Old phone", DeviceKind.PHONE),
            extraDevice("dd", "Work phone", DeviceKind.PHONE),
            extraDevice("ee", "Kitchen tablet", DeviceKind.TABLET),
        ),
        timeline = previewTodayUiState.timeline?.let {
            it.copy(
                lanes = it.lanes + listOf(
                    TodayUiState.Lane("cc", "Old phone", listOf(previewSlice("WhatsApp", 2, "09:20", "09:55", "24m", 0.3f, 0.08f))),
                    TodayUiState.Lane("dd", "Work phone", listOf(previewSlice("Chrome", 1, "11:40", "12:23", "24m", 0.62f, 0.1f))),
                    TodayUiState.Lane("ee", "Kitchen tablet", listOf(previewSlice("YouTube", 0, "13:41", "14:03", "24m", 0.9f, 0.05f))),
                ),
            )
        },
    )

    private val withModels = previewTodayUiState.copy(
        devices = previewTodayUiState.devices.map { it.copy(name = "My ${it.name.lowercase()}", model = models[it.id]) },
        timeline = previewTodayUiState.timeline?.let { timeline ->
            timeline.copy(
                lanes = timeline.lanes.map { it.copy(name = "My ${it.name.lowercase()}", model = models[it.deviceId]) },
            )
        },
    )

    override val values = sequenceOf(
        HomePreviewConfig("Both devices", HomeViewModel.UiState(previewTodayUiState)),
        HomePreviewConfig(
            "Other device missing",
            HomeViewModel.UiState(phoneOnly.copy(notice = TodayUiState.Notice.OTHER_DEVICE)),
        ),
        HomePreviewConfig(
            "Drive not connected",
            HomeViewModel.UiState(phoneOnly.copy(notice = TodayUiState.Notice.CONNECT_DRIVE)),
        ),
        HomePreviewConfig(
            "No usage access",
            HomeViewModel.UiState(
                phoneOnly.copy(combined = "0m", timeline = null, notice = TodayUiState.Notice.USAGE_ACCESS),
            ),
        ),
        HomePreviewConfig(
            "Other device without data",
            HomeViewModel.UiState(
                previewTodayUiState.copy(shared = null, devices = previewTodayUiState.devices.take(1) + unusedTablet),
            ),
        ),
        HomePreviewConfig("Five devices", HomeViewModel.UiState(fiveDevices)),
        HomePreviewConfig(
            "First sync",
            HomeViewModel.UiState(phoneOnly.copy(notice = TodayUiState.Notice.FIRST_SYNC)),
        ),
        HomePreviewConfig(
            "Silent device",
            HomeViewModel.UiState(
                previewTodayUiState.copy(
                    shared = null,
                    devices = previewTodayUiState.devices.take(1) +
                        unusedTablet.copy(silence = TodayUiState.Silence(since = "20/12")),
                    notice = TodayUiState.Notice.SILENT_DEVICE,
                ),
            ),
        ),
        HomePreviewConfig(
            "Drive full",
            HomeViewModel.UiState(previewTodayUiState.copy(notice = TodayUiState.Notice.DRIVE_FULL)),
        ),
        HomePreviewConfig(
            "Update required",
            HomeViewModel.UiState(previewTodayUiState.copy(notice = TodayUiState.Notice.UPDATE_REQUIRED)),
        ),
        HomePreviewConfig(
            "Background blocked",
            HomeViewModel.UiState(previewTodayUiState, isBackgroundBlocked = true),
        ),
        HomePreviewConfig(
            "Slice selected",
            HomeViewModel.UiState(
                previewTodayUiState,
                selected = HomeViewModel.SelectedSlice("bb", requireNotNull(previewTodayUiState.timeline).lanes[1].slices[0]),
            ),
        ),
        HomePreviewConfig(
            "Computer and unknown device",
            HomeViewModel.UiState(
                previewTodayUiState.copy(
                    // Without it, all cards fit on the screen.
                    timeline = null,
                    devices = previewTodayUiState.devices + listOf(
                        extraDevice("cc", "Computer", DeviceKind.COMPUTER),
                        extraDevice("dd", "Something newer", DeviceKind.OTHER),
                    ),
                ),
            ),
        ),
        HomePreviewConfig("Devices with a model", HomeViewModel.UiState(withModels)),
    )

    private fun extraDevice(id: String, name: String, kind: DeviceKind) =
        TodayUiState.DeviceRow(id, name, kind, "24m")

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the home screen. */
data class HomePreviewConfig(val configName: String, val uiState: HomeViewModel.UiState)
