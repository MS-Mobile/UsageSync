package com.msmobile.usagesync.home

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.today.DeviceAccent
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.previewTodayUiState

internal class HomePreviewConfigProvider : PreviewParameterProvider<HomePreviewConfig> {
    private val phoneOnly = previewTodayUiState.copy(
        combined = "2h 10m",
        shared = null,
        devices = previewTodayUiState.devices.take(1),
        timeline = previewTodayUiState.timeline?.let { it.copy(lanes = it.lanes.take(1), shared = emptyList()) },
    )
    private val unusedTablet = previewTodayUiState.devices[1].copy(total = null)

    private val fiveDevices = previewTodayUiState.copy(
        devices = previewTodayUiState.devices + listOf(
            extraDevice("cc", "Old phone", DeviceAccent.THIRD),
            extraDevice("dd", "Work phone", DeviceAccent.FOURTH),
            extraDevice("ee", "Kitchen tablet", DeviceAccent.FIFTH),
        ),
        timeline = previewTodayUiState.timeline?.let {
            it.copy(
                lanes = it.lanes + listOf(
                    TodayUiState.Lane("Old phone", DeviceAccent.THIRD, listOf(TodayUiState.Span(0.3f, 0.08f))),
                    TodayUiState.Lane("Work phone", DeviceAccent.FOURTH, listOf(TodayUiState.Span(0.62f, 0.1f))),
                    TodayUiState.Lane("Kitchen tablet", DeviceAccent.FIFTH, listOf(TodayUiState.Span(0.9f, 0.05f))),
                ),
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
    )

    private fun extraDevice(id: String, name: String, accent: DeviceAccent) =
        TodayUiState.DeviceRow(id, name, accent, "24m")

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the home screen. */
internal data class HomePreviewConfig(val configName: String, val uiState: HomeViewModel.UiState)
