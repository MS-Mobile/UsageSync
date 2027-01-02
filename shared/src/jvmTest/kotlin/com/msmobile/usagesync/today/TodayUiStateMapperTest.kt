package com.msmobile.usagesync.today

import com.msmobile.usagesync.apps.AppSlice
import com.msmobile.usagesync.apps.TopApps
import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.sync.SyncStatus
import com.msmobile.usagesync.totals.Interval
import com.msmobile.usagesync.totals.TodaySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("50m", state.device("aa").total)
        assertEquals(TodayUiState.Notice.NONE, state.notice)
    }

    @Test
    fun `timeline runs from the first use until the last update`() {
        val timeline = requireNotNull(map(summary(tabletUpdatedAt = now).copy(calculatedAt = now + 30 * minute)).timeline)
        assertEquals("01:40", timeline.startLabel)
        assertEquals("03:20", timeline.endLabel)
        assertEquals(listOf(TodayUiState.Span(0.4f, 0.5f)), timeline.lane("aa").slices.map { it.span })
        assertEquals(listOf(TodayUiState.Span(0f, 0.6f)), timeline.lane("bb").slices.map { it.span })
        assertEquals(listOf(TodayUiState.Span(0.4f, 0.2f)), timeline.shared)
    }

    @Test
    fun `another device is silent two days after its last update`() {
        val limit = now - 2 * 24 * 60 * minute
        assertNull(map(summary(tabletUpdatedAt = limit)).device("bb").silence)
        val state = map(summary(tabletUpdatedAt = limit - minute))
        assertEquals(TodayUiState.Silence("21/12"), state.device("bb").silence)
        assertEquals(TodayUiState.Notice.SILENT_DEVICE, state.notice)
        assertEquals(TodayUiState.Silence(null), map(summary(tabletUpdatedAt = 0)).device("bb").silence)
    }

    @Test
    fun `being offline here does not make other devices silent`() {
        val lastSyncAt = now - 5 * 24 * 60 * minute
        val state = map(summary(tabletUpdatedAt = lastSyncAt).copy(lastSyncAt = lastSyncAt))
        assertNull(state.device("bb").silence)
        assertEquals(TodayUiState.Notice.NONE, state.notice)
    }

    @Test
    fun `this device is never called silent`() {
        val base = summary(tabletUpdatedAt = now)
        val devices = base.devices.map { it.copy(device = it.device.copy(updatedAt = if (it.device.id == "aa") 0 else now)) }
        assertNull(map(base.copy(devices = devices)).device("aa").silence)
    }

    @Test
    fun `other device without data today has no total`() {
        assertNull(map(summary(tabletUpdatedAt = dayStart - 1)).device("bb").total)
    }

    @Test
    fun `notices follow priority`() {
        val base = summary(tabletUpdatedAt = now)
        val noAccess = base.copy(hasUsageAccess = false, syncStatus = SyncStatus.NEEDS_SIGN_IN)
        assertEquals(TodayUiState.Notice.USAGE_ACCESS, map(noAccess).notice)
        assertEquals(TodayUiState.Notice.CONNECT_DRIVE, map(base.copy(syncStatus = SyncStatus.NEEDS_SIGN_IN)).notice)
        assertEquals(TodayUiState.Notice.CONNECT_DRIVE, map(base.copy(syncStatus = SyncStatus.NEVER)).notice)
        assertEquals(TodayUiState.Notice.DRIVE_FULL, map(base.copy(syncStatus = SyncStatus.DRIVE_FULL)).notice)
        assertEquals(TodayUiState.Notice.UPDATE_REQUIRED, map(base.copy(syncStatus = SyncStatus.UPDATE_REQUIRED)).notice)
        assertEquals(TodayUiState.Notice.NONE, map(base.copy(syncStatus = SyncStatus.NETWORK_ERROR)).notice)
        val firstSync = base.copy(syncStatus = SyncStatus.FIRST_SYNC, devices = base.devices.take(1))
        assertEquals(TodayUiState.Notice.FIRST_SYNC, map(firstSync).notice)
        assertEquals(TodayUiState.Notice.OTHER_DEVICE, map(base.copy(devices = base.devices.take(1))).notice)
    }

    @Test
    fun `devices are ordered by use on every device, in the cards and the timeline`() {
        val base = summary(tabletUpdatedAt = now)
        val extra = listOf("c1" to 1, "c3" to 70, "c2" to 1).map { (id, minutes) ->
            TodaySummary.DeviceTotal(Device(id, "Phone $id", DeviceKind.PHONE, now), minutes * minute, emptyList())
        }
        val devices = base.devices + extra
        listOf(devices, devices.reversed()).forEach {
            val state = map(base.copy(devices = it))
            assertEquals(listOf("c3", "bb", "aa", "c1", "c2"), state.devices.map { device -> device.id })
            assertEquals(state.devices.map { device -> device.id }, requireNotNull(state.timeline).lanes.map { lane -> lane.deviceId })
        }
    }

    @Test
    fun `slices carry the app, its rank and the exact time`() {
        val top = TopApps(listOf(TopApps.AppTime("youtube", "YouTube", 60 * minute)), 50 * minute)
        val timeline = requireNotNull(map(summary(tabletUpdatedAt = now).copy(topApps = top)).timeline)
        val start = dayStart + 100 * minute
        assertEquals(
            listOf(
                TodayUiState.Slice("Chrome", null, start + 40 * minute, "02:20", "03:10", "50m", TodayUiState.Span(0.4f, 0.5f)),
            ),
            timeline.lane("aa").slices,
        )
        assertEquals(
            listOf(TodayUiState.Slice("YouTube", 0, start, "01:40", "02:40", "1h 0m", TodayUiState.Span(0f, 0.6f))),
            timeline.lane("bb").slices,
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
        val top = TopApps(
            listOf(TopApps.AppTime("youtube", "YouTube", 60 * minute), TopApps.AppTime("chrome", "Chrome", 30 * minute)),
            otherTime = 10 * minute,
        )
        val expected = listOf(
            TodayUiState.AppShare("YouTube", 0, "1h 0m", 0.6f),
            TodayUiState.AppShare("Chrome", 1, "30m", 0.3f),
            TodayUiState.AppShare(null, null, "10m", 0.1f),
        )
        assertEquals(expected, map(summary(tabletUpdatedAt = now).copy(topApps = top)).topApps)
    }

    private fun TodayUiState.device(id: String) = devices.single { it.id == id }

    private fun TodayUiState.Timeline.lane(deviceId: String) = lanes.single { it.deviceId == deviceId }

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
                    listOf(AppSlice("chrome", "Chrome", Interval(start + 40 * minute, start + 90 * minute))),
                ),
                TodaySummary.DeviceTotal(
                    Device("bb", "Tablet", DeviceKind.TABLET, tabletUpdatedAt),
                    60 * minute,
                    listOf(Interval(start, start + 60 * minute)),
                    listOf(AppSlice("youtube", "YouTube", Interval(start, start + 60 * minute))),
                ),
            ),
            dayStart = dayStart,
            calculatedAt = now,
            hasUsageAccess = true,
            syncStatus = SyncStatus.OK,
            lastSyncAt = now,
        )
    }
}
