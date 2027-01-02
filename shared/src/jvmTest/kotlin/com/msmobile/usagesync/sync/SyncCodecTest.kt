package com.msmobile.usagesync.sync

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.device.DeviceKind
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.usage.Session
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class SyncCodecTest {
    private val codec = SyncCodec()
    private val date = LocalDate.of(2026, 12, 23)
    private val day = DayRange.utc(date)

    @Test
    fun `sessions crossing midnight are split between days`() {
        val session = Session("a", day.end - 10, day.end + 20, open = true)
        val first = codec.decodeUsage(codec.encodeUsage("ab12", date, listOf(session)))
        val second = codec.decodeUsage(codec.encodeUsage("ab12", date.plusDays(1), listOf(session)))
        assertEquals(listOf(Session("a", day.end - 10, day.end)), first)
        assertEquals(listOf(Session("a", day.end, day.end + 20, open = true)), second)
    }

    @Test
    fun `encoding does not depend on input order`() {
        val sessions = listOf(Session("b", day.start, day.start + 5), Session("a", day.start, day.start + 9))
        assertEquals(codec.encodeUsage("ab12", date, sessions), codec.encodeUsage("ab12", date, sessions.reversed()))
    }

    @Test
    fun `device round trips`() {
        val device = Device("ab12", "My tablet", DeviceKind.TABLET, 42, "SM-X730")
        assertEquals(device, codec.decodeDevice(codec.encodeDevice(device)))
    }

    @Test
    fun `computer round trips`() {
        val device = Device("ab12", "My PC", DeviceKind.COMPUTER, 42)
        assertEquals(device, codec.decodeDevice(codec.encodeDevice(device)))
    }

    @Test
    fun `a kind from a newer version becomes other`() {
        val text = """{"schema":1,"deviceId":"ab12","name":"My watch","kind":"WATCH","updatedAt":42}"""
        assertEquals(Device("ab12", "My watch", DeviceKind.OTHER, 42), codec.decodeDevice(text))
    }

    @Test
    fun `newer schema and damaged files are told apart`() {
        assertThrows(NewerSchemaException::class.java) { codec.decodeUsage("""{"schema":2,"other":true}""") }
        assertThrows(SerializationException::class.java) { codec.decodeUsage("not json") }
    }

    @Test
    fun `file names round trip`() {
        assertEquals(FileName.Usage("ab12", date), FileName.parse(FileName.Usage("ab12", date).value))
        assertEquals(FileName.DeviceInfo("ab12"), FileName.parse(FileName.DeviceInfo("ab12").value))
        assertNull(FileName.parse("something-else.json"))
        assertNull(FileName.parse("usage_ab12_2026-99-99.json"))
    }
}
