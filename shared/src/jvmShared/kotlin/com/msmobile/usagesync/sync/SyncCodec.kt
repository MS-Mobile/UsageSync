package com.msmobile.usagesync.sync

import com.msmobile.usagesync.device.Device
import com.msmobile.usagesync.totals.DayRange
import com.msmobile.usagesync.usage.Session
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject

class SyncCodec @Inject constructor() {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** The part of [sessions] inside the UTC [date]. Equal input always gives identical text. */
    fun encodeUsage(
        deviceId: String,
        date: LocalDate,
        sessions: List<Session>,
        names: Map<String, String> = emptyMap(),
    ): String {
        val day = DayRange.utc(date)
        val entries = sessions.mapNotNull { session ->
            session.interval.clipTo(day)?.let {
                UsageFile.Entry(session.app, it.start, it.end, session.open && it.end == session.end)
            }
        }.sortedWith(compareBy({ it.start }, { it.app }))
        return json.encodeToString(UsageFile(SCHEMA, deviceId, date.toString(), entries, names.toSortedMap()))
    }

    fun decodeUsage(text: String): List<Session> {
        checkSchema(text)
        return json.decodeFromString<UsageFile>(text).sessions.map { Session(it.app, it.start, it.end, it.open) }
    }

    fun decodeAppNames(text: String): Map<String, String> = json.decodeFromString<UsageFile>(text).names

    fun encodeDevice(device: Device): String =
        json.encodeToString(DeviceFile(SCHEMA, device.id, device.name, device.kind, device.updatedAt, device.model))

    fun decodeDevice(text: String): Device {
        checkSchema(text)
        return json.decodeFromString<DeviceFile>(text).let { Device(it.deviceId, it.name, it.kind, it.updatedAt, it.model) }
    }

    private fun checkSchema(text: String) {
        if (json.decodeFromString<Header>(text).schema > SCHEMA) throw NewerSchemaException()
    }

    @Serializable
    private data class Header(val schema: Int)

    private companion object {
        const val SCHEMA = 1
    }
}
