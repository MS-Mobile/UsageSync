package com.msmobile.usagesync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

val LocalViewModels = staticCompositionLocalOf<ViewModels> { error("No ViewModels provided") }

/** What `hiltViewModel()` does on Android, for every platform. */
@Composable
inline fun <reified VM : ViewModel> sharedViewModel(crossinline create: ViewModels.() -> VM): VM {
    val viewModels = LocalViewModels.current
    return viewModel { viewModels.create() }
}
