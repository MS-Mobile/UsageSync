package com.msmobile.usagesync.device

/** Whether the settings this app depends on are in place. */
interface DeviceChecks {
    fun hasUsageAccess(): Boolean

    fun isBatteryUnrestricted(): Boolean

    fun hasAutomaticTime(): Boolean

    fun isXiaomi(): Boolean
}
