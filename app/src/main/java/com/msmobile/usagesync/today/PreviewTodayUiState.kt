package com.msmobile.usagesync.today

/** Shared base state. Never edit it to show a new case; use `.copy(...)`. */
internal val previewTodayUiState = TodayUiState(
    combined = "3h 42m",
    shared = "20m",
    devices = listOf(
        TodayUiState.DeviceRow("aa", "Phone", DeviceAccent.PHONE, "2h 10m", "14:25", isStale = false),
        TodayUiState.DeviceRow("bb", "Tablet", DeviceAccent.TABLET, "1h 52m", "14:10", isStale = false),
    ),
    topApps = listOf(
        TodayUiState.AppShare("YouTube", 0, "1h 20m", 0.33f),
        TodayUiState.AppShare("Chrome", 1, "58m", 0.24f),
        TodayUiState.AppShare("WhatsApp", 2, "41m", 0.17f),
        TodayUiState.AppShare(null, null, "1h 3m", 0.26f),
    ),
    timeline = TodayUiState.Timeline(
        startLabel = "07:10",
        endLabel = "14:25",
        lanes = listOf(
            TodayUiState.Lane(
                "Phone",
                DeviceAccent.PHONE,
                listOf(
                    TodayUiState.Span(0f, 0.1f),
                    TodayUiState.Span(0.22f, 0.06f),
                    TodayUiState.Span(0.41f, 0.18f),
                    TodayUiState.Span(0.74f, 0.12f),
                ),
            ),
            TodayUiState.Lane(
                "Tablet",
                DeviceAccent.TABLET,
                listOf(TodayUiState.Span(0.52f, 0.2f), TodayUiState.Span(0.81f, 0.16f)),
            ),
        ),
        shared = listOf(TodayUiState.Span(0.52f, 0.07f), TodayUiState.Span(0.81f, 0.05f)),
    ),
    notice = TodayUiState.Notice.NONE,
)
