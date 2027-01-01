package com.msmobile.usagesync

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.msmobile.usagesync.apps.DeviceAppsScreen
import com.msmobile.usagesync.home.HomeScreen
import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.navigation.goBack
import com.msmobile.usagesync.onboarding.OnboardingScreen
import com.msmobile.usagesync.platform.LocalPlatform
import com.msmobile.usagesync.platform.Platform
import com.msmobile.usagesync.settings.SettingsScreen
import com.msmobile.usagesync.ui.theme.UsageSyncTheme
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/**
 * Root composable: owns the back stack and maps every [AppDestination] to its screen.
 * ViewModels are scoped to their back-stack entry, so screens obtain them with [sharedViewModel].
 * [openApps] asks for the list of apps on all devices, on top of Home.
 * To add a screen: add a key to [AppDestination] and an `entry<…>` below.
 */
@Composable
fun Main(viewModels: ViewModels, platform: Platform, openApps: Boolean, onAppsOpened: () -> Unit) {
    CompositionLocalProvider(LocalViewModels provides viewModels, LocalPlatform provides platform) {
        val viewModel = sharedViewModel { main() }
        val start by viewModel.start.collectAsStateWithLifecycle()
        UsageSyncTheme {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                start?.let { AppNavigation(it, openApps, onAppsOpened) }
            }
        }
    }
}

/** Android finds the serializers of navigation keys by reflection; other platforms need the list. */
private val navigationState = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AppDestination.Onboarding::class, AppDestination.Onboarding.serializer())
            subclass(AppDestination.Home::class, AppDestination.Home.serializer())
            subclass(AppDestination.Settings::class, AppDestination.Settings.serializer())
            subclass(AppDestination.DeviceApps::class, AppDestination.DeviceApps.serializer())
        }
    }
}

@Composable
private fun AppNavigation(start: AppDestination, openApps: Boolean, onAppsOpened: () -> Unit) {
    val backStack = rememberNavBackStack(navigationState, start)
    LaunchedEffect(openApps) {
        if (!openApps) return@LaunchedEffect
        val allApps = AppDestination.DeviceApps(null)
        if (AppDestination.Home in backStack && backStack.last() != allApps) backStack.add(allApps)
        onAppsOpened()
    }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.goBack() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<AppDestination.Onboarding> {
                OnboardingScreen(
                    onFinished = {
                        backStack.add(AppDestination.Home)
                        backStack.remove(AppDestination.Onboarding)
                    },
                )
            }
            entry<AppDestination.Home> {
                HomeScreen(
                    onOpenSettings = { backStack.add(AppDestination.Settings) },
                    onOpenDevice = { backStack.add(AppDestination.DeviceApps(it)) },
                    onOpenAllDevices = { backStack.add(AppDestination.DeviceApps(null)) },
                )
            }
            entry<AppDestination.DeviceApps> {
                DeviceAppsScreen(deviceId = it.deviceId, onNavigateUp = { backStack.goBack() })
            }
            entry<AppDestination.Settings> {
                SettingsScreen(onNavigateUp = { backStack.goBack() })
            }
        },
    )
}
