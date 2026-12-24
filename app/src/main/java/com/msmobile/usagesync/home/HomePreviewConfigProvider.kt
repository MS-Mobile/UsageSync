package com.msmobile.usagesync.home

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.previewTodayUiState

internal class HomePreviewConfigProvider : PreviewParameterProvider<HomePreviewConfig> {
    private val phoneOnly = previewTodayUiState.copy(
        combined = "2h 10m",
        shared = null,
        devices = previewTodayUiState.devices.take(1),
        timeline = previewTodayUiState.timeline?.let { it.copy(lanes = it.lanes.take(1), shared = emptyList()) },
    )
    private val staleTablet = previewTodayUiState.devices[1].copy(
        total = null,
        updatedAt = "22/12 21:40",
        isStale = true,
    )

    override val values = sequenceOf(
        HomePreviewConfig("Both devices", HomeViewModel.UiState(previewTodayUiState)),
        HomePreviewConfig("Syncing", HomeViewModel.UiState(previewTodayUiState, isSyncing = true)),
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
                previewTodayUiState.copy(shared = null, devices = previewTodayUiState.devices.take(1) + staleTablet),
            ),
        ),
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the home screen. */
internal data class HomePreviewConfig(val configName: String, val uiState: HomeViewModel.UiState)
