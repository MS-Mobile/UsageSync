package com.msmobile.usagesync.device

import com.msmobile.usagesync.storage.SessionStore
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OwnDevice @Inject constructor(private val identity: DeviceIdentity, private val store: SessionStore) {
    /** Hash of what the platform uses to recognize this device. */
    val id: String = MessageDigest.getInstance("SHA-256")
        .digest(identity.rawId.encodeToByteArray())
        .take(8)
        .joinToString("") { "%02x".format(it) }

    suspend fun current(): Device {
        val state = store.state()
        return Device(
            id = id,
            name = state.deviceName ?: identity.defaultName,
            kind = identity.kind,
            updatedAt = state.collectedAt ?: 0L,
            model = identity.model,
        )
    }
}
