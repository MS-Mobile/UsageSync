package com.msmobile.usagesync.today

import com.msmobile.usagesync.device.DeviceKind

/** Shared base state. Never edit it to show a new case; use `.copy(...)`. */
internal val previewTodayUiState = TodayUiState(
    combined = "3h 42m",
    shared = "20m",
    devices = listOf(
        TodayUiState.DeviceRow("aa", "Phone", DeviceKind.PHONE, "2h 10m"),
        TodayUiState.DeviceRow("bb", "Tablet", DeviceKind.TABLET, "1h 52m"),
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
                "aa",
                "Phone",
                listOf(
                    previewSlice("WhatsApp", 2, "07:10", "07:19", "9m", 0f, 0.02f),
                    previewSlice("Chrome", 1, "07:19", "07:54", "34m", 0.02f, 0.08f),
                    previewSlice("Maps", null, "08:46", "09:12", "26m", 0.22f, 0.06f),
                    previewSlice("YouTube", 0, "10:08", "10:52", "43m", 0.41f, 0.1f),
                    previewSlice("Chrome", 1, "10:52", "11:27", "35m", 0.51f, 0.08f),
                    previewSlice("WhatsApp", 2, "12:32", "12:45", "13m", 0.74f, 0.03f),
                    previewSlice("Camera", null, "13:24", "13:24", "<1m", 0.86f, 0.001f),
                ),
            ),
            TodayUiState.Lane(
                "bb",
                "Tablet",
                listOf(
                    previewSlice("YouTube", 0, "10:56", "12:23", "1h 27m", 0.52f, 0.2f),
                    previewSlice("Netflix", null, "13:02", "14:12", "1h 9m", 0.81f, 0.16f),
                ),
            ),
        ),
        shared = listOf(TodayUiState.Span(0.52f, 0.07f), TodayUiState.Span(0.81f, 0.05f)),
    ),
    notice = TodayUiState.Notice.NONE,
)

internal fun previewSlice(
    name: String,
    rank: Int?,
    startLabel: String,
    endLabel: String,
    time: String,
    start: Float,
    width: Float,
) = TodayUiState.Slice(name, rank, startedAt = 0, startLabel, endLabel, time, TodayUiState.Span(start, width))
