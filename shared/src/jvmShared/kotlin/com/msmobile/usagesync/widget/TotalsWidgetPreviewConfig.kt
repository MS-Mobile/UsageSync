package com.msmobile.usagesync.widget

import androidx.compose.ui.unit.DpSize
import com.msmobile.usagesync.today.TodayUiState

data class TotalsWidgetPreviewConfig(
    val name: String,
    val state: TodayUiState,
    val size: DpSize,
    val opacity: Int = 100,
)
