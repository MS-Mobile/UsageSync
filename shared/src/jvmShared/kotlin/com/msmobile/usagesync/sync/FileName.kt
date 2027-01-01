package com.msmobile.usagesync.sync

import java.time.DateTimeException
import java.time.LocalDate

sealed interface FileName {
    val deviceId: String
    val value: String

    data class Usage(override val deviceId: String, val date: LocalDate) : FileName {
        override val value get() = "usage_${deviceId}_$date.json"
    }

    data class DeviceInfo(override val deviceId: String) : FileName {
        override val value get() = "device_$deviceId.json"
    }

    companion object {
        private val USAGE = Regex("""usage_([0-9a-f]+)_(\d{4}-\d{2}-\d{2})\.json""")
        private val DEVICE = Regex("""device_([0-9a-f]+)\.json""")

        fun parse(name: String): FileName? {
            DEVICE.matchEntire(name)?.let { return DeviceInfo(it.groupValues[1]) }
            val match = USAGE.matchEntire(name) ?: return null
            return try {
                Usage(match.groupValues[1], LocalDate.parse(match.groupValues[2]))
            } catch (_: DateTimeException) {
                null
            }
        }
    }
}
