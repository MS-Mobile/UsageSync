package com.msmobile.usagesync.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Every screen the app can navigate to. Keys are `@Serializable` so `rememberNavBackStack` can save
 * the back stack across configuration changes and process death. Screen arguments are key properties.
 */
@Serializable
sealed interface AppDestination : NavKey {
    @Serializable
    data object Onboarding : AppDestination

    @Serializable
    data object Home : AppDestination

    @Serializable
    data object Settings : AppDestination

    /** Time per app on one device, or on all of them when [deviceId] is null. */
    @Serializable
    data class DeviceApps(val deviceId: String?) : AppDestination
}
