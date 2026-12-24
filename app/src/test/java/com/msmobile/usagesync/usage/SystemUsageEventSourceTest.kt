package com.msmobile.usagesync.usage

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import com.msmobile.usagesync.device.DeviceChecks
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SystemUsageEventSourceTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `only system apps without an icon and system tools are ignored`() {
        install("play.services", isSystem = true, hasIcon = false)
        install("settings", isSystem = true, hasIcon = true)
        install("com.miui.securitycenter", isSystem = true, hasIcon = true)
        install("keyboard", isSystem = false, hasIcon = false)
        install("disabled.video", isSystem = true, hasIcon = false, isEnabled = false)

        val apps = setOf("play.services", "settings", "com.miui.securitycenter", "keyboard", "disabled.video", "uninstalled")
        val source = SystemUsageEventSource(context, mock<DeviceChecks>())
        assertEquals(setOf("play.services", "com.miui.securitycenter"), source.ignoredApps(apps))
    }

    private fun install(app: String, isSystem: Boolean, hasIcon: Boolean, isEnabled: Boolean = true) {
        val packages = shadowOf(context.packageManager)
        val info = ApplicationInfo().apply {
            packageName = app
            enabled = isEnabled
            flags = if (isSystem) ApplicationInfo.FLAG_SYSTEM else 0
        }
        packages.installPackage(PackageInfo().apply { packageName = app; applicationInfo = info })
        if (!hasIcon) return
        val activity = ComponentName(app, "Main")
        packages.addActivityIfNotPresent(activity)
        packages.addIntentFilterForActivity(
            activity,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
    }
}
