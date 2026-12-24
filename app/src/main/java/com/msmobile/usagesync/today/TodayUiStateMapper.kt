package com.msmobile.usagesync.today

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
        val sharedLength = summary.shared.sumOf { it.length }
        return TodayUiState(
            combined = duration(summary.combined),
            shared = sharedLength.takeIf { it >= MINUTE }?.let(::duration),
            devices = summary.devices.map { deviceRow(it, summary, accents.getValue(it.device.id), zone) },
            sharedShare = share(sharedLength, summary.combined),
            timeline = timeline(summary, accents, zone),
            notice = when {
                !summary.hasUsageAccess -> TodayUiState.Notice.USAGE_ACCESS
                summary.syncStatus in NOT_CONNECTED -> TodayUiState.Notice.CONNECT_DRIVE
                summary.devices.size < 2 -> TodayUiState.Notice.OTHER_DEVICE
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
        val hasDataToday = updatedAt >= summary.dayStart
        val sharedOnDevice = item.usage.sumOf { own -> summary.shared.sumOf { own.clipTo(it)?.length ?: 0L } }
        return TodayUiState.DeviceRow(
            id = item.device.id,
            name = item.device.name,
            accent = accent,
            total = if (hasDataToday) duration(item.total) else null,
            updatedAt = when {
                updatedAt == 0L -> "–"
                hasDataToday -> TIME.at(updatedAt, zone)
                else -> DATE_TIME.at(updatedAt, zone)
            },
            isStale = !hasDataToday || summary.calculatedAt - updatedAt > STALE_AFTER,
            ownShare = share(item.total - sharedOnDevice, summary.combined),
        )
    }

    private fun timeline(
        summary: TodaySummary,
        accents: Map<String, DeviceAccent>,
        zone: ZoneId,
    ): TodayUiState.Timeline? {
        val start = summary.devices.flatMap { it.usage }.minOfOrNull { it.start } ?: return null
        val range = Interval(start, maxOf(summary.calculatedAt, start + MINUTE))
        fun spans(intervals: List<Interval>) = intervals.mapNotNull { it.clipTo(range) }.map {
            TodayUiState.Span(share(it.start - range.start, range.length), share(it.length, range.length))
        }
        return TodayUiState.Timeline(
            startLabel = TIME.at(range.start, zone),
            endLabel = TIME.at(range.end, zone),
            lanes = summary.devices.map {
                TodayUiState.Lane(it.device.name, accents.getValue(it.device.id), spans(it.usage))
            },
            shared = spans(summary.shared),
        )
    }

    /** Each device gets its kind's color, unless another device already has it. */
    private fun accents(devices: List<Device>): Map<String, DeviceAccent> {
        val accents = mutableMapOf<String, DeviceAccent>()
        devices.forEach { device ->
            val preferred = if (device.kind == DeviceKind.PHONE) DeviceAccent.PHONE else DeviceAccent.TABLET
            val free = listOf(preferred, DeviceAccent.PHONE, DeviceAccent.TABLET).firstOrNull { it !in accents.values }
            accents[device.id] = free ?: DeviceAccent.OTHER
        }
        return accents
    }

    private fun share(part: Long, whole: Long): Float = if (whole <= 0) 0f else part.toFloat() / whole

    private fun duration(millis: Long): String {
        val minutes = millis / MINUTE
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }

    private fun DateTimeFormatter.at(timestamp: Long, zone: ZoneId): String =
        format(Instant.ofEpochMilli(timestamp).atZone(zone))

    private companion object {
        const val MINUTE = 60_000L
        const val STALE_AFTER = 60 * MINUTE
        val NOT_CONNECTED = setOf(SyncStatus.NEVER, SyncStatus.NEEDS_SIGN_IN)
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")
    }
}
