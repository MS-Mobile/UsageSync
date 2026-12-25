package com.msmobile.usagesync.widget

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.msmobile.usagesync.today.TodayUiState
import com.msmobile.usagesync.today.previewTodayUiState

class TotalsWidgetPreviewConfigProvider : PreviewParameterProvider<TotalsWidgetPreviewConfig> {
    /** About the default 4x2 cells. */
    private val shared = TotalsWidgetPreviewConfig("Large", previewTodayUiState, DpSize(300.dp, 160.dp))

    override val values = sequenceOf(
        shared,
        shared.copy(name = "Small", size = DpSize(140.dp, 70.dp)),
        shared.copy(name = "Notice", state = previewTodayUiState.copy(notice = TodayUiState.Notice.CONNECT_DRIVE)),
        shared.copy(name = "Translucent", opacity = 40),
    )
}
