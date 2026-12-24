package com.msmobile.twofold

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
import com.msmobile.twofold.home.HomeScreen
import com.msmobile.twofold.navigation.AppDestination
import com.msmobile.twofold.onboarding.OnboardingScreen
import com.msmobile.twofold.settings.SettingsScreen
import com.msmobile.twofold.ui.theme.TwofoldTheme

/**
 * Root composable: owns the back stack and maps every [AppDestination] to its screen.
 * ViewModels are scoped to their back-stack entry, so screens obtain them with `hiltViewModel()`.
 * To add a screen: add a key to [AppDestination] and an `entry<…>` below.
 */
@Composable
fun Main(viewModel: MainViewModel = hiltViewModel()) {
    val start by viewModel.start.collectAsStateWithLifecycle()
    TwofoldTheme {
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
                HomeScreen(onOpenSettings = { backStack.add(AppDestination.Settings) })
            }
            entry<AppDestination.Settings> {
                SettingsScreen(onNavigateUp = { backStack.removeLastOrNull() })
            }
        },
    )
}
