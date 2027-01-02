package com.msmobile.usagesync.device

/** Whether the settings this app depends on are in place. */
interface DeviceChecks {
    /** Whether the user must change system settings before the app works. */
    val needsSetup: Boolean

    fun hasUsageAccess(): Boolean

    fun isBatteryUnrestricted(): Boolean

    fun hasAutomaticTime(): Boolean

    /** Whether this system needs the user to allow the app to start by itself. */
    fun hasAutostartSetting(): Boolean

    /** Null when the system doesn't tell, which leaves only whether the user has opened the setting. */
    fun isAutostartOn(): Boolean?

    fun hasWidget(): Boolean
}
