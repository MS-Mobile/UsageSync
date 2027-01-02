package com.msmobile.usagesync.device

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemDeviceIdentity @Inject constructor(@ApplicationContext private val context: Context) : DeviceIdentity {
    /** Stays the same after reinstalling with the same signing key. */
    @SuppressLint("HardwareIds")
    override val rawId: String = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)

    /** Read every time, because the user can change it in Android's settings. */
    override val defaultName: String
        get() = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.ifBlank { null } ?: model

    override val model: String = Build.MODEL

    override val kind: DeviceKind
        get() {
            val isTablet = context.resources.configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
            return if (isTablet) DeviceKind.TABLET else DeviceKind.PHONE
        }

    private companion object {
        const val TABLET_MIN_WIDTH_DP = 600
    }
}
