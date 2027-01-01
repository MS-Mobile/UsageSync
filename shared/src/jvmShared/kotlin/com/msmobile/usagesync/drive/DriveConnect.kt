package com.msmobile.usagesync.drive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiEvent
import com.msmobile.usagesync.drive.DriveConnectViewModel.UiState
import com.msmobile.usagesync.platform.LocalPlatform
import com.msmobile.usagesync.resources.Res
import com.msmobile.usagesync.resources.drive_failed
import com.msmobile.usagesync.sharedViewModel
import org.jetbrains.compose.resources.stringResource

/** Returns the action that starts connecting Google Drive. Failures are shown to the user here. */
@Composable
fun rememberDriveConnect(
    onConnected: () -> Unit,
    viewModel: DriveConnectViewModel = sharedViewModel { driveConnect() },
): () -> Unit {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnConnected by rememberUpdatedState(onConnected)
    val platform = LocalPlatform.current
    val failed = stringResource(Res.string.drive_failed)
    val showConsent = platform.rememberConsentLauncher { viewModel.onEvent(UiEvent.ConsentFinished(it)) }
    LaunchedEffect(uiState) {
        val state = uiState
        if (state == UiState.Idle) return@LaunchedEffect
        viewModel.onEvent(UiEvent.StateHandled)
        when (state) {
            UiState.Idle -> Unit
            is UiState.ShowConsent -> showConsent(state.consent)
            UiState.Connected -> currentOnConnected()
            UiState.Failed -> platform.showMessage(failed)
        }
    }
    return { viewModel.onEvent(UiEvent.ConnectClicked) }
}
