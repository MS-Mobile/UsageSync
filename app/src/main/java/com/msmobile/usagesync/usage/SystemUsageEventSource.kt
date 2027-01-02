package com.msmobile.usagesync.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.UserManager
import com.msmobile.usagesync.device.DeviceChecks
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemUsageEventSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val checks: DeviceChecks,
) : UsageEventSource {

    override suspend fun events(from: Long, until: Long): List<UsageEvent>? {
        val unlocked = context.getSystemService(UserManager::class.java).isUserUnlocked
        if (!unlocked || !checks.hasUsageAccess()) return null

        val raw = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, until) ?: return null
        val events = mutableListOf<UsageEvent>()
        val event = UsageEvents.Event()
        while (raw.getNextEvent(event)) {
            val type = typeOf(event.eventType) ?: continue
            events += UsageEvent(event.timeStamp, type, event.packageName.orEmpty(), event.className.orEmpty())
        }
        return events.sortedBy { it.timestamp }
    }

    /**
     * The launcher, [SYSTEM_TOOLS] and built-in apps without an icon in the app drawer, such as Google Play services.
     * Only the default launcher counts: Android's Settings app also declares itself as a home screen.
     */
    override fun ignoredApps(apps: Set<String>): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return apps.filterTo(mutableSetOf()) {
            it == launcher?.activityInfo?.packageName || it in SYSTEM_TOOLS || isHiddenSystemApp(it)
        }
    }

    private fun isHiddenSystemApp(app: String): Boolean = try {
        val info = context.packageManager.getApplicationInfo(app, 0)
        val isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
        // An app the user disabled, such as a preinstalled YouTube, loses its icon but was still their choice to open.
        isSystem && info.enabled && context.packageManager.getLaunchIntentForPackage(app) == null
    } catch (_: PackageManager.NameNotFoundException) {
        // Uninstalled since it was used.
        false
    }

    private fun typeOf(eventType: Int): UsageEventType? = when (eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOPPED
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.DEVICE_SHUTDOWN,
        -> UsageEventType.CLOSE_ALL
        UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventType.LOCKED
        UsageEvents.Event.KEYGUARD_HIDDEN -> UsageEventType.UNLOCKED
        UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
        else -> null
    }

    private companion object {
        /** Xiaomi's Security has an icon, but mostly appears by itself: app lock, install checks, permission prompts. */
        val SYSTEM_TOOLS = setOf("com.android.systemui", "com.miui.securitycenter")
    }
}
