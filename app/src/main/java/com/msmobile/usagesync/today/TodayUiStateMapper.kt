package com.msmobile.usagesync.today

import com.msmobile.usagesync.apps.TopApps
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.TodaySummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class TodayUiStateMapper @Inject constructor() {
    fun map(summary: TodaySummary, zone: ZoneId): TodayUiState {
        val accents = accents(summary.devices.map { it.device })
        val devices = summary.devices.take(1) + summary.devices.drop(1).sortedByDescending { it.total }
        val sharedLength = summary.shared.sumOf { it.length }
        val rows = devices.map { deviceRow(it, summary, accents.getValue(it.device.id), zone) }
        return TodayUiState(
            combined = durationText(summary.combined),
            shared = sharedLength.takeIf { it >= MINUTE }?.let(::durationText),
            devices = rows,
            topApps = topApps(summary.topApps),
            timeline = timeline(summary, devices, accents, zone),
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
        accent: DeviceAccent,
        zone: ZoneId,
    ): TodayUiState.DeviceRow {
        val updatedAt = item.device.updatedAt
        return TodayUiState.DeviceRow(
            id = item.device.id,
            name = item.device.name,
            accent = accent,
            total = if (updatedAt >= summary.dayStart) durationText(item.total) else null,
            silence = if (isSilent(item.device, summary)) {
                TodayUiState.Silence(since = if (updatedAt == 0L) null else DATE.at(updatedAt, zone))
            } else {
                null
            },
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
        accents: Map<String, DeviceAccent>,
        zone: ZoneId,
    ): TodayUiState.Timeline? {
        val usage = summary.devices.flatMap { it.usage }
        val start = usage.minOfOrNull { it.start } ?: return null
        // Ends at the last update, not now, so opening the app does not move it.
        val end = maxOf(summary.devices.first().device.updatedAt, usage.maxOf { it.end })
        val range = Interval(start, maxOf(end, start + MINUTE))
        fun spans(intervals: List<Interval>) = intervals.mapNotNull { it.clipTo(range) }.map {
            TodayUiState.Span(share(it.start - range.start, range.length), share(it.length, range.length))
        }
        return TodayUiState.Timeline(
            startLabel = TIME.at(range.start, zone),
            endLabel = TIME.at(range.end, zone),
            lanes = devices.map {
                TodayUiState.Lane(it.device.name, accents.getValue(it.device.id), spans(it.usage))
            },
            shared = spans(summary.shared),
        )
    }

    /** The first phone and the first tablet get their own colors; every other device gets the next free one. */
    private fun accents(devices: List<Device>): Map<String, DeviceAccent> {
        val spare = ArrayDeque(listOf(DeviceAccent.THIRD, DeviceAccent.FOURTH, DeviceAccent.FIFTH))
        val used = mutableSetOf<DeviceAccent>()
        return devices.associate { device ->
            val preferred = if (device.kind == DeviceKind.PHONE) DeviceAccent.PHONE else DeviceAccent.TABLET
            device.id to if (used.add(preferred)) preferred else spare.removeFirstOrNull() ?: DeviceAccent.OTHER
        }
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
