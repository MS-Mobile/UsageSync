package com.msmobile.usagesync

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.msmobile.usagesync.apps.DeviceAppsScreen
import com.msmobile.usagesync.home.HomeScreen
import com.msmobile.usagesync.navigation.AppDestination
import com.msmobile.usagesync.onboarding.OnboardingScreen
import com.msmobile.usagesync.settings.SettingsScreen
import com.msmobile.usagesync.ui.theme.UsageSyncTheme

/**
 * Root composable: owns the back stack and maps every [AppDestination] to its screen.
 * ViewModels are scoped to their back-stack entry, so screens obtain them with `hiltViewModel()`.
 * To add a screen: add a key to [AppDestination] and an `entry<…>` below.
 */
@Composable
fun Main(viewModel: MainViewModel = hiltViewModel()) {
    val start by viewModel.start.collectAsStateWithLifecycle()
    UsageSyncTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            start?.let { AppNavigation(it) }
        }
    }
}

@Composable
private fun AppNavigation(start: AppDestination) {
    val backStack = rememberNavBackStack(start)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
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
                )
            }
            entry<AppDestination.DeviceApps> {
                DeviceAppsScreen(deviceId = it.deviceId, onNavigateUp = { backStack.removeLastOrNull() })
            }
            entry<AppDestination.Settings> {
                SettingsScreen(onNavigateUp = { backStack.removeLastOrNull() })
            }
        },
    )
}
