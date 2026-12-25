package com.msmobile.usagesync

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.msmobile.usagesync.apps.DeviceAppsScreen
import com.msmobile.usagesync.home.HomeScreen
import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.navigation.goBack
import com.msmobile.usagesync.onboarding.OnboardingScreen
import com.msmobile.usagesync.settings.SettingsScreen
import com.msmobile.usagesync.ui.theme.UsageSyncTheme

/**
 * Root composable: owns the back stack and maps every [AppDestination] to its screen.
 * ViewModels are scoped to their back-stack entry, so screens obtain them with `hiltViewModel()`.
 * [openApps] asks for the list of apps on all devices, on top of Home.
 * To add a screen: add a key to [AppDestination] and an `entry<…>` below.
 */
@Composable
fun Main(openApps: Boolean, onAppsOpened: () -> Unit, viewModel: MainViewModel = hiltViewModel()) {
    val start by viewModel.start.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAppLeft() }
    UsageSyncTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            start?.let { AppNavigation(it, openApps, onAppsOpened) }
        }
    }
}

@Composable
private fun AppNavigation(start: AppDestination, openApps: Boolean, onAppsOpened: () -> Unit) {
    val backStack = rememberNavBackStack(start)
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
