package com.msmobile.usagesync.device

import javax.inject.Inject

/** Windows needs no permission to see the window in use and doesn't stop background apps. */
class WindowsDeviceChecks @Inject constructor() : DeviceChecks {
    override val needsSetup = false
    override fun hasUsageAccess() = true
    override fun isBatteryUnrestricted() = true
    override fun hasAutomaticTime() = true
    override fun isXiaomi() = false
}
