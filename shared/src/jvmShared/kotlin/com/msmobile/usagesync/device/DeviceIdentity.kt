package com.msmobile.usagesync.device

/** What the platform knows about this device. */
interface DeviceIdentity {
    /** Survives a reinstall and never leaves the device. */
    val rawId: String

    /** The name given to this device in its system settings. */
    val defaultName: String
    val model: String?
    val kind: DeviceKind
}
