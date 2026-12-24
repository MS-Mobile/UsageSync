package com.msmobile.usagesync.device

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.msmobile.usagesync.storage.SessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OwnDevice @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: SessionStore,
) {
    /** Hash of ANDROID_ID, which stays the same after reinstalling with the same signing key. */
    @SuppressLint("HardwareIds")
    val id: String = MessageDigest.getInstance("SHA-256")
        .digest(Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).encodeToByteArray())
        .take(8)
        .joinToString("") { "%02x".format(it) }

    suspend fun current(): Device {
        val state = store.state()
        val isTablet = context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
        return Device(
            id = id,
            name = state.deviceName ?: Build.MODEL,
            kind = if (isTablet) DeviceKind.TABLET else DeviceKind.PHONE,
            updatedAt = state.collectedAt ?: 0L,
        )
    }

    private companion object {
        const val TABLET_MIN_WIDTH_DP = 600
    }
}
