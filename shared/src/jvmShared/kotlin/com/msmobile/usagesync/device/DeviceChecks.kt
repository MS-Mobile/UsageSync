package com.msmobile.usagesync.device

/** Whether the settings this app depends on are in place. */
interface DeviceChecks {
    /** Whether the user must change system settings before the app works. */
    val needsSetup: Boolean

    fun hasUsageAccess(): Boolean

    fun isBatteryUnrestricted(): Boolean

    fun hasAutomaticTime(): Boolean

    fun isXiaomi(): Boolean
}
