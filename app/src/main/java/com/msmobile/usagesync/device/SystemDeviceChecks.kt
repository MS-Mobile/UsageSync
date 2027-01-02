package com.msmobile.usagesync.device

import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemDeviceChecks @Inject constructor(@ApplicationContext private val context: Context) : DeviceChecks {
    override val needsSetup = true

    override fun hasUsageAccess(): Boolean =
        context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED

    override fun isBatteryUnrestricted(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    override fun hasAutomaticTime(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 0) == 1

    override fun hasAutostartSetting(): Boolean = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    override fun isAutostartOn(): Boolean? = null
}
