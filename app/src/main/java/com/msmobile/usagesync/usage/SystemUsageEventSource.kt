package com.msmobile.usagesync.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserManager
import com.msmobile.usagesync.device.DeviceChecks
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemUsageEventSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val checks: DeviceChecks,
) : UsageEventSource {

    override fun events(from: Long, until: Long): List<UsageEvent>? {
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

    /** Only the default launcher: Android's Settings app also declares itself as a home screen. */
    override fun ignoredApps(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return setOfNotNull(launcher?.activityInfo?.packageName, "com.android.systemui")
    }

    private fun typeOf(eventType: Int): UsageEventType? = when (eventType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOPPED
        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
        UsageEvents.Event.KEYGUARD_SHOWN,
        UsageEvents.Event.DEVICE_SHUTDOWN,
        -> UsageEventType.CLOSE_ALL
        UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
        else -> null
    }
}
