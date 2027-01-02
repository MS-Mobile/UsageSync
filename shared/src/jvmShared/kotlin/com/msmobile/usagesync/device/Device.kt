package com.msmobile.usagesync.device

/**
 * [name] can be changed, [model] can't. It is null when the device runs a version that doesn't send it.
 * [updatedAt] is when this device's usage was last known to be complete.
 */
data class Device(
    val id: String,
    val name: String,
    val kind: DeviceKind,
    val updatedAt: Long,
    val model: String? = null,
) {
    /** The model, unless it would only repeat the name. */
    val detail: String?
        get() = model?.takeUnless { it.isBlank() || it.equals(name, ignoreCase = true) }
}
