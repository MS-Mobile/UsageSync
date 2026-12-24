package com.msmobile.usagesync.util

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Opens system screens, falling back to a more general one when a brand lacks it. */
class SystemSettings(private val context: Context) {
    private val packageUri = Uri.fromParts("package", context.packageName, null)
    private val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)

    /** Goes straight to this app's switch where Android allows it, else to the list of apps. */
    fun usageAccess() = open(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, packageUri),
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
    )

    @SuppressLint("BatteryLife") // Installed directly, not through the Play Store.
    fun battery() = open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri), appDetails)

    fun autostart() = open(
        Intent().setComponent(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
        ),
        appDetails,
    )

    fun dateTime() = open(Intent(Settings.ACTION_DATE_SETTINGS), Intent(Settings.ACTION_SETTINGS))

    private fun open(intent: Intent, fallback: Intent) = try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(fallback)
    } catch (_: SecurityException) {
        context.startActivity(fallback)
    }
}
