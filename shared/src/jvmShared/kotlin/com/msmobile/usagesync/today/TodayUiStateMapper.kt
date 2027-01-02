package com.msmobile.usagesync.today

import com.msmobile.usagesync.apps.AppSlice
import com.msmobile.usagesync.apps.TopApps
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.TodaySummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class TodayUiStateMapper @Inject constructor() {
    fun map(summary: TodaySummary, zone: ZoneId): TodayUiState {
        // The ID settles ties, so that every device shows the same order.
        val devices = summary.devices.sortedWith(compareByDescending<TodaySummary.DeviceTotal> { it.total }.thenBy { it.device.id })
        val sharedLength = summary.shared.sumOf { it.length }
        val rows = devices.map { deviceRow(it, summary, zone) }
        return TodayUiState(
            combined = durationText(summary.combined),
            shared = sharedLength.takeIf { it >= MINUTE }?.let(::durationText),
            devices = rows,
            topApps = topApps(summary.topApps),
            timeline = timeline(summary, devices, zone),
            notice = when {
                !summary.hasUsageAccess -> TodayUiState.Notice.USAGE_ACCESS
                !summary.syncStatus.isDriveConnected -> TodayUiState.Notice.CONNECT_DRIVE
                summary.syncStatus == SyncStatus.UPDATE_REQUIRED -> TodayUiState.Notice.UPDATE_REQUIRED
                summary.syncStatus == SyncStatus.DRIVE_FULL -> TodayUiState.Notice.DRIVE_FULL
                summary.syncStatus == SyncStatus.FIRST_SYNC -> TodayUiState.Notice.FIRST_SYNC
                summary.devices.size < 2 -> TodayUiState.Notice.OTHER_DEVICE
                rows.any { it.silence != null } -> TodayUiState.Notice.SILENT_DEVICE
                else -> TodayUiState.Notice.NONE
            },
        )
    }

    private fun deviceRow(
        item: TodaySummary.DeviceTotal,
        summary: TodaySummary,
        zone: ZoneId,
    ): TodayUiState.DeviceRow {
        val updatedAt = item.device.updatedAt
        return TodayUiState.DeviceRow(
            id = item.device.id,
            name = item.device.name,
            kind = item.device.kind,
            total = if (updatedAt >= summary.dayStart) durationText(item.total) else null,
            silence = if (isSilent(item.device, summary)) {
                TodayUiState.Silence(since = if (updatedAt == 0L) null else DATE.at(updatedAt, zone))
            } else {
                null
            },
            model = item.device.detail,
        )
    }

    /** Compared with the last successful sync, so being offline here does not blame the other devices. */
    private fun isSilent(device: Device, summary: TodaySummary): Boolean {
        val isOwn = device.id == summary.devices.first().device.id
        return !isOwn && summary.lastSyncAt != null && summary.lastSyncAt - device.updatedAt > SILENT_AFTER
    }

    private fun topApps(top: TopApps): List<TodayUiState.AppShare> {
        val whole = top.apps.sumOf { it.time } + top.otherTime
        val apps = top.apps.mapIndexed { rank, app ->
            TodayUiState.AppShare(app.name, rank, appTimeText(app.time), share(app.time, whole))
        }
        val others = TodayUiState.AppShare(null, null, appTimeText(top.otherTime), share(top.otherTime, whole))
        return if (top.otherTime > 0) apps + others else apps
    }

    private fun timeline(
        summary: TodaySummary,
        devices: List<TodaySummary.DeviceTotal>,
        zone: ZoneId,
    ): TodayUiState.Timeline? {
        val usage = summary.devices.flatMap { it.usage }
        val start = usage.minOfOrNull { it.start } ?: return null
        // Ends at the last update, not now, so opening the app does not move it.
        val end = maxOf(summary.devices.first().device.updatedAt, usage.maxOf { it.end })
        val range = Interval(start, maxOf(end, start + MINUTE))
        fun span(interval: Interval) =
            TodayUiState.Span(share(interval.start - range.start, range.length), share(interval.length, range.length))
        fun slice(slice: AppSlice) = TodayUiState.Slice(
            name = slice.name,
            rank = summary.topApps.rankOf(slice.app),
            startedAt = slice.interval.start,
            startLabel = TIME.at(slice.interval.start, zone),
            endLabel = TIME.at(slice.interval.end, zone),
            time = appTimeText(slice.interval.length),
            span = span(slice.interval),
        )
        return TodayUiState.Timeline(
            startLabel = TIME.at(range.start, zone),
            endLabel = TIME.at(range.end, zone),
            lanes = devices.map { TodayUiState.Lane(it.device.id, it.device.name, it.slices.map(::slice), it.device.detail) },
            shared = summary.shared.map(::span),
        )
    }

    private fun share(part: Long, whole: Long): Float = if (whole <= 0) 0f else part.toFloat() / whole

    private fun DateTimeFormatter.at(timestamp: Long, zone: ZoneId): String =
        format(Instant.ofEpochMilli(timestamp).atZone(zone))

    private companion object {
        const val MINUTE = 60_000L
        const val SILENT_AFTER = 2 * 24 * 60 * MINUTE
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    }
}
