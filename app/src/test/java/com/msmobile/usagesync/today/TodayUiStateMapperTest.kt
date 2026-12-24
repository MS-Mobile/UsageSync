package com.msmobile.usagesync.today

import com.msmobile.usagesync.apps.TopApps
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.TodaySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class TodayUiStateMapperTest {
    private val minute = 60_000L
    private val dayStart = Instant.parse("2026-12-23T00:00:00Z").toEpochMilli()
    private val now = dayStart + 200 * minute

    @Test
    fun `durations, times and shares are ready to show`() {
        val state = map(summary(tabletUpdatedAt = now - 15 * minute))
        assertEquals("1h 30m", state.combined)
        assertEquals("20m", state.shared)
        assertEquals("50m", state.devices[0].total)
        assertEquals("03:20", state.devices[0].updatedAt)
        assertEquals("03:05", state.devices[1].updatedAt)
        assertEquals(TodayUiState.Notice.NONE, state.notice)
    }

    @Test
    fun `timeline runs from the first use until now`() {
        val timeline = requireNotNull(map(summary(tabletUpdatedAt = now)).timeline)
        assertEquals("01:40", timeline.startLabel)
        assertEquals("03:20", timeline.endLabel)
        assertEquals(listOf(TodayUiState.Span(0.4f, 0.5f)), timeline.lanes[0].spans)
        assertEquals(listOf(TodayUiState.Span(0f, 0.6f)), timeline.lanes[1].spans)
        assertEquals(listOf(TodayUiState.Span(0.4f, 0.2f)), timeline.shared)
    }

    @Test
    fun `other device is stale after an hour`() {
        assertFalse(map(summary(tabletUpdatedAt = now - 60 * minute)).devices[1].isStale)
        assertTrue(map(summary(tabletUpdatedAt = now - 61 * minute)).devices[1].isStale)
    }

    @Test
    fun `other device without data today has no total`() {
        assertNull(map(summary(tabletUpdatedAt = dayStart - 1)).devices[1].total)
    }

    @Test
    fun `notices follow priority`() {
        val base = summary(tabletUpdatedAt = now)
        val noAccess = base.copy(hasUsageAccess = false, syncStatus = SyncStatus.NEEDS_SIGN_IN)
        assertEquals(TodayUiState.Notice.USAGE_ACCESS, map(noAccess).notice)
        assertEquals(TodayUiState.Notice.CONNECT_DRIVE, map(base.copy(syncStatus = SyncStatus.NEEDS_SIGN_IN)).notice)
        assertEquals(TodayUiState.Notice.CONNECT_DRIVE, map(base.copy(syncStatus = SyncStatus.NEVER)).notice)
        val firstSync = base.copy(syncStatus = SyncStatus.FIRST_SYNC, devices = base.devices.take(1))
        assertEquals(TodayUiState.Notice.FIRST_SYNC, map(firstSync).notice)
        assertEquals(TodayUiState.Notice.OTHER_DEVICE, map(base.copy(devices = base.devices.take(1))).notice)
    }

    @Test
    fun `devices of the same kind get different colors`() {
        val base = summary(tabletUpdatedAt = now)
        val phones = base.devices.map { it.copy(device = it.device.copy(kind = DeviceKind.PHONE)) }
        assertEquals(
            listOf(DeviceAccent.PHONE, DeviceAccent.THIRD),
            map(base.copy(devices = phones)).devices.map { it.accent },
        )
    }

    @Test
    fun `other devices are ordered by use and keep their own colors`() {
        val base = summary(tabletUpdatedAt = now)
        val extra = (1..5).map {
            TodaySummary.DeviceTotal(Device("c$it", "Phone $it", DeviceKind.PHONE, now), it * minute, emptyList())
        }
        val state = map(base.copy(devices = base.devices + extra))
        assertEquals(listOf("aa", "bb", "c5", "c4", "c3", "c2", "c1"), state.devices.map { it.id })
        assertEquals(state.devices.map { it.accent }, requireNotNull(state.timeline).lanes.map { it.accent })
        val accents = state.devices.associate { it.id to it.accent }
        assertEquals(DeviceAccent.TABLET, accents["bb"])
        assertEquals(
            listOf(DeviceAccent.THIRD, DeviceAccent.FOURTH, DeviceAccent.FIFTH, DeviceAccent.OTHER, DeviceAccent.OTHER),
            (1..5).map { accents["c$it"] },
        )
    }

    @Test
    fun `an unused day has no timeline or shared time`() {
        val base = summary(tabletUpdatedAt = now)
        val unused = base.copy(
            combined = 0,
            overlap = 0,
            shared = emptyList(),
            devices = base.devices.map { it.copy(total = 0, usage = emptyList()) },
        )
        val state = map(unused)
        assertEquals("0m", state.combined)
        assertNull(state.shared)
        assertNull(state.timeline)
        assertEquals(emptyList<TodayUiState.AppShare>(), state.topApps)
    }

    @Test
    fun `top apps come first and the rest share one entry`() {
        val top = TopApps(listOf(TopApps.AppTime("YouTube", 60 * minute), TopApps.AppTime("Chrome", 30 * minute)), 10 * minute)
        val expected = listOf(
            TodayUiState.AppShare("YouTube", 0, "1h 0m", 0.6f),
            TodayUiState.AppShare("Chrome", 1, "30m", 0.3f),
            TodayUiState.AppShare(null, null, "10m", 0.1f),
        )
        assertEquals(expected, map(summary(tabletUpdatedAt = now).copy(topApps = top)).topApps)
    }

    private fun map(summary: TodaySummary) = TodayUiStateMapper().map(summary, ZoneOffset.UTC)

    private fun summary(tabletUpdatedAt: Long): TodaySummary {
        val start = dayStart + 100 * minute
        return TodaySummary(
            combined = 90 * minute,
            overlap = 20 * minute,
            shared = listOf(Interval(start + 40 * minute, start + 60 * minute)),
            devices = listOf(
                TodaySummary.DeviceTotal(
                    Device("aa", "Phone", DeviceKind.PHONE, now),
                    50 * minute,
                    listOf(Interval(start + 40 * minute, start + 90 * minute)),
                ),
                TodaySummary.DeviceTotal(
                    Device("bb", "Tablet", DeviceKind.TABLET, tabletUpdatedAt),
                    60 * minute,
                    listOf(Interval(start, start + 60 * minute)),
                ),
            ),
            dayStart = dayStart,
            calculatedAt = now,
            hasUsageAccess = true,
            syncStatus = SyncStatus.OK,
        )
    }
}
