package com.msmobile.twofold.home

import androidx.annotation.VisibleForTesting
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.msmobile.twofold.R
import com.msmobile.twofold.util.StringResource

/** Shared base state. Never edit it to show a new case — add a variant with `.copy(...)` at the end. */
internal val previewHomeUiState = HomeViewModel.UiState(
    title = StringResource(R.string.home_title, listOf("2026-01-01")),
)

@VisibleForTesting
internal class HomePreviewConfigProvider : PreviewParameterProvider<HomePreviewConfig> {
    override val values = sequenceOf(
        HomePreviewConfig(configName = "Default", uiState = previewHomeUiState),
        HomePreviewConfig(
            configName = "Loading",
            uiState = previewHomeUiState.copy(eventState = HomeViewModel.UiEventState.Loading),
        ),
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).configName
}

/** One screenshot-test case of the Home screen. */
@VisibleForTesting
internal data class HomePreviewConfig(
    val configName: String,
    val uiState: HomeViewModel.UiState,
)
