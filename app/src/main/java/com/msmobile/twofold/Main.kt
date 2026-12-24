package com.msmobile.twofold

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.msmobile.twofold.home.HomeScreen
import com.msmobile.twofold.navigation.AppDestination
import com.msmobile.twofold.ui.theme.TwofoldTheme

/**
 * Root composable: owns the back stack and maps every [AppDestination] to its screen.
 * ViewModels are scoped to their back-stack entry, so screens obtain them with `hiltViewModel()`.
 * To add a screen: add a key to [AppDestination] and an `entry<…>` below.
 */
@Composable
fun Main() {
    TwofoldTheme {
        val backStack = rememberNavBackStack(AppDestination.Home)
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<AppDestination.Home> {
                    HomeScreen()
                }
            },
        )
    }
}
