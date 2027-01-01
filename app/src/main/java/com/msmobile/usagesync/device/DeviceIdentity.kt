package com.msmobile.usagesync.device

/** What the platform knows about this device. */
interface DeviceIdentity {
    /** Survives a reinstall and never leaves the device. */
    val rawId: String
    val defaultName: String
    val kind: DeviceKind
}
